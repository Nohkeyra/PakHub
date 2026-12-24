package com.example.feature.boxpreview

import com.example.core.scene3d.MeshBuilder
import com.example.core.scene3d.Vec3
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BoxPacking
import com.example.domain.booking.MenuDish
import com.example.domain.booking.ServingStyle
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class KraftBoxTest {
    private val food = FloatArray((KraftBox.FOOD_COLUMNS + 1) * (KraftBox.FOOD_ROWS + 1))

    @Test
    fun `every part is made of whole triangles that face the way they are drawn`() {
        val parts = mapOf(
            "body" to KraftBox.body(), "left" to KraftBox.leftFlap(), "right" to KraftBox.rightFlap(),
            "front" to KraftBox.frontFlap(), "back" to KraftBox.backFlap(), "tab" to KraftBox.backTab(),
            "print" to KraftBox.frontPrint(), "sticker" to KraftBox.sticker(), "food" to KraftBox.food(food),
            "bowl" to PaperBowl.body(), "lid" to PaperBowl.lid(), "lid sticker" to PaperBowl.sticker(), "soup" to PaperBowl.food(),
            "tray" to TableModel.tray(), "pot" to TableModel.pot(), "glasses" to TableModel.glasses(0xFFB05A20.toInt()),
            "table cloth" to TableModel.cloth(3.5f, 2f), "runner" to TableModel.runner(3.5f, 1.6f),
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
    fun `the lid clears the rim of the bowl and then sits on it`() {
        assertEquals(1.1f, LidPose(0f).turn, 0.001f)
        // The lid stands on the table while the bowl is open: its lowest edge neither sinks nor floats.
        assertEquals(0f, LidPose(0f).y - 1.075f * sin(1.1f), 0.05f)
        for (step in 0..100) {
            val lid = LidPose(step / 100f)
            val isOverBowl = abs(lid.z) < 1f
            val lowest = lid.y - 1.075f * sin(lid.turn) - 0.032f
            if (isOverBowl && step < 82) assertTrue("$step", lowest > 0.55f)
        }
        val closed = LidPose(1f)
        assertEquals(PaperBowl.HEIGHT, closed.y, 0.001f)
        assertEquals(0f, closed.z, 0f)
        assertEquals(0f, closed.turn, 0f)
    }

    @Test
    fun `only the opening of a bowl seen from the side becomes soup`() {
        // An oval opening 80 wide and 60 high, and the narrower outside of the bowl below it.
        val size = 100
        val pixels = IntArray(size * size) { index ->
            val x = index % size - 49.5f
            val y = index / size - 39.5f
            val isOpening = x * x / 1600 + y * y / 900 <= 1
            val isOutside = y > 0 && x * x / 1600 + y * y / 2500 <= 1
            if (isOpening || isOutside) 0xFF804020.toInt() else 0
        }
        val opening = FoodLiner.findOpening(pixels, size, size)!!
        assertEquals(50f, opening.cx, 0.5f)
        assertEquals(40f, opening.cy, 2f)
        assertEquals(40f, opening.rx, 0.5f)
        assertEquals(30f, opening.ry, 2f)
        assertNull(FoodLiner.findOpening(IntArray(4), 2, 2))
    }

    @Test
    fun `the finger cannot turn the carton upside down or lose it`() {
        val view = BoxView().turned(9f, 50f, 100f)
        assertTrue(view.tilt < PI / 2)
        assertEquals(4.2f, view.distance, 0f)
        assertEquals(0.25f, view.turned(0f, -50f, 0.001f).tilt, 0f)
        assertEquals(9.5f, view.turned(0f, 0f, 0.001f).distance, 0f)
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
    fun `every packed dish is offered and soup goes in a bowl`() {
        fun dish(id: String, category: String = "lunch") = MenuDish(id, nameBm = id, category = category)
        val draft = BookingDraft(
            dishes = listOf(dish("ayam_masak_merah"), dish("mee_kari_sarapan", "breakfast"), dish("teh_o", MenuDish.DRINKS)),
        )
        assertEquals(listOf("ayam_masak_merah" to false, "mee_kari_sarapan" to true), packedDishes(draft).map { it.id to BoxPacking.usesBowl(it) })
        assertEquals(emptyList<MenuDish>(), packedDishes(draft.copy(servingStyle = ServingStyle.BUFFET)))
        // A dish the owner added himself is recognised by its name.
        assertTrue(BoxPacking.usesBowl(MenuDish("x1", nameBm = "Kari Kambing", category = "lunch")))
    }

    @Test
    fun `the table shows the whole order and no dish stands on another`() {
        fun dish(id: String) = MenuDish(id, nameBm = id, category = "lunch")
        val one = BookingDraft(dishes = listOf(dish("a")))
        assertEquals(emptyList<MenuDish>(), tableDishes(one))
        assertEquals(1, tableDishes(one.copy(servingStyle = ServingStyle.BUFFET)).size)
        assertEquals(2, tableDishes(one.copy(dishes = listOf(dish("a"), dish("b")))).size)
        assertTrue(hasPreview(one))
        assertEquals(false, hasPreview(BookingDraft()))
        for (count in 1..40) {
            val layout = TableLayout(count)
            assertEquals(count, layout.places.size)
            layout.places.forEachIndexed { index, place ->
                assertTrue("$count", abs(place.x) + TableLayout.PITCH_X / 2 <= layout.halfWidth && abs(place.z) + TableLayout.PITCH_Z / 2 <= layout.halfDepth)
                for (other in layout.places.drop(index + 1)) {
                    assertTrue("$count", abs(place.x - other.x) > 3f || abs(place.z - other.z) > 2.6f)
                }
            }
        }
    }

    @Test
    fun `the file of the hall is whole`() {
        val file = java.nio.ByteBuffer.wrap(java.io.File("src/main/assets/hall/hall.bin").readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val corners = file.getInt(0)
        val count = file.getInt(4)
        val floor = file.getInt(8)
        assertEquals(16 + corners * 12 + count * 2, file.capacity())
        assertEquals(0, count % 3)
        assertTrue(floor in 3 until count && floor % 3 == 0)
        fun corner(index: Int) = (file.getShort(16 + corners * 12 + index * 2).toInt() and 0xFFFF).also { assertTrue(it < corners) }
        for (index in 0 until count) {
            val y = file.getShort(16 + corner(index) * 12 + 2)
            // The floor is drawn first; everything after it stands up.
            if (index < floor) assertTrue(y < 200)
        }
    }
}
