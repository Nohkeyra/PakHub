package com.example.feature.boxpreview

import com.example.core.scene3d.MeshBuilder
import com.example.core.scene3d.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** What a dish is served in. */
internal enum class Serving { BOX, BOWL, TRAY, POT, GLASS }

/** One dish on the table. [food] is null while its picture is on the way, and for a drink. */
internal data class TableDish(val id: String, val serving: Serving, val food: BoxFood? = null, val colour: Int = 0xFFB5651D.toInt())

/** Where everything stands: rows across the table, the longest side towards the guest. */
internal class TableLayout(count: Int) {
    private val rows = when {
        count <= 3 -> 1
        count <= 8 -> 2
        else -> ceil(count / 4f).toInt()
    }
    private val columns = ceil(count.coerceAtLeast(1) / rows.toFloat()).toInt()
    val halfWidth = columns * PITCH_X / 2 + EDGE
    val halfDepth = rows * PITCH_Z / 2 + EDGE

    /** The middle of each place, left to right and from the back to the front. */
    val places = List(count) { index ->
        val row = index / columns
        val inRow = minOf(columns, count - row * columns)
        Vec3((index % columns - (inRow - 1) / 2f) * PITCH_X, 0f, (row - (rows - 1) / 2f) * PITCH_Z)
    }

    companion object {
        const val PITCH_X = 3.1f
        const val PITCH_Z = 2.65f
        private const val EDGE = 0.4f
    }
}

/** The steel of a buffet, the glasses and the table itself. */
internal object TableModel {
    /** Food lies this high in a tray or a pot. */
    const val FOOD_HEIGHT = 0.74f

    /** The buffet is drawn at 30 cm for one step, so its cloth nearly touches the floor of the hall. */
    const val PER_METRE = 1 / 0.3f
    const val FLOOR = -Hall.TABLE_HEIGHT * PER_METRE
    private const val CLOTH_DROP = 2.42f

    private const val HALF_X = 1.13f
    private const val HALF_Z = 0.83f
    private const val POT = 0.97f
    private const val CORNER_SIDES = 8

    private val STEEL = linear(0xF4F4F2)
    private val STEEL_SHADE = linear(0xC4C6C8)
    private val STEEL_DARK = linear(0x7A7C7E)
    private val GLASS = linear(0xDCE8EA)
    private val LINEN = linear(0xCDBB9C)
    private const val SHINE = 5f

    /** One step of an outline: how far out from the middle, how high, and what it is made of there. */
    private class Ring(val x: Float, val z: Float, val radius: Float, val y: Float, val colour: FloatArray, val gloss: Float)

    fun tray() = MeshBuilder().apply {
        fun ring(out: Float, y: Float, colour: FloatArray, radius: Float = 0.1f) =
            Ring(HALF_X + out, HALF_Z + out, maxOf(0.03f, radius + out), y, colour, SHINE)
        loft(
            listOf(
                ring(0.0f, 0.27f, STEEL_DARK), ring(0.06f, 0.3f, STEEL_SHADE), ring(0.08f, 0.62f, STEEL), ring(0.2f, 0.66f, STEEL_SHADE),
                ring(0.23f, 0.72f, STEEL), ring(0.21f, 0.79f, STEEL), ring(0.06f, 0.81f, STEEL), ring(0.02f, 0.77f, STEEL),
                ring(-0.03f, 0.66f, STEEL_SHADE), Ring(0f, 0f, 0f, 0.65f, STEEL_SHADE, 0f),
            ),
        )
        for (x in listOf(-1, 1)) for (z in listOf(-1, 1)) leg(x * (HALF_X - 0.02f), z * (HALF_Z - 0.02f))
        for (x in listOf(-0.5f, 0.5f)) burner(x)
    }.build()

    fun pot() = MeshBuilder().apply {
        fun ring(radius: Float, y: Float, colour: FloatArray) = Ring(radius, radius, radius, y, colour, SHINE)
        loft(
            listOf(
                ring(0.7f, 0.2f, STEEL_DARK), ring(0.88f, 0.26f, STEEL_SHADE), ring(1.0f, 0.42f, STEEL), ring(1.02f, 0.74f, STEEL),
                ring(1.13f, 0.77f, STEEL_SHADE), ring(1.15f, 0.82f, STEEL), ring(1.12f, 0.85f, STEEL), ring(1.0f, 0.84f, STEEL),
                ring(POT, 0.7f, STEEL_SHADE), Ring(0f, 0f, 0f, 0.69f, STEEL_SHADE, 0f),
            ),
        )
        for (side in 0 until 4) leg(0.72f * cos(QUARTER * (side + 0.5f)), 0.72f * sin(QUARTER * (side + 0.5f)))
        burner(0f)
    }.build()

    /** Four glasses on a small steel tray. */
    fun glasses(drink: Int) = MeshBuilder().apply {
        fun plate(out: Float, y: Float, colour: FloatArray) = Ring(0.95f + out, 0.78f + out, 0.2f + out, y, colour, SHINE)
        loft(listOf(plate(0f, 0.01f, STEEL_DARK), plate(0.08f, 0.1f, STEEL), plate(0.03f, 0.1f, STEEL), plate(-0.02f, 0.04f, STEEL_SHADE), Ring(0f, 0f, 0f, 0.04f, STEEL_SHADE, SHINE)))
        val colour = linear(drink)
        val deep = FloatArray(3) { colour[it] * 0.55f }
        for (x in listOf(-0.43f, 0.43f)) for (z in listOf(-0.36f, 0.36f)) {
            fun ring(radius: Float, y: Float, tint: FloatArray, gloss: Float = 4f) = Ring(radius, radius, radius, y, tint, gloss)
            loft(
                listOf(
                    ring(0.2f, 0.05f, GLASS), ring(0.23f, 0.09f, GLASS), ring(0.235f, 0.13f, deep), ring(0.27f, 0.5f, colour), ring(0.3f, 0.86f, colour),
                    ring(0.301f, 0.87f, GLASS), ring(0.312f, 1.0f, GLASS), ring(0.297f, 1.01f, GLASS), ring(0.286f, 0.88f, GLASS), ring(0.284f, 0.87f, deep),
                    ring(0.2f, 0.87f, colour), Ring(0f, 0f, 0f, 0.87f, colour, 4f),
                ),
                x, z,
            )
        }
    }.build()

    /** Linen that hangs in folds. The batik lies on it, see [runner]. */
    fun cloth(halfWidth: Float, halfDepth: Float) = MeshBuilder().apply {
        val round = 0.25f
        fun ring(out: Float, y: Float) = Ring(halfWidth + out, halfDepth + out, round + out, y, LINEN, 0f)
        loft(listOf(ring(0f, -0.05f), ring(-0.05f, 0f), Ring(0f, 0f, 0f, 0f, LINEN, 0f)), weave = WEAVE)
        skirt(halfWidth, halfDepth, round)
    }.build()

    /** The batik along the middle of the table, [half] deep to each side. Its two ends hang down. */
    fun runner(halfWidth: Float, half: Float) = MeshBuilder().apply {
        val end = halfWidth + 0.075f
        // The batik keeps its shape: one picture is as wide as one and a half times the depth.
        val perUnit = 1 / (half * 2 * 1.5f)
        val steps = listOf(-end to -0.95f, -end to -0.06f, -halfWidth to 0.012f, halfWidth to 0.012f, end to -0.06f, end to -0.95f)
        var along = 0f
        for ((from, to) in steps.zipWithNext()) {
            val length = hypot(to.first - from.first, to.second - from.second)
            val normal = Vec3(-(to.second - from.second) / length, (to.first - from.first) / length, 0f)
            val u = along * perUnit
            along += length
            val v = along * perUnit
            fun corner(point: Pair<Float, Float>, z: Float, place: Float) =
                vertex(Vec3(point.first, point.second, z * half), normal, place, (z + 1) / 2, floatArrayOf(0.62f, 0.62f, 0.62f), 0.1f)
            corner(from, 1f, u); corner(to, 1f, v); corner(to, -1f, v)
            corner(from, 1f, u); corner(to, -1f, v); corner(from, -1f, u)
        }
    }.build()

    /** How often the picture of the linen repeats in one step. */
    private const val WEAVE = 6f
    private const val QUARTER = (PI / 2).toFloat()

    private fun MeshBuilder.leg(x: Float, z: Float) {
        fun ring(radius: Float, y: Float) = Ring(radius, radius, radius, y, STEEL_SHADE, SHINE)
        loft(listOf(ring(0.07f, 0f), ring(0.07f, 0.02f), ring(0.045f, 0.04f), ring(0.045f, 0.4f)), x, z, corner = 3)
    }

    private fun MeshBuilder.burner(x: Float) {
        fun ring(radius: Float, y: Float) = Ring(radius, radius, radius, y, STEEL_DARK, SHINE)
        loft(listOf(ring(0.17f, 0f), ring(0.17f, 0.17f), ring(0f, 0.17f)), x, 0f, corner = 5)
    }

    /** Joins the rings, from outside underneath to the middle on top, with walls that face outwards. */
    private fun MeshBuilder.loft(rings: List<Ring>, x: Float = 0f, z: Float = 0f, corner: Int = CORNER_SIDES, weave: Float = 0f) {
        val sides = (corner + 1) * 4
        fun angle(side: Int): Float {
            val turn = side % sides
            return QUARTER * (turn / (corner + 1) + (turn % (corner + 1)) / corner.toFloat())
        }
        fun facing(side: Int) = Vec3(sin(angle(side)), 0f, cos(angle(side)))
        fun point(ring: Ring, side: Int): Vec3 {
            val quarter = (side % sides) / (corner + 1)
            val signX = if (quarter < 2) 1 else -1
            val signZ = if (quarter == 0 || quarter == 3) 1 else -1
            val out = facing(side) * ring.radius
            return Vec3(x + signX * (ring.x - ring.radius) + out.x, ring.y, z + signZ * (ring.z - ring.radius) + out.z)
        }
        for ((from, to) in rings.zipWithNext()) {
            val across = to.x - from.x
            val rise = to.y - from.y
            val length = hypot(across, rise)
            fun put(ring: Ring, side: Int) {
                val normal = facing(side) * (rise / length) + Vec3(0f, -across / length, 0f)
                val place = point(ring, side)
                vertex(place, normal, place.x * weave, place.z * weave, ring.colour, ring.gloss)
            }
            // A round ring has no straight sides, so some triangles have no surface.
            fun triangle(vararg corners: Pair<Ring, Int>) {
                val (a, b, c) = corners.map { point(it.first, it.second) }
                val surface = (b - a).cross(c - a)
                if (surface.dot(surface) > 1e-12f) corners.forEach { put(it.first, it.second) }
            }
            for (side in 0 until sides) {
                triangle(from to side, from to side + 1, to to side + 1)
                triangle(from to side, to to side + 1, to to side)
            }
        }
    }

    /** The hanging side of the cloth: the folds grow deeper towards the floor. */
    private fun MeshBuilder.skirt(halfWidth: Float, halfDepth: Float, round: Float) {
        val straightX = 2 * (halfWidth - round)
        val straightZ = 2 * (halfDepth - round)
        val arc = QUARTER * round
        val total = 2 * (straightX + straightZ) + 4 * arc
        val waves = (total / 0.62f).toInt()
        val steps = waves * 8
        // Walks round the table: the front, the right, the back and the left, with a corner after each.
        fun edge(at: Float): Pair<Vec3, Vec3> {
            var left = at.mod(total)
            val sides = listOf(straightX, straightZ, straightX, straightZ)
            for (side in 0 until 4) {
                val out = Vec3(sin(QUARTER * side), 0f, cos(QUARTER * side))
                val along = Vec3(cos(QUARTER * side), 0f, -sin(QUARTER * side))
                val reach = if (side % 2 == 0) halfDepth else halfWidth
                if (left <= sides[side]) return (out * reach + along * (left - sides[side] / 2)) to out
                left -= sides[side]
                if (left <= arc) {
                    val turn = QUARTER * side + left / round
                    val turned = Vec3(sin(turn), 0f, cos(turn))
                    val centre = out * (reach - round) + along * (sides[side] / 2)
                    return (centre + turned * round) to turned
                }
                left -= arc
            }
            return edge(0f)
        }
        fun point(step: Int, down: Float): Vec3 {
            val at = step.mod(steps) * total / steps
            val (place, out) = edge(at)
            val wave = sin(2 * PI.toFloat() * waves * at / total) + 0.35f * sin(2 * PI.toFloat() * (waves / 2) * at / total + 1f)
            return place + out * (0.05f * down + 0.085f * wave * down) + Vec3(0f, -0.05f - (CLOTH_DROP - 0.05f) * down, 0f)
        }
        val levels = listOf(0f, 0.08f, 0.25f, 0.5f, 1f)
        fun put(step: Int, level: Int) {
            val down = levels[level]
            val sideways = point(step + 1, down) - point(step - 1, down)
            val upwards = point(step, maxOf(0f, down - 0.05f)) - point(step, down + 0.05f)
            val shade = 1 - 0.45f * abs(down)
            vertex(
                point(step, down), sideways.cross(upwards).unit(), step * total / steps * WEAVE, down * CLOTH_DROP * WEAVE,
                FloatArray(3) { LINEN[it] * shade }, 0f,
            )
        }
        for (step in 0 until steps) for (level in 0 until levels.size - 1) {
            put(step, level + 1); put(step + 1, level + 1); put(step + 1, level)
            put(step, level + 1); put(step + 1, level); put(step, level)
        }
    }
}
