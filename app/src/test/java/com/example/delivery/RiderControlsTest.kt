package com.example.delivery

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.data.repository.AdminActionResult
import com.example.domain.delivery.Arrival
import com.example.domain.model.OrderRecord
import com.example.feature.delivery.RiderActions
import com.example.feature.delivery.RiderControls
import com.example.feature.delivery.RiderControlsState
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = Application::class)
class RiderControlsTest {
    @get:Rule
    val compose = createComposeRule()

    private val order = OrderRecord(id = "a", to = "Syarikat Contoh Sdn Bhd", contact = "0123456789", time = "12:00", latitude = 2.93, longitude = 101.69)
    private val other = OrderRecord(id = "b", to = "Agensi Contoh", time = "12:30")
    private var shown by mutableStateOf(order)
    private val calls = mutableListOf<String>()
    private var state by mutableStateOf(RiderControlsState())

    /** 23 December 2026, 12:00 in Malaysia. */
    private val noon = 1_797_998_400_000L

    private fun show(theme: AppThemeMode = AppThemeMode.DARK) = compose.setContent {
        LocalizedContent(AppLanguage.BAHASA_MELAYU) {
            RestoranWawasanTheme(themeMode = theme) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.padding(20.dp)) {
                        RiderControls(
                            shown, state,
                            RiderActions(
                                onLeave = { calls += "leave" }, onShare = { calls += "share" }, onStop = { calls += "stop" },
                                onExtend = { calls += "extend" }, onNavigate = { calls += "navigate" }, onCall = { calls += "call" },
                                onNearby = { calls += "nearby" }, onDelivered = { calls += "delivered" }, onAllowLocation = { calls += "allow" },
                                onAutomatic = { calls += "automatic $it" },
                            ),
                            now = noon,
                        )
                    }
                }
            }
        }
    }

    private fun tap(text: String) {
        compose.onAllNodes(hasText(text) and hasClickAction()).onLast().performClick()
        compose.waitForIdle()
    }

    private fun save(name: String) {
        compose.waitForIdle()
        val view = (compose.onAllNodes(isRoot()).onLast().fetchSemanticsNode().root as ViewRootForTest).view.rootView
        compose.runOnUiThread {
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(picture))
            File("build/screens").mkdirs()
            File("build/screens/rider-$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun `leaving names every order first`() {
        state = RiderControlsState(group = listOf(order, other))
        show()
        save("mula")
        tap("Dalam perjalanan")
        assertEquals(emptyList<String>(), calls)
        compose.onAllNodes(hasText("12:30 PM · Agensi Contoh", substring = true)).assertCountEquals(1)
        save("sahkan")
        tap("Gerak sekarang")
        assertEquals(listOf("leave"), calls)
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Test
    fun `while sharing the session can be made longer`() {
        state = RiderControlsState(isSharing = true, endsAt = noon + 3_600_000L, isNearby = true)
        show(AppThemeMode.LIGHT)
        save("kongsi")
        compose.onAllNodesWithText("Dalam perjalanan").assertCountEquals(0)
        listOf("Tambah 4 jam", "Berhenti kongsi", "Buka panduan jalan", "Telefon", "WhatsApp: hampir sampai").forEach(::tap)
        assertEquals(listOf("extend", "stop", "navigate", "call", "nearby"), calls)
        compose.onAllNodesWithText("Dikongsi sehingga 1:00 PM").assertCountEquals(1)
        state = state.copy(endsAt = noon + 10 * 60_000L)
        compose.waitForIdle()
        compose.onAllNodesWithText("Perkongsian tamat pada 12:10 PM").assertCountEquals(1)
        state = state.copy(endsAt = noon - 1)
        compose.waitForIdle()
        compose.onAllNodesWithText("Tambah 4 jam").assertCountEquals(0)
    }

    @Test
    fun `the rider chooses between automatic and the button`() {
        show()
        tap("Delivered automatik")
        assertEquals(listOf("automatic true"), calls)
        state = RiderControlsState(isSharing = true, isAutomatic = true, endsAt = noon + 3_600_000L)
        save("automatik")
        tap("Delivered automatik")
        tap("Tanda dihantar")
        tap("Tanda dihantar")
        assertEquals(listOf("automatic true", "automatic false", "delivered"), calls)
        shown = other
        compose.waitForIdle()
        compose.onAllNodesWithText("Tempahan ini tiada pin pada peta").assertCountEquals(1)
    }

    @Test
    fun `an order closes only after the rider came from away, with a sharp position`() {
        val atTheDoor = Arrival()
        assertEquals(false, atTheDoor.isReached(20f, 10f))
        val rider = Arrival()
        assertEquals(false, rider.isReached(130f, 60f))
        assertEquals(false, rider.isReached(40f, 10f))
        assertEquals(false, rider.isReached(900f, 10f))
        assertEquals(false, rider.isReached(51f, 10f))
        assertEquals(false, rider.isReached(40f, 80f))
        assertEquals(true, rider.isReached(50f, 10f))
    }

    @Test
    fun `handing over asks first, and codes become sentences`() {
        state = RiderControlsState(isSharingOther = true, needsLocation = true, failure = AdminActionResult.Failure("SESSION_REPLACED", 409))
        show()
        compose.onAllNodesWithText("Penghantaran lain sedang dikongsi sekarang.").assertCountEquals(1)
        compose.onAllNodesWithText("Perkongsian untuk tempahan yang satu lagi akan berhenti.").assertCountEquals(1)
        tap("Mula kongsi lokasi saya")
        tap("Buka tetapan")
        tap("Tanda dihantar")
        assertEquals(listOf("share", "allow"), calls)
        tap("Tanda dihantar")
        assertEquals(listOf("share", "allow", "delivered"), calls)
        state = RiderControlsState(failure = AdminActionResult.Failure("OTW_UNAVAILABLE", 503))
        compose.waitForIdle()
        compose.onAllNodesWithText("Server ada masalah sekarang. Cuba lagi dalam beberapa minit.").onFirst().assertExists()
    }
}
