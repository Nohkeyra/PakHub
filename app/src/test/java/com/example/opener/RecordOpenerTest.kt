package com.example.opener

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.feature.opener.Opener
import com.example.feature.welcome.WelcomeScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Temporary: every frame of the opening over the welcome screen, for a recording. Never merged. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w412dp-h915dp-420dpi")
class RecordOpenerTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun light() = record(AppThemeMode.LIGHT, "light")

    @Test
    fun dark() = record(AppThemeMode.DARK, "dark")

    private fun record(theme: AppThemeMode, name: String) {
        compose.mainClock.autoAdvance = false
        var ready = false
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(theme, onToggleTheme = {}) {
                    Opener(true, onReady = { ready = true }, onSeen = {}) {
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { WelcomeScreen({}, {}, {}, {}) }
                    }
                }
            }
        }
        val until = System.currentTimeMillis() + 30_000
        while (!ready && System.currentTimeMillis() < until) {
            compose.mainClock.advanceTimeByFrame()
            Thread.sleep(5)
        }
        check(ready)
        val folder = File("build/rakam/$name").apply { mkdirs() }
        // Two frames of the clock for each picture: 32 ms, 31.25 pictures a second.
        for (frame in 0 until 140) {
            compose.waitForIdle()
            compose.runOnUiThread {
                val view = compose.activity.window.decorView
                val full = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
                File(folder, "f%04d.jpg".format(frame)).outputStream().use {
                    Bitmap.createScaledBitmap(full, 360, 800, true).compress(Bitmap.CompressFormat.JPEG, 88, it)
                }
            }
            compose.mainClock.advanceTimeBy(32)
        }
    }
}
