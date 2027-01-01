package com.example.feature.dish3d

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Finds the ingredients in an upright see-through picture: every island of colour is one. The same rules as
 * Wawasan Hub (verticalExplodedLayers.ts), on a coarse map of the picture [width] by [height].
 */
internal class ExplodedLayers(
    val width: Int,
    val height: Int,
    /** A stream from the top into the glass, rather than food in layers. */
    val isPour: Boolean,
    /** For every dot the layer it belongs to, or -1 where the picture is see-through. */
    val labels: IntArray,
    val layers: List<Layer>,
) {
    enum class Weight { BASE, HEAVY, LIGHT }

    class Spring(val stiffness: Float, val damping: Float, val delay: Float)

    class Layer(
        val left: Int, val top: Int, val right: Int, val bottom: Int,
        /** Its middle down the picture, from 0 to 1. */
        val middleY: Float,
        val weight: Weight,
        /** Cut loose from the dish it touches, so its lower edge must fade into it. */
        val isRooted: Boolean,
        /** From 0, the lowest thing in the air, to 1, the highest. */
        val order: Float,
        val depth: Float,
        /** So that no two hover in step. */
        val phase: Float,
        val open: Spring,
        val close: Spring,
        /** Light food goes a little higher than its place. */
        val lift: Float,
    ) {
        val isBase get() = weight == Weight.BASE
    }

    private class Island(val id: Int, val width: Int, val height: Int) {
        var left = width
        var right = 0
        var top = height
        var bottom = 0
        var sumX = 0L
        var sumY = 0L
        var area = 0

        fun add(x: Int, y: Int) {
            left = min(left, x); right = max(right, x); top = min(top, y); bottom = max(bottom, y)
            sumX += x; sumY += y; area++
        }

        val x get() = sumX.toFloat() / area
        val y get() = sumY.toFloat() / area
    }

    companion object {
        private const val SEEN = 20
        private const val SMALLEST = 10

        /**
         * [alpha] from 0 to 255 for every dot; [rim] is how far down the picture the plate, bowl or glass begins.
         * [parts] tells apart, dot by dot, ingredients that touch in the air.
         */
        fun find(alpha: IntArray, width: Int, height: Int, rim: Float, pours: Boolean, parts: IntArray? = null): ExplodedLayers {
            val total = width * height
            val raw = IntArray(total) { -1 }
            val queue = IntArray(total)
            val islands = mutableListOf<Island>()

            /** Everything joined to [start] for which [isPart] holds becomes one island. */
            fun flood(start: Int, isPart: (Int) -> Boolean) {
                val island = Island(islands.size, width, height).also { islands += it }
                var head = 0
                var tail = 0
                raw[start] = island.id
                queue[tail++] = start
                while (head < tail) {
                    val at = queue[head++]
                    val x = at % width
                    val y = at / width
                    island.add(x, y)
                    for (nextY in max(0, y - 1)..min(height - 1, y + 1)) for (nextX in max(0, x - 1)..min(width - 1, x + 1)) {
                        val next = nextY * width + nextX
                        if (raw[next] == island.id || !isPart(next)) continue
                        raw[next] = island.id
                        queue[tail++] = next
                    }
                }
            }
            for (at in 0 until total) if (raw[at] == -1 && alpha[at] > SEEN) flood(at) { raw[it] == -1 && alpha[it] > SEEN && (parts == null || parts[it] == parts[at]) }
            if (islands.isEmpty()) return ExplodedLayers(width, height, false, raw, emptyList())

            // The dish is what fills the picture below the rim, however large a cluster hangs above.
            val rimRow = floor(rim * height).toInt()
            val below = IntArray(islands.size)
            for (at in rimRow * width until total) if (raw[at] != -1) below[raw[at]]++
            var base = islands[below.indices.maxBy { below[it] }]
            val isPour = pours && base.top < height * 0.36f && base.bottom > height * 0.78f

            val rooted = mutableSetOf<Int>()
            if (!isPour) {
                // Noodles, gravy or rice that touch the dish are let go of it at the rim, or they would stay behind as a stub.
                if (base.top < rimRow - 2) {
                    val id = base.id
                    for (at in 0 until rimRow * width) if (raw[at] == id) {
                        rooted += islands.size
                        flood(at) { it < rimRow * width && raw[it] == id }
                    }
                    base = Island(id, width, height)
                    for (at in rimRow * width until total) if (raw[at] == id) base.add(at % width, at / width)
                    islands[id] = base
                }
                // Three packets side by side are one thing to stand on.
                for (island in islands) {
                    if (island === base || island.area == 0 || island.top < rimRow - 1 || island.bottom < height * 0.8f) continue
                    for (at in island.top * width until (island.bottom + 1) * width) if (raw[at] == island.id) raw[at] = base.id
                    island.area = 0
                }
            }

            val kept = islands.filter { it === base || it.area >= SMALLEST }
            val place = IntArray(islands.size)
            for (island in islands) {
                if (island.area == 0) continue
                val own = kept.indexOf(island)
                place[island.id] = if (own >= 0) own else kept.indices
                    // A drop in the air goes with what flies, never with the dish.
                    .filter { kept.size == 1 || kept[it] !== base || island.bottom >= rim * height }
                    .minBy { hypot(island.x - kept[it].x, island.y - kept[it].y) }
            }
            val labels = IntArray(total) { if (raw[it] == -1) -1 else place[raw[it]] }
            val whole = List(kept.size) { Island(it, width, height) }
            for (at in 0 until total) if (labels[at] != -1) whole[labels[at]].add(at % width, at / width)

            val baseAt = kept.indexOf(base)
            val flying = whole.indices.filter { it != baseAt }.sortedByDescending { whole[it].y }
            val largest = flying.maxOfOrNull { whole[it].area } ?: 1
            val layers = whole.mapIndexed { index, island ->
                val middleX = island.x / width
                val middleY = island.y / height
                val order = if (index == baseAt) 0f else if (flying.size <= 1) 0.6f else flying.indexOf(index) / (flying.size - 1f)
                val weight = when {
                    index == baseAt -> Weight.BASE
                    isPour || min(1f, island.area.toFloat() / largest * 0.72f + middleY * 0.28f) < 0.42f -> Weight.LIGHT
                    else -> Weight.HEAVY
                }
                val noise = sin((index + 1) * 12.9898f + middleX * 78.233f + middleY * 37.719f) * 43758.547f
                Layer(
                    island.left, island.top, island.right, island.bottom, middleY, weight, kept[index].id in rooted, order,
                    depth = if (weight == Weight.BASE) 0.14f else (0.34f + (1 - middleY) * 0.66f).coerceAtMost(1f),
                    phase = (noise - floor(noise)) * 2 * PI.toFloat(),
                    open = open(weight, order), close = close(isPour, weight, order),
                    lift = if (isPour || weight != Weight.LIGHT) 1f else 1.08f + order * 0.06f,
                )
            }
            return ExplodedLayers(width, height, isPour, labels, layers)
        }

        // What is highest leaves first and comes home last, so nothing overtakes on the way. Of a drink the stream goes
        // home last, when every drop is back in it. Each slows into its place and never passes it.
        private fun open(weight: Weight, order: Float) = Spring(20.25f, 9f, if (weight == Weight.BASE) 0f else (1 - order) * 0.3f)

        private fun close(isPour: Boolean, weight: Weight, order: Float) =
            Spring(25f, 10f, if (weight != Weight.BASE) order * 0.24f else if (isPour) 0.2f else 0f)
    }
}

/** Moves every layer on its own spring. [at] is 0 while the dish is whole and 1 once it is open. */
internal class ExplodedMotion(private val layers: ExplodedLayers) {
    private class Moving(var at: Float = 0f, var speed: Float = 0f) {
        /** Where it was when it was last sent somewhere. */
        var from = at

        /** True while it still moves. [asked] is how much of the move has been asked for. */
        fun step(goal: Float, asked: Float, spring: ExplodedLayers.Spring, seconds: Float): Boolean {
            if (from == goal && at == goal) return false
            val aim = from + (goal - from) * soft(asked)
            val part = seconds / STEPS
            repeat(STEPS) {
                speed += ((aim - at) * spring.stiffness - speed * spring.damping) * part
                at += speed * part
            }
            if (asked < 1f || kotlin.math.abs(goal - at) >= 0.003f || kotlin.math.abs(speed) >= 0.015f) return true
            rest(goal)
            return false
        }

        fun rest(goal: Float) {
            at = goal
            from = goal
            speed = 0f
        }
    }

    private val parts = layers.layers.map { Moving() }
    private val view = Moving()
    private var heading = false
    private var since = 0f

    /** Runs on while the dish is open, for what hovers. */
    var seconds = 0f
        private set

    /** How far the eye has drawn back from the whole dish. */
    val back get() = view.at

    fun at(layer: Int) = parts[layer].at

    /** Moves time on towards open or whole; true while something is still on its way. */
    fun advance(passed: Float, isOpen: Boolean, instant: Boolean): Boolean {
        val goal = if (isOpen) 1f else 0f
        if (heading != isOpen) {
            heading = isOpen
            since = 0f
            (parts + view).forEach { it.from = it.at }
        }
        if (instant) {
            (parts + view).forEach { it.rest(goal) }
            return false
        }
        // The card waits for the dish to be whole, so it closes brisker than it opens.
        val step = if (isOpen) passed else passed * CLOSE_PACE
        since += step
        seconds += passed
        var isMoving = false
        fun move(part: Moving, spring: ExplodedLayers.Spring) {
            if (part.step(goal, (since - spring.delay) / GLIDE, spring, step)) isMoving = true
        }
        move(view, if (isOpen) VIEW_OPEN else VIEW_CLOSE)
        layers.layers.forEachIndexed { index, layer -> move(parts[index], if (isOpen) layer.open else layer.close) }
        return isMoving
    }

    private companion object {
        const val STEPS = 4
        const val CLOSE_PACE = 1.35f

        /** Seconds over which a move is asked for, so that everything sets off as softly as it arrives. */
        const val GLIDE = 0.7f

        /** The eye draws back with what rises, and stays back until what hangs highest has left the top of the screen. */
        val VIEW_OPEN = ExplodedLayers.Spring(20.25f, 9f, 0f)
        val VIEW_CLOSE = ExplodedLayers.Spring(25f, 10f, 0.24f)
    }
}

/** From 0 to 1 with a soft start and a soft end, as in Wawasan Hub. */
internal fun soft(share: Float) = share.coerceIn(0f, 1f).let { it * it * it * (it * (it * 6 - 15) + 10) }
