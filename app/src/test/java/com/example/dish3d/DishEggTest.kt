package com.example.feature.dish3d

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The egg that cracks over the fried egg. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DishEggTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `the fried egg cracks an egg and is not taken apart`() {
        assertTrue(DishEgg.isFor("/assets/dishes/cutouts/telur_mata_sapi.webp"))
        assertFalse(DishEgg.isFor("/assets/dishes/cutouts/telur_dadar.webp"))
        assertFalse(DishEgg.isFor(null))
        assertNull(DishPieces.find(context.assets, "/assets/dishes/cutouts/telur_mata_sapi.webp"))
    }

    @Test
    fun `every part of the egg lies on its sheet`() {
        val sheet = context.assets.open(DishEgg.SHEET).use { BitmapFactory.decodeStream(it) }
        val cuts = listOf(DishEgg.whole, DishEgg.cracked, DishEgg.yolk.cut) + DishEgg.halves.map { it.cut }
        for (cut in cuts) assertTrue(cut.x + cut.width <= sheet.width && cut.y + cut.height <= sheet.height)
    }

    @Test
    fun `the shell ends up apart, one half on each side`() {
        val (left, right) = DishEgg.halves
        assertTrue(left.openX < left.closedX)
        assertTrue(right.openX > right.closedX)
    }
}
