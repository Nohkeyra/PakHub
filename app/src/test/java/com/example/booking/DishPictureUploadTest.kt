package com.example.booking

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.DishInputDto
import com.example.data.remote.DishPictureDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.BookingRepository
import com.example.data.repository.FailureKind
import com.example.data.repository.MenuLoad
import com.example.di.AppContainer
import com.example.di.DefaultAppContainer
import com.example.domain.booking.MenuDish
import com.example.feature.menuadmin.DishPhoto
import com.example.ui.MenuAdminViewModel
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The way of a chosen picture to the form that asked for it, when the server is late, silent or wrong. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class DishPictureUploadTest {
    private val path = "/api/menu-pictures/0123456789abcdef01234567/menu.webp?rim=1017&of=1365&has=flour"
    private val new = MenuDish("", category = "lunch")
    private val own = MenuDish("x", nameEn = "X", nameBm = "X", price = 9.0, category = "lunch", image = path)
    private val answer = CompletableDeferred<AdminActionResult<DishPictureDto>>()

    /** The server answers even when nobody waits any more. */
    private fun model(saved: SavedStateHandle = SavedStateHandle()) =
        MenuAdminViewModel(Offline(ApplicationProvider.getApplicationContext()), saved) { withContext(NonCancellable) { answer.await() } }

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    private fun MenuAdminViewModel.asks() {
        edit(new)
        uploadPicture { "photo" }
        settle()
        assertTrue(state.value.isPictureBusy)
    }

    private fun answers(result: AdminActionResult<DishPictureDto>) {
        answer.complete(result)
        settle()
    }

    @Test
    fun `the picture reaches the form that asked for it`() {
        val model = model().apply { asks() }
        answers(AdminActionResult.Success(DishPictureDto(path)))
        assertEquals(path, model.state.value.newPicture)
        assertFalse(model.state.value.isPictureBusy)
        assertNull(model.state.value.pictureError)
    }

    @Test
    fun `a late picture does not reach the next new dish`() {
        val model = model().apply { asks() }
        model.edit(null)
        model.edit(new)
        assertFalse("the next form can choose its own at once", model.state.value.isPictureBusy)
        answers(AdminActionResult.Success(DishPictureDto(path)))
        assertNull(model.state.value.newPicture)
    }

    @Test
    fun `a late failure does not reach the next new dish`() {
        val model = model().apply { asks() }
        model.edit(null)
        model.edit(new)
        answers(AdminActionResult.Failure("offline", kind = FailureKind.OFFLINE))
        assertNull(model.state.value.pictureError)
    }

    @Test
    fun `no connection and an answer without a picture are both told`() {
        for ((result, kind) in listOf(
            AdminActionResult.Failure("offline", kind = FailureKind.OFFLINE) to FailureKind.OFFLINE,
            AdminActionResult.Success(DishPictureDto("")) to FailureKind.SERVER,
        )) {
            val model = MenuAdminViewModel(Offline(ApplicationProvider.getApplicationContext())) { result }
            model.edit(new)
            model.uploadPicture { "photo" }
            settle()
            assertEquals(kind, model.state.value.pictureError?.kind)
            assertFalse(model.state.value.isPictureBusy)
            assertEquals("the form stays", new, model.state.value.editing)
        }
    }

    @Test
    fun `the open form comes back after Android closed the app, and a closed one does not`() {
        val saved = SavedStateHandle()
        val first = model(saved)
        first.edit(own)
        assertEquals(own, model(saved).state.value.editing)
        first.edit(null)
        assertNull(model(saved).state.value.editing)
    }

    @Test
    fun `a dish that is being saved does not come back to be added twice`() {
        val saved = SavedStateHandle()
        val model = model(saved)
        model.edit(new)
        model.save(new)
        assertNull(model(saved).state.value.editing)
    }

    @Test
    fun `a picture left alone is not sent, so what another phone ticked stays`() {
        assertNull(DishInputDto.from(own.copy(price = 10.0), opened = own).image)
        val ticked = own.copy(image = "$path,peanuts")
        assertEquals("$path,peanuts", DishInputDto.from(ticked, opened = own).image)
        assertEquals(path, DishInputDto.from(own.copy(id = ""), opened = new).image)
    }

    @Test
    fun `an unclear answer is settled without the picture that was not sent`() {
        val sent = own.copy(price = 10.0)
        val live = listOf(sent.copy(image = "$path,peanuts"))
        assertTrue(MenuAdminViewModel.hasDish(live, sent, listOf(own), DishInputDto.from(sent, opened = own)))
        assertFalse(MenuAdminViewModel.hasDish(live, sent, listOf(own)))
    }

    @Test
    fun `a photo taken with the phone turned is sent upright`() {
        val lying = Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream().also { lying.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        val sent = DishPhoto.smaller(bytes, turn = 90f)!!
        val upright = BitmapFactory.decodeByteArray(sent, 0, sent.size)
        assertEquals(20 to 40, upright.width to upright.height)
    }

    @Test
    fun `the note a camera leaves about the turned phone is read`() {
        val file = File.createTempFile("photo", ".jpg")
        file.outputStream().use { Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        assertEquals(0f, DishPhoto.turnOf(file.readBytes()))
        ExifInterface(file.path).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }
        assertEquals(90f, DishPhoto.turnOf(file.readBytes()))
    }

    internal class Offline(context: Context) : AppContainer by DefaultAppContainer(context) {
        override val bookingRepository = Proxy.newProxyInstance(
            BookingRepository::class.java.classLoader, arrayOf(BookingRepository::class.java),
        ) { _, method, _ ->
            check(method.name == "loadMenu") { "Offline: ${method.name}" }
            MenuLoad(emptyList(), isFallback = false)
        } as BookingRepository
    }
}
