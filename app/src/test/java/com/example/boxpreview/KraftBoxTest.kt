package com.example.feature.boxpreview

import com.example.domain.booking.BookingDraft
import com.example.domain.booking.MenuDish
import com.example.domain.booking.ServingStyle
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sqrt

class KraftBoxTest {
    private val food = FloatArray((KraftBox.FOOD_COLUMNS + 1) * (KraftBox.FOOD_ROWS + 1))

    @Test
    fun `every part is made of whole triangles that face the way they are drawn`() {
        val parts = mapOf(
            "body" to KraftBox.body(), "left" to KraftBox.leftFlap(), "right" to KraftBox.rightFlap(),
            "front" to KraftBox.frontFlap(), "back" to KraftBox.backFlap(), "tab" to KraftBox.backTab(),
            "print" to KraftBox.frontPrint(), "sticker" to KraftBox.sticker(), "food" to KraftBox.food(food),
        )
        for ((name, data) in parts) {
            assertEquals(name, 0, data.size % (3 * MeshBuilder.STRIDE))
            for (corner in data.indices step 3 * MeshBuilder.STRIDE) {
                fun at(index: Int, offset: Int = 0) =
                    (corner + index * MeshBuilder.STRIDE + offset).let { Vec3(data[it], data[it + 1], data[it + 2]) }
                val normal = at(0, 3)
                assertEquals(name, 1f, sqrt(normal.dot(normal)), 0.001f)
                // A triangle that faces the other way would be invisible.
                assertTrue(name, (at(1) - at(0)).cross(at(2) - at(0)).dot(normal) > 0)
            }
        }
    }

    @Test
    fun `flaps close in carton order and lie flat`() {
        val open = FoldPose(0f)
        assertEquals(-0.85f, open.sides, 0.001f)
        assertEquals(1.4f, open.front, 0.001f)
        assertEquals(0f, open.tab, 0.001f)
        val middle = FoldPose(0.4f)
        assertEquals((PI / 2).toFloat(), middle.sides, 0.001f)
        assertEquals(-0.5f, middle.back, 0.001f)
        val closed = FoldPose(1f)
        assertEquals((PI / 2).toFloat(), -closed.front, 0.02f)
        assertEquals((PI / 2).toFloat(), closed.back, 0.02f)
        assertEquals(1.25f, closed.tab, 0.001f)
    }

    @Test
    fun `the finger cannot turn the carton upside down or lose it`() {
        val view = BoxView().turned(9f, 50f, 100f)
        assertTrue(view.tilt < PI / 2)
        assertEquals(4.2f, view.distance, 0f)
        assertEquals(0.25f, view.turned(0f, -50f, 0.001f).tilt, 0f)
        assertEquals(8f, view.turned(0f, 0f, 0.001f).distance, 0f)
    }

    @Test
    fun `the plate becomes paper but white rice in the middle stays`() {
        val size = 100
        val white = 0xFFF0F0F0.toInt()
        val pixels = IntArray(size * size) { index ->
            val x = index % size - 49.5f
            val y = index / size - 49.5f
            if (x * x + y * y <= 40 * 40) white else 0
        }
        val plate = FoodLiner.findPlate(pixels, size, size)!!
        assertArrayEquals(floatArrayOf(50f, 50f, 40f, 40f), floatArrayOf(plate.cx, plate.cy, plate.rx, plate.ry), 0.01f)
        val mound = FoodLiner.dress(pixels, size, size, plate)
        assertEquals(white, pixels[50 * size + 50])
        assertEquals(1f, mound[50 * size + 50], 0f)
        assertNotEquals(white, pixels[50 * size + 12])
        assertEquals(0f, mound[50 * size + 12], 0f)
        assertTrue(pixels.all { it ushr 24 == 255 })
        assertNull(FoodLiner.findPlate(IntArray(4), 2, 2))
    }

    @Test
    fun `only dishes that travel in a box are offered`() {
        fun dish(id: String, category: String = "lunch") = MenuDish(id, nameBm = id, category = category)
        val draft = BookingDraft(
            dishes = listOf(dish("ayam_masak_merah"), dish("mee_kari_sarapan", "breakfast"), dish("teh_o", MenuDish.DRINKS)),
        )
        assertEquals(listOf("ayam_masak_merah"), boxDishes(draft).map { it.id })
        assertEquals(emptyList<MenuDish>(), boxDishes(draft.copy(servingStyle = ServingStyle.BUFFET)))
        // A dish the owner added himself is recognised by its name.
        assertEquals(emptyList<MenuDish>(), boxDishes(BookingDraft(dishes = listOf(MenuDish("x1", nameBm = "Kari Kambing", category = "lunch")))))
    }
}
