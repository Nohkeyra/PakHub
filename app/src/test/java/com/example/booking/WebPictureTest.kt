package com.example.feature.booking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WebPictureTest {
    private val drink = "/assets/drinks/cutouts/air_kordial.webp"

    @Test
    fun `a new version of the app asks for the pictures again`() {
        assertEquals("https://wawasanhub.vercel.app$drink?app=54", webPicture(drink, 54))
        assertNotEquals(webPicture(drink, 54), webPicture(drink, 55))
    }

    @Test
    fun `a picture that already carries a version keeps it`() =
        assertEquals("https://wawasanhub.vercel.app$drink?v=2&app=54", webPicture("$drink?v=2", 54))
}
