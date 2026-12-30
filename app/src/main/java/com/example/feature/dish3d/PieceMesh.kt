package com.example.feature.dish3d

import com.example.core.scene3d.MeshBuilder
import com.example.core.scene3d.Vec3
import com.example.feature.dish3d.DishPieces.Cut
import com.example.feature.dish3d.DishPieces.Kind
import com.example.feature.dish3d.DishPieces.Piece
import com.example.feature.dish3d.DishPieces.Vessel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A solid as the graphics chip takes it: corners in the order of [MeshBuilder], and which three make a triangle. */
internal class Solid(val corners: FloatArray, val order: ShortArray)

/** All parts of one dish on one picture. Colours are already multiplied by their opacity, as Android keeps them. */
internal class Sheet(val pixels: IntArray, val width: Int, val height: Int)

/**
 * Turns flat cut-outs into solids: thickness grows from the outline inwards, and the light and dark of the
 * picture gives fine relief. A corner whose gloss is 1 shows its own colour, 0 shows the picture.
 */
internal object PieceMesh {
    /** One square of the net for this many dots of the picture. */
    private const val CELL = 2.4f
    private const val FINEST = 88
    private const val COARSEST = 14
    private const val ROUND = 72

    private val WHITE = floatArrayOf(1f, 1f, 1f)
    private val CREAM = floatArrayOf(0.90f, 0.85f, 0.78f)
    private val CLAY = floatArrayOf(0.74f, 0.44f, 0.31f)

    fun of(piece: Piece, sheet: Sheet, seenFrom: Float): Solid = when (piece.kind) {
        Kind.DOME -> dome(piece.width / 2)
        Kind.BOX -> box(piece.box, piece.cut!!, sheet)
        Kind.LEAF, Kind.POOL -> cutOut(piece, piece.cut!!, sheet, lying = seenFrom)
        else -> cutOut(piece, piece.cut!!, sheet, lying = null)
    }

    /** [lying]: seen from this angle in the picture, but flat on the plate in fact. */
    private fun cutOut(piece: Piece, cut: Cut, sheet: Sheet, lying: Float?): Solid {
        val columns = (piece.width / CELL).roundToInt().coerceIn(COARSEST, FINEST)
        val rows = (columns * piece.height / piece.width).roundToInt().coerceIn(COARSEST, FINEST)
        val line = columns + 1
        val opacity = FloatArray(line * (rows + 1))
        val bright = FloatArray(line * (rows + 1))
        for (j in 0..rows) for (i in 0..columns) sheet.look(cut, i / columns.toFloat(), j / rows.toFloat()) { a, light ->
            // The outline never runs along the edge of the net, so every solid is closed.
            val isEdge = i == 0 || j == 0 || i == columns || j == rows
            opacity[j * line + i] = if (isEdge) 0f else a
            bright[j * line + i] = light
        }
        fun at(i: Int, j: Int) = if (i < 0 || j < 0 || i > columns || j > rows) 0f else opacity[j * line + i]
        val inwards = inwards(columns, rows, ::at)
        val build = CornerBuilder(2 * line * (rows + 1))
        val order = ShortList()
        for (side in intArrayOf(1, -1)) {
            val base = build.count
            for (j in 0..rows) for (i in 0..columns) {
                val index = j * line + i
                var x = i.toFloat()
                var y = j.toFloat()
                var z = 0f
                if (opacity[index] >= HALF) {
                    val v = inwards[index]
                    z = when (piece.kind) {
                        Kind.DISC, Kind.LEAF, Kind.POOL -> min(1f, v / 0.12f) * piece.thickness / 2
                        Kind.HALF -> if (side > 0) min(1f, v / 0.1f) * piece.thickness * 0.12f else round(v) * piece.thickness
                        else -> round(v) * piece.thickness / 2
                    }
                    if (side > 0) z = max(0f, z + (bright[index] - 0.4f) * piece.relief * min(1f, v * 5))
                } else {
                    outline(i, j, ::at)?.let { (outX, outY) -> x += outX; y += outY }
                }
                val across = x / columns - 0.5f
                val down = y / rows - 0.5f
                build.corner(
                    across * piece.width, -down * piece.height, z * side,
                    // A little towards the middle, where the picture is certainly the piece itself.
                    (cut.x + (0.5f + across * INNER) * cut.width) / sheet.width,
                    (cut.y + (0.5f + down * INNER) * cut.height) / sheet.height,
                )
            }
            for (j in 0 until rows) for (i in 0 until columns) {
                val a = base + j * line + i
                val isIn = booleanArrayOf(at(i, j) >= HALF, at(i + 1, j) >= HALF, at(i, j + 1) >= HALF, at(i + 1, j + 1) >= HALF)
                if (isIn[0] || isIn[2] || isIn[1]) order.triangle(a, a + line, a + 1, side > 0)
                if (isIn[1] || isIn[2] || isIn[3]) order.triangle(a + 1, a + line, a + line + 1, side > 0)
            }
        }
        val half = build.count / 2
        val turned = build.build(order) { index, normal ->
            when {
                piece.back != null && index >= half -> piece.back to 1f
                piece.side != null -> piece.side to 1f - smooth((abs(normal.z) - 0.35f) / 0.37f)
                else -> WHITE to 0f
            }
        }
        return if (lying == null) turned else layDown(turned, lying)
    }

    private const val HALF = 0.5f
    private const val INNER = 0.975f

    private fun round(v: Float) = sqrt(1 - (1 - v) * (1 - v))

    /** Where the outline runs beside a corner that is just outside it. */
    private inline fun outline(i: Int, j: Int, at: (Int, Int) -> Float): Pair<Float, Float>? {
        val here = at(i, j)
        for (ring in RINGS) {
            var x = 0f
            var y = 0f
            var count = 0
            for ((right, down) in ring) {
                val there = at(i + right, j + down)
                if (there < HALF) continue
                val share = (HALF - here) / max(0.01f, there - here)
                x += right * share
                y += down * share
                count++
            }
            if (count > 0) return x / count to y / count
        }
        return null
    }

    private val RINGS = listOf(
        listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1),
        listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1),
    )

    /** For every corner how far it is from the outline: 0 on it, 1 in the deepest place. */
    private fun inwards(columns: Int, rows: Int, at: (Int, Int) -> Float): FloatArray {
        val line = columns + 1
        val edge = ArrayList<Float>()
        for (j in 0..rows) for (i in 0..columns) if (at(i, j) < HALF) for ((right, down) in RINGS[0]) {
            val there = at(i + right, j + down)
            if (there < HALF) continue
            val share = (HALF - at(i, j)) / max(0.01f, there - at(i, j))
            edge += i + right * share
            edge += j + down * share
        }
        val points = edge.toFloatArray()
        var far = FloatArray(line * (rows + 1))
        var deepest = 0.02f
        for (j in 0..rows) for (i in 0..columns) {
            if (at(i, j) < HALF) continue
            var nearest = Float.MAX_VALUE
            for (k in points.indices step 2) {
                val x = points[k] - i
                val y = points[k + 1] - j
                nearest = min(nearest, x * x + y * y)
            }
            far[j * line + i] = max(0.02f, sqrt(nearest))
            deepest = max(deepest, far[j * line + i])
        }
        // Ridges down the middle of a long piece become a soft back.
        repeat(4) {
            val old = far
            far = old.copyOf()
            for (j in 1 until rows) for (i in 1 until columns) {
                val k = j * line + i
                if (old[k] <= 1.2f) continue
                far[k] = (old[k] * 4 + (old[k - 1] + old[k + 1] + old[k - line] + old[k + line]) * 2 +
                    old[k - line - 1] + old[k - line + 1] + old[k + line - 1] + old[k + line + 1]) / 16
            }
        }
        return FloatArray(far.size) { min(1f, far[it] / deepest) }
    }

    /** From standing up as in the picture to lying on the plate, with the length the camera took away. */
    private fun layDown(solid: Solid, seenFrom: Float): Solid {
        val data = solid.corners
        for (k in data.indices step MeshBuilder.STRIDE) {
            val y = data[k + 1]
            data[k + 1] = data[k + 2]
            data[k + 2] = -y / seenFrom
            val normalY = data[k + 4]
            data[k + 4] = data[k + 5]
            data[k + 5] = -normalY
        }
        return solid
    }

    /** A mound of rice. The shader lays the grains on it. */
    private fun dome(radius: Float): Solid {
        val build = CornerBuilder((ROUND + 1) * (DOME_ROWS + 1))
        val order = ShortList()
        for (row in 0..DOME_ROWS) for (side in 0..ROUND) {
            val down = PI.toFloat() * row / DOME_ROWS
            val about = 2 * PI.toFloat() * side / ROUND
            val x = radius * sin(down) * sin(about)
            val z = radius * sin(down) * cos(about)
            val y = radius * cos(down)
            val uneven = 1 + (sin(x * 0.31f + 1) * cos(z * 0.27f) * 1.1f + sin(y * 0.5f + z * 0.4f) * 0.7f) / radius
            build.corner(x * uneven, if (y < 0) y * 0.2f else y * uneven, z * uneven, 0f, 0f)
        }
        order.net(ROUND, DOME_ROWS)
        return build.build(order) { _, _ -> WHITE to 0f }
    }

    private const val DOME_ROWS = 40

    /** A cake with soft edges. The strip on the sheet holds its top, its front and its side. */
    private fun box(size: FloatArray, cut: Cut, sheet: Sheet): Solid {
        val half = FloatArray(3) { size[it] / 2 }
        val soft = half.min() * 0.14f
        val build = CornerBuilder(6 * BOX_LINES.size * BOX_LINES.size)
        val order = ShortList()
        val line = BOX_LINES.size
        for (face in 0 until 6) {
            val axis = face / 2
            val sign = if (face % 2 == 0) 1f else -1f
            // Across and down the face as someone in front of it sees them.
            val right = FloatArray(3).also { if (axis == 0) it[2] = -sign else it[0] = if (axis == 2) sign else 1f }
            val up = FloatArray(3).also { if (axis == 1) it[2] = -sign else it[1] = 1f }
            val tile = when (axis) { 1 -> 0; 2 -> 1; else -> 2 }
            val base = build.count
            for (row in 0 until line) for (column in 0 until line) {
                val point = FloatArray(3) { k ->
                    val along = right[k] * edge(column, half[k], soft) + up[k] * -edge(row, half[k], soft)
                    if (k == axis) sign * half[k] else along
                }
                val core = FloatArray(3) { point[it].coerceIn(soft - half[it], half[it] - soft) }
                val out = Vec3(point[0] - core[0], point[1] - core[1], point[2] - core[2]).unit()
                val u = 0.03f + 0.94f * (edge(column, 1f, 0.1f) + 1) / 2
                val v = 0.03f + 0.94f * (edge(row, 1f, 0.1f) + 1) / 2
                build.corner(
                    core[0] + out.x * soft, core[1] + out.y * soft, core[2] + out.z * soft,
                    (cut.x + (tile + u) * cut.width / 3) / sheet.width, (cut.y + v * cut.height) / sheet.height, out,
                )
            }
            for (row in 0 until line - 1) for (column in 0 until line - 1) {
                val a = base + row * line + column
                order.triangle(a, a + line, a + 1, true)
                order.triangle(a + 1, a + line, a + line + 1, true)
            }
        }
        return build.build(order) { _, _ -> WHITE to 0f }
    }

    /** Lines of the net across a face: close together at the edges, where it bends. */
    private val BOX_LINES = floatArrayOf(-1f, -0.6f, -0.25f, 0f, 0f, 0.25f, 0.6f, 1f)

    private fun edge(line: Int, half: Float, soft: Float): Float {
        val at = BOX_LINES[line]
        return if (line < BOX_LINES.size / 2) -half + soft * (at + 1) else half - soft * (1 - at)
    }

    /** A flat picture that faces the eye, from [bottom] to [top]; its places run from the top left corner. */
    fun card(width: Float, bottom: Float, top: Float): Solid {
        val build = CornerBuilder((CARD_LINES + 1) * (CARD_LINES + 1))
        val order = ShortList()
        for (row in 0..CARD_LINES) for (column in 0..CARD_LINES) {
            val across = column / CARD_LINES.toFloat()
            val down = row / CARD_LINES.toFloat()
            build.corner((across - 0.5f) * width, top + (bottom - top) * down, 0f, across, down)
        }
        order.net(CARD_LINES, CARD_LINES)
        return build.build(order) { _, _ -> WHITE to 0f }
    }

    private const val CARD_LINES = 12

    /** The plate or the bowl, turned on a wheel around the middle of its rim. A cup is its own picture. */
    fun vessel(vessel: Vessel): Solid {
        if (vessel.isCup) return card(DishPieces.PICTURE, -DishPieces.PICTURE / 2, DishPieces.PICTURE / 2)
        val outline = if (vessel.isBowl) rounded(BOWL) else PLATE
        val build = CornerBuilder(outline.size * (ROUND + 1))
        val order = ShortList()
        for ((x, y, _) in outline) for (side in 0..ROUND) {
            val about = 2 * PI.toFloat() * side / ROUND
            build.corner(x * vessel.radius * sin(about), y * vessel.radius, x * vessel.radius * cos(about), 0f, 0f)
        }
        order.net(ROUND, outline.size - 1)
        return build.build(order) { index, _ -> outline[index / (ROUND + 1)].third to 1f }
    }

    /** A small empty ceramic side bowl left seated on the plate when a side bowl lifts off. */
    fun ramekin(radius: Float): Solid {
        val outline = rounded(RAMEKIN)
        val build = CornerBuilder(outline.size * (ROUND + 1))
        val order = ShortList()
        for ((x, y, _) in outline) for (side in 0..ROUND) {
            val about = 2 * PI.toFloat() * side / ROUND
            build.corner(x * radius * sin(about), y * radius, x * radius * cos(about), 0f, 0f)
        }
        order.net(ROUND, outline.size - 1)
        return build.build(order) { index, _ -> outline[index / (ROUND + 1)].third to 1f }
    }

    private val RAMEKIN = listOf(
        Triple(0f, -0.58f, CREAM), Triple(0.42f, -0.55f, CREAM), Triple(0.68f, -0.4f, CREAM), Triple(0.84f, -0.18f, CREAM),
        Triple(0.91f, -0.02f, CREAM), Triple(0.935f, 0f, CLAY), Triple(0.985f, 0.004f, CLAY),
        Triple(1f, -0.02f, CLAY), Triple(0.98f, -0.06f, CREAM), Triple(0.91f, -0.3f, CREAM),
        Triple(0.75f, -0.56f, CREAM), Triple(0.55f, -0.68f, CREAM), Triple(0f, -0.68f, CREAM),
    )

    /** Is this HALF piece a ceramic side bowl/ramekin rather than a boiled egg half? */
    fun isSideBowl(piece: Piece): Boolean {
        val back = piece.back ?: return false
        return piece.kind == Kind.HALF && back.size == 3 && back[0] < 0.90f && back[2] < 0.78f
    }

    /** Cuts every corner of an outline twice, which leaves a curve. */
    private fun rounded(outline: List<Triple<Float, Float, FloatArray>>): List<Triple<Float, Float, FloatArray>> {
        var line = outline
        repeat(2) {
            line = buildList {
                add(line.first())
                for ((a, b) in line.zipWithNext()) for (share in floatArrayOf(0.25f, 0.75f)) {
                    add(Triple(a.first + (b.first - a.first) * share, a.second + (b.second - a.second) * share, if (share < 0.5f) a.third else b.third))
                }
                add(line.last())
            }
        }
        return line
    }

    /** What stays in the bowl: soup is not a solid and does not float. */
    fun gravy(vessel: Vessel, cut: Cut, sheet: Sheet): Solid {
        val (width, depth) = vessel.surface
        val radius = width * vessel.radius
        val build = CornerBuilder((GRAVY_ROWS + 1) * (ROUND + 1))
        val order = ShortList()
        for (row in 0..GRAVY_ROWS) for (side in 0..ROUND) {
            val about = 2 * PI.toFloat() * side / ROUND
            val away = row / GRAVY_ROWS.toFloat()
            val x = sin(about) * away
            val z = cos(about) * away
            // It climbs a little where it touches the wall.
            val wave = 0.006f * sin(x * 9 + z * 5) + 0.006f * cos(z * 11 - x * 4) + 0.012f * away.pow(14)
            build.corner(
                x * radius, (wave * (if (row == 0) 0f else 1f) - depth) * vessel.radius, z * radius,
                (cut.x + (0.5f + x * 0.48f) * cut.width) / sheet.width, (cut.y + (0.5f + z * 0.48f) * cut.height) / sheet.height,
            )
        }
        order.net(ROUND, GRAVY_ROWS)
        return build.build(order) { _, _ -> WHITE to 0f }
    }

    private const val GRAVY_ROWS = 12

    /** Distance from the middle, height and colour; from the middle of the inside, over the rim, to the foot. */
    private val PLATE = listOf(
        Triple(0f, -0.085f, CREAM), Triple(0.35f, -0.085f, CREAM), Triple(0.6f, -0.083f, CREAM), Triple(0.68f, -0.072f, CREAM),
        Triple(0.74f, -0.05f, CREAM), Triple(0.8f, -0.036f, CREAM), Triple(0.955f, -0.004f, CREAM), Triple(0.968f, 0f, CLAY),
        Triple(0.99f, 0.002f, CLAY), Triple(1f, -0.008f, CLAY), Triple(0.992f, -0.02f, CLAY), Triple(0.975f, -0.028f, CREAM),
        Triple(0.8f, -0.075f, CREAM), Triple(0.62f, -0.115f, CREAM), Triple(0.58f, -0.13f, CREAM), Triple(0f, -0.13f, CREAM),
    )
    private val BOWL = listOf(
        Triple(0f, -0.56f, CREAM), Triple(0.4f, -0.54f, CREAM), Triple(0.66f, -0.42f, CREAM), Triple(0.82f, -0.24f, CREAM),
        Triple(0.9f, -0.09f, CREAM), Triple(0.945f, -0.01f, CREAM), Triple(0.955f, 0f, CLAY), Triple(0.985f, 0.003f, CLAY),
        Triple(1f, -0.01f, CLAY), Triple(0.995f, -0.035f, CLAY), Triple(0.985f, -0.05f, CREAM), Triple(0.93f, -0.24f, CREAM),
        Triple(0.8f, -0.44f, CREAM), Triple(0.6f, -0.58f, CREAM), Triple(0.47f, -0.63f, CREAM), Triple(0.46f, -0.7f, CREAM),
        Triple(0f, -0.7f, CREAM),
    )

    private fun smooth(v: Float) = v.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    /** How solid and how bright the picture is around one place of a piece. */
    private inline fun Sheet.look(cut: Cut, across: Float, down: Float, use: (opacity: Float, bright: Float) -> Unit) {
        val x = (cut.x + across * (cut.width - 1)).roundToInt()
        val y = (cut.y + down * (cut.height - 1)).roundToInt()
        var alpha = 0f
        var light = 0f
        for (j in -1..1) for (i in -1..1) {
            val colour = pixels[(y + j).coerceIn(0, height - 1) * width + (x + i).coerceIn(0, width - 1)]
            alpha += (colour ushr 24) / 255f
            light += (((colour shr 16) and 255) * 0.5f + ((colour shr 8) and 255) * 0.4f + (colour and 255) * 0.1f) / 255f
        }
        use(alpha / 9, if (alpha > 0.5f) light / alpha else 0.4f)
    }
}

/** Which corners make a triangle; the first is always seen anticlockwise. */
private class ShortList {
    private var data = ShortArray(1024)
    var size = 0
        private set

    fun triangle(a: Int, b: Int, c: Int, isFront: Boolean) {
        if (size + 3 > data.size) data = data.copyOf(data.size * 2)
        data[size++] = a.toShort()
        data[size++] = (if (isFront) b else c).toShort()
        data[size++] = (if (isFront) c else b).toShort()
    }

    /** Rows of corners that run around a middle, from the inside or the top outwards. */
    fun net(columns: Int, rows: Int) {
        for (row in 0 until rows) for (column in 0 until columns) {
            val a = row * (columns + 1) + column
            triangle(a, a + columns + 1, a + 1, true)
            triangle(a + 1, a + columns + 1, a + columns + 2, true)
        }
    }

    operator fun get(index: Int) = data[index].toInt() and 0xffff

    fun toArray(): ShortArray = data.copyOf(size)
}

/** Collects corners and works out how each one faces from the triangles around it. */
private class CornerBuilder(corners: Int) {
    private val data = FloatArray(corners * MeshBuilder.STRIDE)
    var count = 0
        private set
    private val isGiven = BooleanArray(corners)

    fun corner(x: Float, y: Float, z: Float, u: Float, v: Float, normal: Vec3? = null) {
        val k = count * MeshBuilder.STRIDE
        data[k] = x
        data[k + 1] = y
        data[k + 2] = z
        data[k + 6] = u
        data[k + 7] = v
        if (normal != null) {
            data[k + 3] = normal.x
            data[k + 4] = normal.y
            data[k + 5] = normal.z
            isGiven[count] = true
        }
        count++
    }

    fun build(order: ShortList, paint: (Int, Vec3) -> Pair<FloatArray, Float>): Solid {
        for (t in 0 until order.size step 3) {
            val a = order[t] * MeshBuilder.STRIDE
            val b = order[t + 1] * MeshBuilder.STRIDE
            val c = order[t + 2] * MeshBuilder.STRIDE
            val ux = data[b] - data[a]
            val uy = data[b + 1] - data[a + 1]
            val uz = data[b + 2] - data[a + 2]
            val vx = data[c] - data[a]
            val vy = data[c + 1] - data[a + 1]
            val vz = data[c + 2] - data[a + 2]
            for (k in intArrayOf(a, b, c)) {
                if (isGiven[k / MeshBuilder.STRIDE]) continue
                data[k + 3] += uy * vz - uz * vy
                data[k + 4] += uz * vx - ux * vz
                data[k + 5] += ux * vy - uy * vx
            }
        }
        for (index in 0 until count) {
            val k = index * MeshBuilder.STRIDE
            val x = data[k + 3]
            val y = data[k + 4]
            val z = data[k + 5]
            val length = hypot(hypot(x, y), z)
            val normal = if (length > 0) Vec3(x / length, y / length, z / length) else Vec3(0f, 0f, 1f)
            data[k + 3] = normal.x
            data[k + 4] = normal.y
            data[k + 5] = normal.z
            val (colour, share) = paint(index, normal)
            colour.copyInto(data, k + 8)
            data[k + 11] = share
        }
        return Solid(data, order.toArray())
    }
}
