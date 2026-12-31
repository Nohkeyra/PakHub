package com.example.feature.dish3d

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The dishes and drinks that burst open, from the same files as Wawasan Hub. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DishBurstTest {
    private val assets = ApplicationProvider.getApplicationContext<Context>().assets
    private val names = assets.list(DishBurst.FOLDER).orEmpty().filter { it.endsWith(".json") && it != "names.json" }.map { it.removeSuffix(".json") }

    private fun burst(name: String) = DishBurst.find(assets, "/assets/dishes/cutouts/$name.webp")!!

    @Test
    fun `a dish without a burst has none`() {
        assertNull(DishBurst.find(assets, "/assets/drinks/cutouts/air_mineral_botol.webp"))
        assertNull(DishBurst.find(assets, "/assets/dishes/cutouts/names.webp"))
        assertNull(DishBurst.find(assets, null))
    }

    @Test
    fun `every piece lies on its sheet and lands above the dish`() {
        assertTrue(names.isNotEmpty())
        for (name in names) {
            val burst = burst(name)
            val sheet = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            assets.open("${DishBurst.FOLDER}/$name-letup.webp").use { BitmapFactory.decodeStream(it, null, sheet) }
            for (cut in burst.pieces.map { it.cut } + burst.drops + burst.dish) {
                assertTrue(name, cut.x >= 0 && cut.y >= 0 && cut.x + cut.width <= sheet.outWidth && cut.y + cut.height <= sheet.outHeight)
            }
            for (piece in burst.pieces) assertTrue(name, piece.y < burst.dishY + burst.dish.height * 0.6f)
            assertTrue(name, burst.mouthY > burst.dishY)
        }
    }

    @Test
    fun `every part has its word in both languages`() {
        for (name in names) {
            val burst = burst(name)
            // Sambal Udang shows two: its prawns and its sambal.
            assertTrue(name, burst.labels.size >= 2)
            for (part in burst.labels.map { it.name } + burst.also) {
                assertTrue(part, DishBurst.word(assets, part, english = true).isNotBlank())
                assertTrue(part, DishBurst.word(assets, part, english = false).isNotBlank())
            }
        }
    }

    @Test
    fun `it is over the plate when whole and reaches the top when apart`() {
        val frame = DishFrame(width = 1080f, height = 2200f, plateX = 540f, plateY = 700f, openY = 1300f, picture = 620f, unit = 2.4f, cardDown = 600f)
        for (name in names) {
            val burst = burst(name)
            val view = DishBurstView(burst, frame, top = 100f, names = 60f)
            val middle = view.at(burst.dishX + burst.dish.width / 2f, burst.dishY + burst.dish.height / 2f, 0f)
            assertEquals(name, 540f, middle.x, 1f)
            assertEquals(name, 700f, middle.y, 1f)
            assertTrue(name, view.at(0f, 0f, 1f).y >= 99f)
        }
    }

    @Test
    fun `the fried egg keeps its own egg`() {
        assertNull(DishBurst.find(assets, "/assets/dishes/cutouts/telur_mata_sapi.webp"))
        assertNotNull(burst(names.first()))
    }
}
