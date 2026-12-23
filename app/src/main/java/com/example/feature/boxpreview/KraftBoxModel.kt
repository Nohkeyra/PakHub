package com.example.feature.boxpreview

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The large four-flap kraft carton, built in code: 160 x 115 mm base, 195 x 140 mm opening,
 * 62.5 mm tall. The shape is copied from `KraftLunchBox3D.tsx` in Pu.
 */
internal object KraftBox {
    /** The full width and depth of the cloth under the carton. */
    const val CLOTH_X = 4.05f
    const val CLOTH_Z = 2.7f

    private const val MM = 1.3f / 97.5f
    const val HEIGHT = 62.5f * MM
    const val BASE_X = 80f * MM
    const val BASE_Z = 57.5f * MM
    const val RIM_X = 97.5f * MM
    const val RIM_Z = 70f * MM
    private const val TAPER_X = RIM_X - BASE_X
    private const val TAPER_Z = RIM_Z - BASE_Z
    private const val THICKNESS = 0.008f
    private const val GUSSET_OFFSET = 0.006f
    private val WALL_ANGLE_X = atan(TAPER_X / HEIGHT)
    private val WALL_ANGLE_Z = atan(TAPER_Z / HEIGHT)

    private const val FLAP_INSET = 0.03f
    private const val FLAP_CHAMFER = 0.14f
    private const val SIDE_FLAP_LENGTH = 0.42f
    private const val SIDE_HALF = RIM_Z - FLAP_INSET
    private const val FRONT_FLAP_LENGTH = RIM_Z - 0.012f

    /** Reaches a little over the front flap, so no food shows through a closed lid. */
    const val BACK_FLAP_LENGTH = RIM_Z + 0.012f
    const val TAB_NECK = 0.08f

    /** The back flap rides one board thickness higher, so its tab clears the front flap. */
    const val BACK_FLAP_LIFT = 0.009f
    private const val SLOT_Y = 2 * RIM_Z - BACK_FLAP_LENGTH - TAB_NECK + 0.012f

    /** The carton is filled to about 80% of its height. */
    private const val FOOD_FILL = 0.8f
    const val FOOD_HEIGHT = HEIGHT * FOOD_FILL
    private const val FOOD_CROP = 1.22f
    private const val FOOD_RELIEF = 0.06f
    private const val FOOD_WIDTH = 2 * (BASE_X + TAPER_X * FOOD_FILL - 0.03f)
    private const val FOOD_DEPTH = 2 * (BASE_Z + TAPER_Z * FOOD_FILL - 0.012f)
    const val FOOD_ASPECT = FOOD_WIDTH / FOOD_DEPTH
    const val FOOD_COLUMNS = 40
    const val FOOD_ROWS = 28

    private val PAPER = linear(0xC29B6E)
    private val CREASE = linear(0x9E784D)
    private val SLOT = linear(0x3A2414)
    private const val OUTSIDE_GLOSS = 0.05f
    private const val INSIDE_GLOSS = 0.35f

    fun body() = MeshBuilder().apply {
        panel(quad(-BASE_X, 0f, BASE_Z, -BASE_X, 0f, -BASE_Z, BASE_X, 0f, -BASE_Z, BASE_X, 0f, BASE_Z))
        panel(quad(-BASE_X, 0f, BASE_Z, BASE_X, 0f, BASE_Z, RIM_X, HEIGHT, RIM_Z, -RIM_X, HEIGHT, RIM_Z))
        panel(quad(BASE_X, 0f, -BASE_Z, -BASE_X, 0f, -BASE_Z, -RIM_X, HEIGHT, -RIM_Z, RIM_X, HEIGHT, -RIM_Z))
        panel(quad(-BASE_X, 0f, -BASE_Z, -BASE_X, 0f, BASE_Z, -RIM_X, HEIGHT, RIM_Z, -RIM_X, HEIGHT, -RIM_Z))
        panel(quad(BASE_X, 0f, BASE_Z, BASE_X, 0f, -BASE_Z, RIM_X, HEIGHT, -RIM_Z, RIM_X, HEIGHT, RIM_Z))
        for (side in listOf(-1f, 1f)) for (end in listOf(-1f, 1f)) gusset(side, end)
    }.build()

    /** Both halves of a corner web lie flat against the inside of the short wall. */
    private fun MeshBuilder.gusset(side: Float, end: Float) {
        val web = listOf(
            Vec3(side * BASE_X, 0f, end * BASE_Z),
            Vec3(side * RIM_X, HEIGHT, end * RIM_Z),
            Vec3(side * (RIM_X - 0.063f * TAPER_X / HEIGHT), HEIGHT - 0.063f, end * (RIM_Z - 0.42f)),
        ).let { if (side * end < 0) it.reversed() else it }
        for (layer in 1..2) {
            val distance = layer * GUSSET_OFFSET
            panel(web.map { Vec3(it.x - side * cos(WALL_ANGLE_X) * distance, it.y + sin(WALL_ANGLE_X) * distance, it.z) })
        }
    }

    /** Flaps start at their hinge and point up; the renderer turns them about it. */
    fun rightFlap() = MeshBuilder().apply { panel(sideFlap, isFlap = true) }.build()

    fun leftFlap() = MeshBuilder().apply { panel(sideFlap.reversed(), isFlap = true) }.build()

    fun frontFlap() = MeshBuilder().apply {
        panel(longFlap(FRONT_FLAP_LENGTH), isFlap = true)
        val z = THICKNESS / 2 + 0.002f
        flat(quad(-0.18f, SLOT_Y - 0.009f, z, 0.18f, SLOT_Y - 0.009f, z, 0.18f, SLOT_Y + 0.009f, z, -0.18f, SLOT_Y + 0.009f, z), SLOT)
    }.build()

    fun backFlap() = MeshBuilder().apply {
        panel(longFlap(BACK_FLAP_LENGTH).reversed(), isFlap = true)
        val top = BACK_FLAP_LENGTH + TAB_NECK
        panel(
            quad(-0.09f, BACK_FLAP_LENGTH, 0f, 0.09f, BACK_FLAP_LENGTH, 0f, 0.09f, top, 0f, -0.09f, top, 0f).reversed(),
            isFlap = true,
        )
    }.build()

    fun backTab() = MeshBuilder().apply {
        panel(
            listOf(
                Vec3(-0.17f, 0f, 0f), Vec3(0.17f, 0f, 0f), Vec3(0.2f, 0.05f, 0f),
                Vec3(0.14f, 0.12f, 0f), Vec3(-0.14f, 0.12f, 0f), Vec3(-0.2f, 0.05f, 0f),
            ).reversed(),
            isFlap = true,
        )
    }.build()

    private val sideFlap = listOf(
        Vec3(0f, 0f, -SIDE_HALF), Vec3(0f, SIDE_FLAP_LENGTH, -SIDE_HALF + SIDE_FLAP_LENGTH),
        Vec3(0f, SIDE_FLAP_LENGTH, SIDE_HALF - SIDE_FLAP_LENGTH), Vec3(0f, 0f, SIDE_HALF),
    )

    private fun longFlap(length: Float): List<Vec3> {
        val half = RIM_X - FLAP_INSET
        return listOf(
            Vec3(-half, 0f, 0f), Vec3(half, 0f, 0f), Vec3(half, length - FLAP_CHAMFER, 0f),
            Vec3(half - FLAP_CHAMFER, length, 0f), Vec3(-half + FLAP_CHAMFER, length, 0f),
            Vec3(-half, length - FLAP_CHAMFER, 0f),
        )
    }

    /** The name printed on the front wall. */
    fun frontPrint(): FloatArray {
        val dy = 0.2f * cos(WALL_ANGLE_Z)
        val dz = 0.2f * sin(WALL_ANGLE_Z)
        val y = HEIGHT / 2
        val z = BASE_Z + TAPER_Z / 2 + 0.008f
        return MeshBuilder().apply {
            picture(quad(-0.56f, y - dy, z - dz, 0.56f, y - dy, z - dz, 0.56f, y + dy, z + dz, -0.56f, y + dy, z + dz))
        }.build()
    }

    /** The sticker on the outside of the back flap, on top when the carton is closed. */
    fun sticker(): FloatArray {
        val y = BACK_FLAP_LENGTH - 0.24f
        val z = -THICKNESS / 2 - 0.003f
        return MeshBuilder().apply {
            picture(quad(-0.34f, y + 0.13f, z, 0.34f, y + 0.13f, z, 0.34f, y - 0.13f, z, -0.34f, y - 0.13f, z))
        }.build()
    }

    /** A shallow dome, raised where the picture shows food. [mound] holds one value for each grid point. */
    fun food(mound: FloatArray): FloatArray {
        val stride = FOOD_COLUMNS + 1
        val points = Array(stride * (FOOD_ROWS + 1)) { index ->
            val x = (index % stride) * 2f / FOOD_COLUMNS - 1
            val back = 1 - (index / stride) * 2f / FOOD_ROWS
            val height = 0.055f * (1 - x * x) * (1 - back * back) + FOOD_RELIEF * mound[index]
            Vec3(x * FOOD_WIDTH / 2, height, -back * FOOD_DEPTH / 2)
        }
        fun normal(column: Int, row: Int): Vec3 {
            fun at(c: Int, r: Int) = points[r.coerceIn(0, FOOD_ROWS) * stride + c.coerceIn(0, FOOD_COLUMNS)]
            return (at(column, row + 1) - at(column, row - 1)).cross(at(column + 1, row) - at(column - 1, row)).unit()
        }
        return MeshBuilder().apply {
            fun corner(column: Int, row: Int) {
                val (u, v) = foodUv(column, row)
                val x = abs(column * 2f / FOOD_COLUMNS - 1)
                val y = abs(row * 2f / FOOD_ROWS - 1)
                val shade = 1 - 0.42f * smoothstep(maxOf(x, y), 0.68f, 1f)
                vertex(points[row * stride + column], normal(column, row), u, v, floatArrayOf(shade, shade, shade), 0.3f)
            }
            for (row in 0 until FOOD_ROWS) for (column in 0 until FOOD_COLUMNS) {
                corner(column, row); corner(column, row + 1); corner(column + 1, row + 1)
                corner(column, row); corner(column + 1, row + 1); corner(column + 1, row)
            }
        }.build()
    }

    /** Maps the rectangular carton to the middle of the round plate in the picture. */
    fun foodUv(column: Int, row: Int): Pair<Float, Float> {
        val x = column * 2f / FOOD_COLUMNS - 1
        val y = row * 2f / FOOD_ROWS - 1
        return (0.5f + 0.5f * x * sqrt(1 - y * y / 2) / FOOD_CROP) to (0.5f + 0.5f * y * sqrt(1 - x * x / 2) / FOOD_CROP)
    }

    private fun MeshBuilder.panel(points: List<Vec3>, isFlap: Boolean = false) {
        val axis = (points[1] - points[0]).unit()
        val normal = axis.cross(points[2] - points[0]).unit()
        val across = normal.cross(axis)
        val outside = points.map { it + normal * (THICKNESS / 2) }
        val inside = points.map { it - normal * (THICKNESS / 2) }
        fun put(point: Vec3, facing: Vec3, colour: FloatArray, gloss: Float, light: Float) = vertex(
            point, facing, point.dot(axis) * 0.84f, point.dot(across) * 0.84f,
            FloatArray(3) { colour[it] * light }, gloss,
        )
        // Little light reaches the bottom of the carton.
        fun depth(point: Vec3) = if (isFlap) 1f else 0.45f + 0.55f * (point.y / HEIGHT).coerceIn(0f, 1f)
        for (i in 1 until points.size - 1) {
            listOf(outside[0], outside[i], outside[i + 1]).forEach { put(it, normal, PAPER, OUTSIDE_GLOSS, 1f) }
            listOf(inside[0], inside[i + 1], inside[i]).forEach { put(it, normal * -1f, PAPER, INSIDE_GLOSS, depth(it)) }
        }
        for (i in points.indices) {
            val next = (i + 1) % points.size
            val edge = (inside[i] - outside[i]).cross(inside[next] - outside[i]).unit()
            listOf(outside[i], inside[i], inside[next], outside[i], inside[next], outside[next])
                .forEach { put(it, edge, CREASE, 0f, 1f) }
        }
    }

    private fun MeshBuilder.flat(points: List<Vec3>, colour: FloatArray) = square(points, colour)

    private fun MeshBuilder.picture(points: List<Vec3>) = square(points, floatArrayOf(1f, 1f, 1f))

    /** Corners run anticlockwise from the bottom left of the picture. */
    private fun MeshBuilder.square(points: List<Vec3>, colour: FloatArray) {
        val normal = (points[1] - points[0]).cross(points[2] - points[0]).unit()
        for (i in listOf(0, 1, 2, 0, 2, 3)) {
            vertex(points[i], normal, if (i == 1 || i == 2) 1f else 0f, if (i < 2) 1f else 0f, colour, 0f)
        }
    }

    private fun quad(vararg v: Float) = List(4) { Vec3(v[it * 3], v[it * 3 + 1], v[it * 3 + 2]) }

    private fun linear(rgb: Int) = floatArrayOf(
        ((rgb shr 16 and 255) / 255f).pow(2.2f), ((rgb shr 8 and 255) / 255f).pow(2.2f), ((rgb and 255) / 255f).pow(2.2f),
    )
}

/** Turns of the flaps in radians for one moment of closing: 0 is open, 1 is closed. */
internal class FoldPose(progress: Float) {
    // Carton order: the sides, the front, then the back flap with its tab.
    val sides = mix(-0.85f, HALF_TURN, ease(progress, 0f, 0.38f))
    val front = mix(1.4f, -(HALF_TURN - 0.012f), ease(progress, 0.26f, 0.62f))
    val back = mix(-0.5f, HALF_TURN - 0.012f, ease(progress, 0.5f, 0.9f))
    val tab = 1.25f * ease(progress, 0.84f, 1f)

    private companion object {
        const val HALF_TURN = (PI / 2).toFloat()
        fun mix(from: Float, to: Float, amount: Float) = from + (to - from) * amount
        fun ease(value: Float, start: Float, end: Float): Float {
            val t = ((value - start) / (end - start)).coerceIn(0f, 1f)
            return t * t * t * (t * (t * 6 - 15) + 10)
        }
    }
}

internal fun smoothstep(value: Float, start: Float, end: Float): Float {
    val t = min(1f, maxOf(0f, (value - start) / (end - start)))
    return t * t * (3 - 2 * t)
}

internal data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun unit() = this * (1 / sqrt(dot(this)))
}

/** Collects triangles as position, normal, texture place, colour and gloss: [STRIDE] numbers a corner. */
internal class MeshBuilder {
    private var data = FloatArray(1024)
    private var size = 0

    fun vertex(p: Vec3, n: Vec3, u: Float, v: Float, colour: FloatArray, gloss: Float) {
        if (size + STRIDE > data.size) data = data.copyOf(data.size * 2)
        for (value in floatArrayOf(p.x, p.y, p.z, n.x, n.y, n.z, u, v, colour[0], colour[1], colour[2], gloss)) {
            data[size++] = value
        }
    }

    fun build(): FloatArray = data.copyOf(size)

    companion object {
        const val STRIDE = 12
    }
}
