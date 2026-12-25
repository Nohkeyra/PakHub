package com.example.looks

import android.app.Application
import android.view.KeyCharacterMap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.WawasanField
import com.example.core.designsystem.WawasanSearch
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** On a slow phone several letters arrive between two pictures of the screen. None may be lost. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class)
class FastTypingTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val words = "mejabesardankerusi"

    /** Types [words], with [perFrame] letters for every picture of the screen. */
    private fun type(perFrame: Int, words: String = this.words, field: @Composable (Modifier) -> Unit): String {
        compose.setContent { RestoranWawasanTheme(AppThemeMode.DARK) { field(Modifier.testTag("field")) } }
        compose.onNodeWithTag("field").performClick()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val keys = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD)
        words.forEachIndexed { i, letter ->
            compose.activity.runOnUiThread { keys.getEvents(charArrayOf(letter)).forEach { compose.activity.dispatchKeyEvent(it) } }
            if ((i + 1) % perFrame == 0) compose.mainClock.advanceTimeByFrame()
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        return compose.onNodeWithTag("field").fetchSemanticsNode().config[SemanticsProperties.EditableText].text
    }

    private fun flowField(perFrame: Int) {
        val flow = MutableStateFlow("")
        val shown = type(perFrame) { modifier ->
            val text by flow.collectAsStateWithLifecycle()
            WawasanField(text, { flow.value = it }, modifier)
        }
        assertEquals(words, shown)
        assertEquals(words, flow.value)
    }

    @Test fun `text kept by a view model, one letter a picture`() = flowField(1)

    @Test fun `text kept by a view model, two letters a picture`() = flowField(2)

    @Test fun `text kept by a view model, five letters a picture`() = flowField(5)

    @Test
    fun `the search keeps every letter`() = assertEquals(
        words,
        type(3) { modifier ->
            var text by remember { mutableStateOf("") }
            WawasanSearch(text, { text = it }, "x", modifier)
        },
    )

    /** The way the pax and the prices are kept: only figures, and never an empty number. */
    private fun figure(start: Int, typed: String, perFrame: Int) = type(perFrame, typed) { modifier ->
        var number by remember { mutableStateOf(start) }
        WawasanField(
            value = if (number == 0) "" else number.toString(),
            onValueChange = { text -> number = text.filter(Char::isDigit).take(4).toIntOrNull() ?: 0 },
            modifier = modifier,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }

    @Test fun `a new figure replaces the old one`() = assertEquals("60", figure(50, "60", 1))

    @Test fun `a new figure typed fast keeps every digit`() = assertEquals("1250", figure(50, "1250", 4))

    @Test fun `letters do not enter a figure`() = assertEquals("60", figure(50, "6a0", 1))
}
