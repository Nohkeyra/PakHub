package com.example.feature.dish3d

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.booking.UploadedPicture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The dishes and drinks that open as a Google AI Studio picture, from the same files as Wawasan Hub. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DishExplodedTest {
    private val assets = ApplicationProvider.getApplicationContext<Context>().assets
    private val dishes = DishExploded.all(assets)

    private fun map(vararg parts: List<Int>, rim: Float, pours: Boolean): ExplodedLayers {
        val alpha = IntArray(64 * 100)
        for ((left, top, right, bottom) in parts) for (y in top..bottom) for (x in left..right) alpha[y * 64 + x] = 255
        return ExplodedLayers.find(alpha, 64, 100, rim, pours)
    }

    private val ExplodedLayers.base get() = layers.single { it.isBase }

    @Test
    fun `every picture on the menu opens, and no picture is left unused`() {
        val pictures = assets.list(DishExploded.FOLDER).orEmpty().filter { it.endsWith(".webp") }.map { it.removeSuffix(".webp") }.toSet()
        assertEquals(dishes.keys, pictures)
        for (name in assets.list("dishes/cutouts").orEmpty()) assertNotNull(name, DishExploded.find(assets, "/assets/dishes/cutouts/$name?v=2"))
        assertNotNull(DishExploded.find(assets, "/assets/drinks/cutouts/air_mineral_botol.webp"))
        assertNull(DishExploded.find(assets, "https://example.com/mee_kari.webp"))
        assertNull(DishExploded.find(assets, "/assets/dishes/cutouts/unknown.webp"))
        assertNull(DishExploded.find(assets, null))
    }

    @Test
    fun `a picture the owner uploaded opens from its own address`() {
        val image = "/api/menu-pictures/0123456789abcdef01234567/menu.webp?rim=1017&of=1365&pours=1&has=flour,unknown_thing,milk"
        val dish = DishExploded.find(assets, image)!!
        assertEquals("https://wawasanhub.vercel.app/api/menu-pictures/0123456789abcdef01234567/exploded.webp", dish.address)
        assertEquals(1017, dish.rim)
        assertTrue(dish.pours)
        assertEquals(listOf("flour", "milk"), dish.contains)
        assertNull(DishExploded.find(assets, image.replace("rim=1017", "rim=1360")))
        for (name in UploadedPicture.ALLERGENS) assertTrue(name, DishExploded.word(assets, name, english = false).isNotBlank())
    }

    @Test
    fun `every part has its word in both languages, and milk is named`() {
        for (dish in dishes.values) for (part in dish.contains) for (english in listOf(true, false)) {
            assertTrue(part, DishExploded.word(assets, part, english).isNotBlank())
        }
        val tea = dishes.getValue("teh_tarik").contains.map { DishExploded.word(assets, it, english = false) }
        assertTrue(tea.toString(), "Susu pekat" in tea && "Susu sejat" in tea)
    }

    @Test
    fun `food in the air and the plate are told apart`() {
        val found = map(listOf(10, 82, 54, 95), listOf(20, 48, 42, 58), listOf(22, 16, 40, 26), listOf(20, 24, 20, 24), rim = 0.82f, pours = false)
        assertFalse(found.isPour)
        assertEquals(3, found.layers.size)
        assertEquals(82, found.base.top)
        // A grain of rice beside the top layer goes with it.
        assertEquals(found.labels[20 * 64 + 30], found.labels[24 * 64 + 20])
        val (high, low) = found.layers.filter { !it.isBase }.sortedBy { it.middleY }
        assertTrue(high.order > low.order)
    }

    @Test
    fun `noodles that touch the bowl are let go of it at the rim, a drink stays one stream`() {
        val bowl = listOf(10, 80, 54, 95)
        val noodles = listOf(28, 20, 36, 85)
        val food = map(bowl, noodles, rim = 0.8f, pours = false)
        assertEquals(80 to 95, food.base.top to food.base.bottom)
        assertEquals(20 to 79, food.layers.single { it.isRooted }.let { it.top to it.bottom })
        val drink = map(bowl, noodles, rim = 0.8f, pours = true)
        assertTrue(drink.isPour)
        assertEquals(1, drink.layers.size)
    }

    @Test
    fun `three packets stand as one and a large cluster is never taken for the plate`() {
        val packets = map(listOf(6, 78, 18, 94), listOf(26, 78, 38, 94), listOf(46, 78, 58, 94), listOf(24, 20, 40, 60), rim = 0.78f, pours = true)
        assertEquals(2, packets.layers.size)
        assertEquals(6 to 58, packets.base.left to packets.base.right)
        assertEquals(84, map(listOf(20, 84, 44, 92), listOf(4, 20, 60, 76), rim = 0.84f, pours = false).base.top)
    }

    @Test
    fun `every real picture has its dish at the bottom and something above it`() {
        for (dish in dishes.values) {
            val art = ExplodedArt.load(assets, dish)
            assertTrue(dish.name, art.layers.isPour || art.layers.layers.size > 1)
            assertTrue(dish.name, art.dishRight - art.dishLeft > art.width / 8 && art.dishBottom > art.height * 0.85f)
            if (!art.layers.isPour) assertTrue(dish.name, art.layers.layers[art.base].top >= dish.rim * art.layers.height / art.height - 2)
            // Whole it stands on the plate of the card, open it stays below the top of the screen.
            val frame = DishFrame(width = 1080f, height = 2200f, plateX = 540f, plateY = 700f, openY = 1300f, picture = 620f, unit = 2.4f, cardDown = 600f)
            val view = ExplodedView(art, frame, top = 100f)
            assertEquals(dish.name, 540f, view.corner(0f).x + view.middleX * view.zoom(0f), 1f)
            assertEquals(dish.name, 700f + view.drop, view.corner(0f).y + view.middleY * view.zoom(0f), 1f)
            assertTrue(dish.name, view.corner(1f).y >= 99f)
        }
    }

    @Test
    fun `it opens, hovers, and is whole again before the card closes`() {
        for (name in listOf("nasi_lemak_biasa", "kopi_o")) {
            val layers = ExplodedArt.load(assets, dishes.getValue(name)).layers
            val motion = ExplodedMotion(layers)
            fun run(isOpen: Boolean): Float {
                var seconds = 0f
                while (motion.advance(1f / 60, isOpen, instant = false)) { seconds += 1f / 60; assertTrue(name, seconds < 5f) }
                return seconds
            }
            val opening = run(true)
            assertTrue("$name $opening", opening in 0.5f..3.2f)
            assertTrue(layers.layers.indices.all { motion.at(it) == 1f } && motion.back == 1f)
            val closing = run(false)
            assertTrue("$name $closing", closing < opening)
            assertTrue(layers.layers.indices.all { motion.at(it) == 0f })
            assertFalse(motion.advance(1f / 60, isOpen = true, instant = true))
            assertEquals(1f, motion.back)
        }
    }

    @Test
    fun `what lies on top leaves first and comes home last`() {
        val layers = ExplodedArt.load(assets, dishes.getValue("nasi_lemak_biasa")).layers.layers
        val (high, low) = layers.filter { !it.isBase }.sortedBy { it.middleY }.let { it.first() to it.last() }
        assertTrue(high.open.delay < low.open.delay)
        assertTrue(high.close.delay > low.close.delay)
        // Nothing swings past its place.
        for (spring in layers.flatMap { listOf(it.open, it.close) }) assertTrue(spring.damping * spring.damping >= 4 * spring.stiffness)
    }

    @Test
    fun `every topping that leaves its plate becomes something in the air`() {
        val plates = ExplodedPlate.all(assets)
        for ((name, plate) in plates) {
            val own = ExplodedArt.load(assets, dishes.getValue(name)).plate!!
            assertEquals(name, plate.piles.size, own.layers.count { it.isNotEmpty() })
            for (pile in plate.piles) {
                assertTrue(name, pile.at.x + pile.size.width <= own.sheet.width && pile.at.y + pile.size.height <= own.sheet.height)
                assertTrue(name, pile.left > -6 && pile.left + pile.size.width < plate.size.width + 9 && pile.top + pile.size.height < plate.size.height + 1)
            }
        }
        assertTrue("cockles" in dishes.getValue("mee_kari").contains)
    }
}
