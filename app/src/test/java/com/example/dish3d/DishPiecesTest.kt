package com.example.feature.dish3d

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.scene3d.MeshBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** The dishes that come apart: files, solids and places. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DishPiecesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val names = context.assets.list("dishes/pieces").orEmpty().filter { it.endsWith(".json") }.map { it.removeSuffix(".json") }
    private val frame = DishFrame(412f, 860f, 206f, 340f, 526f, 220f, 0.97f, 185f)

    @Test
    fun `every dish of the menu that has parts finds them by its picture`() {
        assertTrue("No dish-parts assets found", names.isNotEmpty())
        assertEquals(names.size, names.distinct().size)
        val menu = context.assets.open("default_menu.json").bufferedReader().readText()
        for (name in names) assertTrue(name, "/$name.webp" in menu)
        assertEquals("soto_ayam", DishPieces.find(context.assets, "/assets/dishes/cutouts/soto_ayam.webp"))
        assertEquals("mee_kari", DishPieces.find(context.assets, "/assets/dishes/cutouts/mee_kari.webp"))
        assertNull(DishPieces.find(context.assets, "/assets/dishes/cutouts/air_mineral_botol.webp"))
        assertNull(DishPieces.find(context.assets, null))
    }

    @Test
    fun `every part is a solid that can be drawn`() {
        for (name in names) {
            val dish = DishPieces.read(context.assets, name)
            val bitmap = context.assets.open(DishPieces.sheet(name)).use { BitmapFactory.decodeStream(it) }
            val pixels = IntArray(bitmap.width * bitmap.height).also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }
            val sheet = Sheet(pixels, bitmap.width, bitmap.height)
            val sideShells = if (dish.vessel.isBowl) emptyList() else dish.pieces.filter { PieceMesh.isSideBowl(it) }.map {
                PieceMesh.ramekin(minOf(it.width, it.height) * 0.46f)
            }
            val solids = dish.pieces.map { PieceMesh.of(it, sheet, dish.vessel.seenFrom) } + PieceMesh.vessel(dish.vessel) + sideShells
            for ((index, solid) in solids.withIndex()) {
                val corners = solid.corners.size / MeshBuilder.STRIDE
                assertTrue("$name $index has $corners corners", corners in 100..65_535)
                assertTrue("$name $index", solid.order.size > 300 && solid.order.size % 3 == 0)
                assertTrue("$name $index", solid.order.all { (it.toInt() and 0xffff) < corners })
                assertTrue("$name $index", solid.corners.all { it.isFinite() })
                val used = solid.order.map { it.toInt() and 0xffff }.distinct()
                for (corner in used) {
                    val k = corner * MeshBuilder.STRIDE
                    val length = (3..5).map { solid.corners[k + it] }.sumOf { (it * it).toDouble() }
                    assertEquals("$name $index", 1.0, length, 0.01)
                    assertTrue("$name $index", solid.corners[k + 6] in 0f..1f && solid.corners[k + 7] in 0f..1f)
                }
            }
        }
    }

    @Test
    fun `a whole dish lies where its picture lies`() {
        for (name in names) {
            val dish = DishPieces.read(context.assets, name)
            val motion = DishMotion(dish)
            for (piece in dish.pieces.filter { it.kind != DishPieces.Kind.POOL }) {
                val pose = motion.piece(piece, DishView(frame))
                assertEquals(206 + (piece.x - 256) * 220 / 512, 206 + pose.at.x, 0.1f)
                assertEquals(340 + (piece.y - 256) * 220 / 512, 430 - pose.at.y, 0.1f)
                assertEquals(220 / 512f, pose.scale, 0.001f)
            }
        }
    }

    @Test
    fun `apart every named part is on the screen, above the plate and on the side of its name`() {
        for (name in names) {
            val dish = DishPieces.read(context.assets, name)
            val motion = DishMotion(dish)
            val view = DishView(frame, open = 1f)
            assertTrue("$name has ${dish.labels.size} labels", dish.labels.size in 2..9)
            for (label in dish.labels) {
                partName(label.name)
                val (x, y) = motion.anchor(label.part, view)
                assertTrue("$name ${label.name} at $x, $y", x in 60f..352f && y in 30f..560f)
                assertTrue("$name ${label.name} at $x", if (label.isRight) x > 160 else x < 252)
            }
            for (side in listOf(true, false)) {
                val heights = dish.labels.filter { it.isRight == side }.map { it.height }.sorted()
                assertTrue("$name: names too close", heights.zipWithNext().all { (low, high) -> high - low >= 44 })
            }
        }
    }

    @Test
    fun `soup never leaves its bowl and condensed milk is named on its stream`() {
        for (name in names) {
            val dish = DishPieces.read(context.assets, name)
            assertEquals(name, dish.vessel.isBowl, dish.vessel.gravy != null)
            val named = dish.pieces.mapNotNull { it.name }
            val inBowl = dish.labels.map { it.part }.toSet() - named.toSet()
            // Teh tarik and Milo pour their condensed milk, so it has a name and no part.
            val poured = name == "teh_tarik" || name == "milo"
            assertEquals(name, if (dish.vessel.isBowl || poured) 1 else 0, inBowl.size)
        }
    }

    /**
     * What a guest with an allergy looks for. The Hub's dishRiseLayout.test.ts keeps the same list. The owner confirmed the
     * first six on 31 Dec 2026; the others stand in the menu text, in the name of the dish, were already named in one app, or
     * are in most published recipes: ghee, belacan in Asam Pedas, dried shrimp in Lontong, Mee Siam and Mee Rebus.
     */
    @Test
    fun `what a guest may not be able to eat has its name`() {
        val parts = mapOf(
            "nasi_goreng_cina" to listOf("prawns", "scrambled_egg"),
            "nasi_goreng_kampung" to listOf("sambal_belacan", "anchovies", "fried_egg"),
            "bihun_goreng" to listOf("omelette"),
            "rojak_singapore" to listOf("egg", "tofu", "petis_sauce", "peanuts", "cakoi"),
            "lontong_singapore" to listOf("egg", "tofu", "dried_shrimp"),
            "mee_siam" to listOf("egg", "tofu", "dried_shrimp"),
            "mee_rebus" to listOf("egg", "tofu", "dried_shrimp"),
            "asam_pedas" to listOf("fish", "belacan"),
            "nasi_lemak_sambal_sotong" to listOf("anchovies", "squid", "egg", "peanuts"),
            "pucuk_paku_masak_lemak" to listOf("dried_shrimp"),
            "kerabu" to listOf("sambal_belacan", "anchovies"),
            "kangkung_belacan" to listOf("sambal_belacan", "dried_shrimp"),
            "asam_laksa" to listOf("laksa_broth", "petis"),
            "laksa_johor" to listOf("laksa_johor_gravy", "sambal_belacan"),
            "sayur_campur" to listOf("oyster_sauce"),
            "taugeh_goreng" to listOf("salted_fish", "tofu"),
            "roti_telur" to listOf("egg_filling"),
            "roti_canai" to listOf("butter"),
            "roti_boom" to listOf("butter"),
            "bergedil" to listOf("egg_coating", "beef", "sambal_kicap"),
            "mee_soto" to listOf("patty", "sambal_kicap"),
            "bubur_ayam" to listOf("cakoi"),
            "pisang_goreng_crisp" to listOf("batter_crumbs", "sambal_kicap"),
            "udang_goreng_tepung" to listOf("prawns", "batter_crumbs"),
            "nasi_tomato" to listOf("ghee"),
            "nasi_minyak" to listOf("ghee"),
            "nasi_briyani" to listOf("ghee"),
        )
        for ((dish, wanted) in parts) {
            val named = DishPieces.read(context.assets, dish).labels.map { it.name }
            assertTrue("$dish misses ${wanted - named.toSet()}", named.containsAll(wanted))
        }
    }

    /** The owner's words of 25 Dec 2026: the ingredients are the same in both apps, and Mee Kari has no cockles. */
    @Test
    fun `mee kari has everything the restaurant puts in it`() {
        val named = DishPieces.read(context.assets, "mee_kari").labels.map { it.name }.sorted()
        val wanted = listOf(
            "bean_sprouts", "celery_leaf", "curry_gravy", "egg", "fishball", "fried_shallots", "red_chilli", "tofu", "yellow_noodles",
        )
        assertEquals(wanted, named)
    }

    @Test
    fun `sauce stays on its plate all the way`() {
        val dish = DishPieces.read(context.assets, "daging_masak_merah")
        val motion = DishMotion(dish)
        val sauce = dish.pieces.single { it.kind == DishPieces.Kind.POOL }
        for (step in 0..20) for (lean in listOf(-1f, 0f, 1f)) {
            val view = DishView(frame, open = step / 20f, leanX = lean, leanY = -lean)
            val plate = motion.vessel(view)
            val pose = motion.piece(sauce, view)
            assertEquals(plate.scale, pose.scale, 0f)
            assertEquals(plate.turnX, pose.turnX, 0f)
            assertEquals(plate.turnY, pose.turnY, 0f)
            val away = listOf(pose.at.x - plate.at.x, pose.at.y - plate.at.y, pose.at.z - plate.at.z).maxOf { abs(it) }
            assertTrue("$away from the plate at $step", away < dish.vessel.radius * plate.scale * 0.03f)
        }
    }

    @Test
    fun `a lively dish flies past its place and settles, a calm one rises without`() {
        fun furthest(name: String): Float {
            val dish = DishPieces.read(context.assets, name)
            val motion = DishMotion(dish)
            val piece = dish.pieces.filter { it.kind != DishPieces.Kind.POOL }.maxBy { it.place.height }
            fun size(open: Float) = motion.piece(piece, DishView(frame, open = open)).scale
            val whole = size(0f)
            return (1..40).maxOf { (size(it / 40f) - whole) / (size(1f) - whole) }
        }
        assertTrue(furthest("nasi_goreng_kampung") > 1.02f)
        assertTrue(furthest("roti_canai") < 1.02f)
    }

    @Test
    fun `what bursts, pours or is drunk has its pictures`() {
        val crumbs = CrumbPictures.read(context.assets)
        var cups = 0
        var streams = 0
        for (name in names) {
            val dish = DishPieces.read(context.assets, name)
            if (dish.crumbs.isNotEmpty()) assertTrue(name, crumbs.of(dish.crumbs).isNotEmpty() && !dish.isCalm)
            val sheet = context.assets.open(DishPieces.sheet(name)).use { BitmapFactory.decodeStream(it) }
            // Old graphics chips take no other sizes.
            assertTrue(name, Integer.bitCount(sheet.width) == 1 && Integer.bitCount(sheet.height) == 1)
            for (cut in listOfNotNull(dish.pour?.cut, dish.vessel.cup)) {
                assertTrue(name, cut.x + cut.width <= sheet.width && cut.y + cut.height <= sheet.height)
            }
            if (dish.pour != null) {
                streams++
                assertTrue(name, dish.isCalm)
                assertEquals(name, dish.vessel.isCup, dish.pour?.foot != null)
            }
            if (dish.vessel.isCup) cups++
        }
        assertEquals(10, cups)
        assertEquals(13, streams)
    }

    @Test
    fun `a cup stays upright while what is in it comes out`() {
        val dish = DishPieces.read(context.assets, "teh_tarik")
        val motion = DishMotion(dish)
        for (step in 0..10) {
            val cup = motion.vessel(DishView(frame, open = step / 10f, leanX = 0.5f))
            assertEquals(0f, cup.turnX, 0f)
            assertEquals(0f, cup.turnY, 0f)
        }
    }
}
