package com.example.booking

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.ImageLoader
import coil.intercept.Interceptor
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.domain.booking.MenuDish
import com.example.feature.booking.DishPopUp
import com.example.feature.dish3d.DishApart
import com.example.feature.dish3d.rememberDishApart
import com.example.feature.menuadmin.DishPictureField
import com.example.looks.keep
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A dish with a picture of the owner's own, as the server sends it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class UploadedDishScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val dish = MenuDish(
        "own", nameBm = "Spageti Aglio Olio", nameEn = "Spaghetti Aglio Olio", category = "lunch", price = 12.0,
        image = "/api/menu-pictures/0123456789abcdef01234567/menu.webp?rim=1017&of=1365&has=flour",
    )

    @Before
    fun serveThePicture() {
        // What the server would answer, from the files of this test.
        val server = Interceptor { chain ->
            val address = chain.request.data.toString()
            val file = if ("/exploded.webp" in address) "uploaded_exploded.webp" else if ("/menu.webp" in address) "uploaded_menu.webp" else null
            val bytes = file?.let { javaClass.classLoader!!.getResourceAsStream(it)!!.readBytes() }
            chain.proceed(if (bytes == null) chain.request else chain.request.newBuilder().data(ByteBuffer.wrap(bytes)).build())
        }
        Coil.setImageLoader(
            ImageLoader.Builder(compose.activity).dispatcher(Dispatchers.Main.immediate).allowHardware(false).components { add(server) }.build(),
        )
    }

    @Test fun comesApart() = comesApart("2-hidangan-sendiri-terurai", AppThemeMode.DARK)

    @Test fun comesApartInLight() = comesApart("2-hidangan-sendiri-terurai-cerah", AppThemeMode.LIGHT)

    private fun comesApart(name: String, theme: AppThemeMode) {
        lateinit var apart: DishApart
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(theme) {
                    apart = rememberDishApart("")
                    DishPopUp(dish, false, false, {}, {}, Modifier, apart)
                }
            }
        }
        // Ready only when the picture came and was cut into its layers.
        // Its work goes back and forth between threads, and the main one runs only when it is asked to here.
        for (turn in 1..600) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.mainClock.advanceTimeByFrame()
            if (apart.isReady || apart.isUnavailable) break
            Thread.sleep(50)
        }
        assertFalse("the picture could not be opened", apart.isUnavailable)
        assertTrue("the picture did not come", apart.isReady)
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        assertEquals(1f, apart.open)
        compose.onNodeWithText("Mengandungi: Tepung gandum").assertExists()
        picture(name)
    }

    @Test
    fun theForm() {
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(AppThemeMode.LIGHT) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Column(Modifier.padding(16.dp)) { DishPictureField(dish, english = false, isBusy = false, onChoose = {}, onChange = {}) }
                    }
                }
            }
        }
        compose.waitForIdle()
        picture("3D-hidangan-gambar")
    }

    @Test
    fun aPictureThatDoesNotLoadSaysSoAndIsTriedAgain() {
        var tries = 0
        val noNetwork = Interceptor { tries++; throw java.io.IOException("offline") }
        Coil.setImageLoader(ImageLoader.Builder(compose.activity).dispatcher(Dispatchers.Main.immediate).components { add(noNetwork) }.build())
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(AppThemeMode.LIGHT) {
                    Column { DishPictureField(dish, english = false, isBusy = false, onChoose = {}, onChange = {}) }
                }
            }
        }
        compose.onNodeWithText("Gambar tidak dapat dimuatkan. Semak internet dan cuba lagi.").assertExists()
        val first = tries
        compose.onNodeWithTag("retry").performClick()
        compose.waitForIdle()
        assertTrue("it asks again", tries > first)
        compose.onNodeWithTag("retry").assertExists()
    }

    private fun picture(name: String) = compose.runOnUiThread {
        val view = compose.activity.window.decorView
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }.keep(name)
    }
}
