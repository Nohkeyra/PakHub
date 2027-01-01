package com.example.feature.dish3d

import android.content.res.AssetManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.feature.dish3d.DishMotion.Companion.mix
import kotlin.math.PI
import kotlin.math.sin
import org.json.JSONArray
import org.json.JSONObject

/**
 * The sheet below the upright picture, in the same file: the whole dish, the same dish without its toppings below it, then every topping by itself.
 * The same sheets as Wawasan Hub (explodedPlates.ts). Places on it are in dots, from the top left corner of the dish.
 */
internal class ExplodedPlate(
    /** The row where the upright picture ends and the sheet begins. */
    val from: Int,
    /** The left edge of the dish in the upright picture; its top is the rim. */
    val left: Float,
    /** Dots of the upright picture for one dot of the sheet. */
    val scale: Float,
    val size: IntSize,
    val emptyTop: Int,
    /** Rows of the sheet that stand out above the rim, such as a spoon or a slice of orange. */
    val above: Float,
    val piles: List<Pile>,
    /** Where ingredients touch in the air, which is which, for every dot of the coarse map. */
    val parts: IntArray?,
) {
    /** A topping cut from the whole dish. */
    class Pile(val at: IntOffset, val size: IntSize, val left: Float, val top: Float, private val to: List<Float>) {
        /** What floats with its middle here came from this topping. */
        fun becomes(middle: Offset) = middle.y in to[0]..to[1] && (to.size < 4 || middle.x in to[2]..to[3])
    }

    companion object {
        @Volatile
        private var plates: Map<String, ExplodedPlate>? = null

        fun all(assets: AssetManager) = plates ?: assets.open("${DishExploded.FOLDER}/plates.json").bufferedReader().use { JSONObject(it.readText()) }
            .let { json -> json.keys().asSequence().associateWith { read(json.getJSONObject(it)) } }.also { plates = it }

        private fun read(json: JSONObject, from: Int = json.getInt("from")) = ExplodedPlate(
            from, json.getDouble("left").toFloat(), json.getDouble("scale").toFloat(), IntSize(json.getInt("width"), json.getInt("height")), json.getInt("emptyTop") - from, json.optDouble("above", 0.0).toFloat(),
            json.getJSONArray("piles").let { piles ->
                List(piles.length()) { index ->
                    val pile = piles.getJSONObject(index)
                    val at = pile.getJSONArray("at")
                    val to = pile.getJSONArray("to")
                    Pile(
                        IntOffset(at.getInt(0), at.getInt(1) - from), IntSize(at.getInt(2), at.getInt(3)),
                        pile.getDouble("left").toFloat(), pile.getDouble("top").toFloat(), List(to.length()) { to.getDouble(it).toFloat() },
                    )
                }
            },
            json.optJSONArray("parts")?.let(::runs),
        )

        /** Runs of dots and their part, laid out again. */
        private fun runs(packed: JSONArray): IntArray {
            val out = IntArray((0 until packed.length() step 2).sumOf { packed.getInt(it) })
            var at = 0
            for (run in 0 until packed.length() step 2) repeat(packed.getInt(run)) { out[at++] = packed.getInt(run + 1) }
            return out
        }
    }
}

/** The sheet of a dish tied to what floats above it. */
internal class PlateArt(val plate: ExplodedPlate, val sheet: ImageBitmap, private val middles: List<Offset>, base: Int) {
    /** For every layer the topping it comes from, or -1 when it rises out of the middle of the dish. */
    val pile = middles.mapIndexed { index, middle -> if (index == base) -1 else plate.piles.indexOfFirst { it.becomes(middle) } }

    /** For every topping the layers it turns into. */
    val layers = plate.piles.indices.map { topping -> pile.indices.filter { pile[it] == topping } }

    fun middle(layer: Int) = middles[layer]

    /** The middle of what a topping turns into. */
    val goals = layers.map { own -> if (own.isEmpty()) Offset.Zero else own.fold(Offset.Zero) { sum, layer -> sum + middles[layer] } / own.size.toFloat() }
}

/**
 * Each topping leaves its own place on the plate, turns into what floats while it is still low, and its place stays
 * empty until it is back. Drawn in the dots of the upright picture; [shift] is how far the dish itself has moved.
 */
internal fun DrawScope.drawPlate(art: ExplodedArt, own: PlateArt, motion: ExplodedMotion, shift: Offset, lean: Offset, arrived: Float, instant: Boolean) {
    val plate = own.plate
    val layers = art.layers.layers
    val corner = Offset(plate.left, art.rim - plate.above * plate.scale) + shift
    val share = layers.indices.map { if (it == art.base) 0f else motion.at(it).coerceIn(0f, 1f) }
    val away = share.max()

    fun dish(row: Int, alpha: Float) {
        if (alpha <= 0f) return
        withTransform({ translate(corner.x, corner.y); scale(plate.scale, plate.scale, Offset.Zero) }) {
            drawImage(own.sheet, IntOffset(0, row), plate.size, alpha = alpha * arrived, filterQuality = FilterQuality.High)
        }
    }
    // The emptied dish covers the whole one before that one goes, so the plate is never see-through.
    dish(0, 1 - soft((away - 0.07f) / 0.07f))
    dish(plate.emptyTop, soft(away / 0.07f))
    if (away <= 0f) return

    fun home(topping: Int) = plate.piles.getOrNull(topping)?.let { corner + Offset(it.left + it.size.width / 2f, it.top + it.size.height / 2f) * plate.scale }
        ?: (corner + Offset(plate.size.width / 2f, plate.size.height * 0.4f) * plate.scale)
    fun paint(picture: ImageBitmap, from: IntOffset, size: IntSize, middle: Offset, turn: Float, grow: Float, alpha: Float) {
        if (alpha <= 0.004f) return
        withTransform({
            translate(middle.x, middle.y)
            rotate(turn * 180f / PI.toFloat(), Offset.Zero)
            scale(grow, grow, Offset.Zero)
            translate(-size.width / 2f, -size.height / 2f)
        }) { drawImage(picture, from, size, alpha = alpha, filterQuality = FilterQuality.High) }
    }

    val time = motion.seconds
    // Where ingredients touch, they hover as one: no seam opens between them.
    val isJoined = plate.parts != null
    layers.forEachIndexed { index, layer ->
        if (index == art.base) return@forEachIndexed
        val at = share[index]
        val topping = own.pile[index]
        val from = home(topping)
        val middle = own.middle(index)
        val goal = own.goals.getOrElse(topping) { middle }
        val sway = if (instant) 0f else if (isJoined) sin(time * 1.4f) * 8f else sin(time * 1.5f + layer.phase) * (5f + layer.depth * 8f)
        val turn = if (instant || isJoined) 0f else sin(time * 1.3f + layer.phase) * 0.02f * at
        val piece = art.cut(index).picture
        paint(
            piece, IntOffset.Zero, IntSize(piece.width, piece.height),
            from + (goal - from) * at + (middle - goal) * mix(0.45f, 1f, at) + Offset(lean.x * layer.depth * LEAN_X * at, sway * at + lean.y * layer.depth * LEAN_Y * at),
            turn + (1 - at) * if (index % 2 == 1) 0.08f else -0.08f, mix(if (topping >= 0) 0.7f else 0.5f, 1f, at),
            // What has no place of its own on the plate shows only once it is clear of it.
            if (topping >= 0) soft((at - 0.04f) / 0.14f) else soft((at - 0.2f) / 0.35f),
        )
    }
    plate.piles.forEachIndexed { index, pile ->
        // A topping with nothing in the air to become fades where it lies.
        val lead = own.layers[index].firstOrNull()
        val at = if (lead == null) 0f else share[lead]
        val from = home(index)
        val middle = if (lead == null) from else from + (own.goals[index] - from) * at
        paint(own.sheet, pile.at, pile.size, middle, 0f, plate.scale * (1 - 0.15f * at), (1 - soft(((if (lead == null) away else at) - 0.08f) / 0.14f)) * arrived)
    }
}
