package com.example.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.core.designsystem.GoldBottom
import com.example.core.designsystem.GoldEmber
import com.example.core.designsystem.GoldTop
import com.example.core.designsystem.HeritageCream
import com.example.core.designsystem.HeritageInk
import com.example.ui.theme.*
import org.junit.Assert.assertTrue
import org.junit.Test

/** Words stay readable in both themes: at least 4.5:1, the usual minimum for small text. */
class ContrastTest {

    @Test
    fun `light theme`() {
        val grounds = listOf(WawasanLightBackground, WawasanLightSurface, WawasanLightSurfaceElevated)
        listOf(WawasanLightText, WawasanLightTextMuted, WawasanLightAccent, WawasanLightError, WawasanLightWarning, WawasanLightSuccess).forEach { word ->
            grounds.forEach { readable(word, it) }
        }
        readable(WawasanLightOnAccentFill, WawasanLightAccentFill)
        readable(WawasanLightOnAccent, WawasanLightAccent)
        readable(WawasanLightOnAccentContainer, WawasanLightAccentContainer)
    }

    @Test
    fun `dark theme`() {
        val grounds = listOf(WawasanDarkBackground, WawasanDarkSurface, WawasanDarkSurfaceElevated)
        listOf(WawasanDarkText, WawasanDarkTextMuted, WawasanDarkAccent, WawasanDarkError, WawasanDarkWarning, WawasanDarkSuccess).forEach { word ->
            grounds.forEach { readable(word, it) }
        }
        readable(WawasanDarkOnAccent, WawasanDarkAccent)
        readable(WawasanDarkOnAccentContainer, WawasanDarkAccentContainer)
    }

    /** The golden panel is the same in both themes. */
    @Test
    fun `golden panel`() {
        listOf(GoldTop, GoldBottom, GoldEmber).forEach { readable(HeritageInk, it) }
        readable(HeritageCream, HeritageInk)
    }

    private fun readable(word: Color, ground: Color) {
        val (dark, light) = listOf(word.luminance(), ground.luminance()).sorted()
        val ratio = (light + 0.05f) / (dark + 0.05f)
        assertTrue("$word on $ground is only $ratio:1", ratio >= 4.5f)
    }
}
