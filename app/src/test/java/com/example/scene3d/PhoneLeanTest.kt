package com.example.feature.scene3d

import com.example.core.scene3d.PhoneLean
import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneLeanTest {
    private val step = 0.02f

    @Test
    fun `the carton shows its left when the screen turns right, and more of its top when the top comes nearer`() {
        val lean = PhoneLean()
        lean.add(aboutWidth = 0.1f, aboutHeight = 0.1f, seconds = step)
        assertTrue(lean.yaw < 0)
        assertTrue(lean.tilt < 0)
    }

    @Test
    fun `it never leans far`() {
        val lean = PhoneLean()
        repeat(200) { lean.add(-0.1f, 0.1f, step) }
        assertEquals(-PhoneLean.MOST, lean.yaw, 0.001f)
        assertEquals(PhoneLean.MOST, lean.tilt, 0.001f)
    }

    @Test
    fun `a phone that rests in a new position sets the carton straight again`() {
        val lean = PhoneLean()
        lean.add(0.3f, 0.3f, step)
        repeat((25 / step).toInt()) { lean.add(0f, 0f, step) }
        assertEquals(0f, lean.yaw, 0.003f)
        assertEquals(0f, lean.tilt, 0.003f)
    }

    @Test
    fun `a phone on its side leans along the screen`() {
        assertEquals(1f to 2f, PhoneLean.onScreen(1f, 2f, Surface.ROTATION_0))
        assertEquals(2f to -1f, PhoneLean.onScreen(1f, 2f, Surface.ROTATION_90))
        assertEquals(-1f to -2f, PhoneLean.onScreen(1f, 2f, Surface.ROTATION_180))
        assertEquals(-2f to 1f, PhoneLean.onScreen(1f, 2f, Surface.ROTATION_270))
    }
}
