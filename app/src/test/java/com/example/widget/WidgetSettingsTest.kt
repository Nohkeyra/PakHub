package com.example.widget

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.platform.ViewRootForTest
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = Application::class)
class WidgetSettingsTest {
    @get:Rule
    val compose = createComposeRule()

    private var look by mutableStateOf(WidgetLook())
    private val calls = mutableListOf<String>()

    private fun show(kind: WidgetKind, theme: AppThemeMode = AppThemeMode.DARK) = compose.setContent {
        LocalizedContent(AppLanguage.BAHASA_MELAYU) {
            RestoranWawasanTheme(themeMode = theme) {
                WidgetSettings(kind, look, onChange = { look = it }, onCancel = { calls += "cancel" }, onSave = { calls += "save $it" })
            }
        }
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun picture(name: String) {
        compose.waitForIdle()
        val view = (compose.onRoot().fetchSemanticsNode().root as ViewRootForTest).view.rootView
        compose.runOnUiThread {
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(picture))
            File("build/screens").mkdirs()
            File("build/screens/widget-tetapan-$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun `every choice changes the look`() {
        show(WidgetKind.UPCOMING)
        picture("gelap")
        tap("70%")
        tap("Syarikat")
        tap("Tunjuk waktu")
        assertEquals(WidgetLook(opacity = 70, secondLine = SecondLine.COMPANY, showTime = false), look)
        tap("Kaca")
        assertTrue(look.isGlass)
        // Glass has its own level.
        compose.onAllNodesWithText("70%").assertCountEquals(0)
        tap("Samakan gaya dan kelegapan pada semua widget")
        tap("Simpan")
        tap("Batal")
        assertEquals(listOf("save true", "cancel"), calls)
    }

    @Test
    fun `Set Price has no second line to choose`() {
        show(WidgetKind.SET_PRICE, AppThemeMode.LIGHT)
        picture("cerah")
        compose.onAllNodesWithText("Baris kedua").assertCountEquals(0)
        compose.onAllNodesWithText("Tunjuk waktu").assertCountEquals(0)
    }

    @Test
    fun `each widget keeps its own look until it is removed`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val glass = WidgetLook(isGlass = true, opacity = 85, secondLine = SecondLine.COMPANY, showTime = true)
        WidgetLooks.save(context, 7, glass)
        assertEquals(glass, WidgetLooks.get(context, 7, WidgetKind.RESPOND))
        assertEquals(WidgetLook.default(WidgetKind.RESPOND), WidgetLooks.get(context, 8, WidgetKind.RESPOND))
        WidgetLooks.delete(context, intArrayOf(7))
        assertEquals(WidgetLook.default(WidgetKind.RESPOND), WidgetLooks.get(context, 7, WidgetKind.RESPOND))
    }

    @Test
    fun `an id that is not ours closes at once`() {
        val intent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 99)
        val activity: Activity = Robolectric.buildActivity(WidgetSettingsActivity::class.java, intent).create().get()
        assertTrue(activity.isFinishing)
    }
}
