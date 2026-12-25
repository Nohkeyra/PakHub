package com.example.delivery

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.domain.model.PickedPlace
import com.example.feature.delivery.HereProblem
import com.example.feature.delivery.PlaceChooser
import com.example.looks.assertReadable
import com.example.looks.keep
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every button of the map page, and pictures of it in both themes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = Application::class)
class PlacePickerTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()
    private var picked: PickedPlace? = null

    private fun show(problem: HereProblem? = null, prepare: PlaceChooser.() -> Unit) = compose.setContent {
        Themed(AppThemeMode.DARK) { PlacePages.Page(problem, { picked = it }, calls, prepare) }
    }

    @Composable
    private fun Themed(theme: AppThemeMode, content: @Composable () -> Unit) = LocalizedContent(AppLanguage.BAHASA_MELAYU) {
        RestoranWawasanTheme(theme) { Surface(color = MaterialTheme.colorScheme.background) { content() } }
    }

    private fun press(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    @Test fun `a row of the list is chosen and sent`() {
        show { settled(isWhole = true) }
        compose.onNodeWithTag("map_confirm").assertIsNotEnabled()
        press("map_near_2")
        compose.onNodeWithTag("map_near_2").assertIsSelected()
        press("map_confirm")
        assertEquals("Amanah Saham", picked?.name)
        press("map_search")
        press("map_here")
        press("map_close")
        assertEquals(listOf("search", "here", "close"), calls)
    }

    @Test fun `the large map goes back to its list`() {
        show { dragged(); rename("Dewan Seri"); settled(isWhole = true) }
        compose.onNodeWithTag("map_near_1").assertDoesNotExist()
        compose.onNodeWithTag("map_confirm").assertIsEnabled()
        press("map_list")
        compose.onNodeWithTag("map_near_1").assertExists()
    }

    @Test fun `a map that does not arrive says so and is loaded again`() {
        show {}
        compose.mainClock.advanceTimeBy(9_000)
        compose.waitForIdle()
        compose.onNodeWithText("Peta tidak dimuatkan. Semak internet dan cuba lagi.").assertExists()
        press("retry")
        compose.onNodeWithTag("retry").assertDoesNotExist()
        assertEquals(listOf("retry"), calls)
    }

    @Test fun `a place that is not found says so`() {
        show(HereProblem.NOT_FOUND) { settled(isWhole = true) }
        press("retry")
        assertEquals(listOf("here"), calls)
    }

    @Test fun pictures() {
        val pages = linkedMapOf<String, @Composable () -> Unit>(
            "41-peta-senarai" to { PlacePages.List() },
            "41-peta-besar" to { PlacePages.Large() },
            "42-majlis-di-mana" to { PlacePages.Sheet() },
            "42-majlis-carian" to { PlacePages.Sheet("dewan seri") },
        )
        var page by mutableStateOf(pages.keys.first() to AppThemeMode.DARK)
        compose.setContent { key(page) { Themed(page.second) { pages.getValue(page.first)() } } }
        val wrong = pages.keys.flatMap { name -> listOf("gelap" to AppThemeMode.DARK, "cerah" to AppThemeMode.LIGHT).map { Triple(name, it.first, it.second) } }
            .mapNotNull { (name, word, theme) ->
                page = name to theme
                compose.waitForIdle()
                runCatching {
                    compose.runOnUiThread {
                        val view = compose.activity.window.decorView
                        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }.keep("$name-$word")
                    }
                    compose.assertReadable("$name-$word")
                }.exceptionOrNull()?.message
            }
        if (wrong.isNotEmpty()) throw AssertionError(wrong.joinToString("\n\n"))
    }
}
