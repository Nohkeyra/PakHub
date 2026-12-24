package com.example.feature.boxpreview

import com.example.core.scene3d.MeshBuilder
import com.example.core.scene3d.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The paper bowl with its lid, for dishes with gravy or soup. The shape is copied from `KraftLunchBox3D.tsx` in Pu. */
internal object PaperBowl {
    const val HEIGHT = 0.76f
    const val FOOD_HEIGHT = 0.61f
    private const val FOOD_RADIUS = 0.966f
    private const val SIDES = 64
    private const val SOUP_GLOSS = 0.8f
    private val LID_PAPER = linear(0xDFCDAE)

    /** Radius and height, from the middle of the base over the rolled rim and back down the inside. */
    private val BOWL = listOf(
        0f to 0.02f, 0.71f to 0.02f, 0.74f to 0.046f, 1.02f to 0.727f, 1.052f to 0.737f,
        1.055f to 0.758f, 1.035f to HEIGHT, 1.013f to 0.742f, 0.726f to 0.063f, 0f to 0.063f,
    )

    /** From the middle of the underside, around the skirt, to the middle of the top. */
    private val LID = listOf(
        0f to 0.041f, 1.046f to 0.039f, 1.059f to -0.032f, 1.075f to -0.025f, 1.075f to 0.047f,
        1.04f to 0.078f, 0.88f to 0.078f, 0.84f to 0.092f, 0f to 0.092f,
    )

    // Little light reaches the bottom of the bowl.
    fun body() = turned(BOWL, KraftBox.PAPER) { inside, height -> if (inside) 0.45f + 0.55f * height / HEIGHT else 1f }

    fun lid() = turned(LID, LID_PAPER) { _, _ -> 1f }

    /** The sticker lies on the lid. */
    fun sticker() = MeshBuilder().apply {
        picture(listOf(Vec3(-0.34f, 0.096f, 0.13f), Vec3(0.34f, 0.096f, 0.13f), Vec3(0.34f, 0.096f, -0.13f), Vec3(-0.34f, 0.096f, -0.13f)))
    }.build()

    /** Level like any soup, and darker where it meets the paper. */
    fun food() = MeshBuilder().apply {
        val up = Vec3(0f, 1f, 0f)
        fun corner(radius: Float, side: Int) {
            val x = radius * sin(angle(side))
            val z = radius * cos(angle(side))
            val shade = 1 - 0.4f * smoothstep(radius, 0.8f, 1f)
            vertex(Vec3(x * FOOD_RADIUS, 0f, z * FOOD_RADIUS), up, 0.5f + x / 2, 0.5f + z / 2, floatArrayOf(shade, shade, shade), SOUP_GLOSS)
        }
        val rings = listOf(0f, 0.8f, 0.9f, 1f)
        for ((inner, outer) in rings.zipWithNext()) for (side in 0 until SIDES) {
            corner(inner, side); corner(outer, side); corner(outer, side + 1)
            if (inner > 0f) { corner(inner, side); corner(outer, side + 1); corner(inner, side + 1) }
        }
    }.build()

    private fun angle(side: Int) = 2 * PI.toFloat() * side / SIDES

    /** Turns an outline about the upright axis, as on a potter's wheel. */
    private fun turned(outline: List<Pair<Float, Float>>, colour: FloatArray, light: (inside: Boolean, height: Float) -> Float) =
        MeshBuilder().apply {
            var along = 0f
            for ((from, to) in outline.zipWithNext()) {
                val across = to.first - from.first
                val rise = to.second - from.second
                val length = hypot(across, rise)
                val start = along
                along += length
                val isLevel = abs(rise) < abs(across) / 2
                fun corner(point: Pair<Float, Float>, side: Int) {
                    val (radius, height) = point
                    val x = sin(angle(side))
                    val z = cos(angle(side))
                    // Whole repeats around the wall, so the grain shows no seam.
                    val u = if (isLevel) radius * x * 0.84f else 5f * side / SIDES
                    val v = if (isLevel) radius * z * 0.84f else (if (point == from) start else start + length) * 0.84f
                    val shade = light(rise < 0 || (isLevel && across < 0), height)
                    vertex(
                        Vec3(radius * x, height, radius * z), Vec3(rise / length * x, -across / length, rise / length * z),
                        u, v, FloatArray(3) { colour[it] * shade }, 0.1f,
                    )
                }
                for (side in 0 until SIDES) {
                    if (from.first > 0f) { corner(from, side); corner(from, side + 1); corner(to, side + 1) }
                    if (to.first > 0f) { corner(from, side); corner(to, side + 1); corner(to, side) }
                }
            }
        }.build()
}

/** Where the lid is for one moment of closing: 0 is open behind the bowl, 1 is closed. */
internal class LidPose(progress: Float) {
    private val lift = ease(progress, 0f, 0.22f)
    private val align = ease(progress, 0.22f, 0.82f)
    private val seated = ease(progress, 0.82f, 1f)
    private val travel = 1 - align

    // Up clear of the bowl, over the rim, then down.
    val x = 0.1f * travel
    val y = mix(0.99f + 0.74f * lift, PaperBowl.HEIGHT + 0.31f * (1 - seated), align)
    val z = -1.6f * travel
    val turn = 1.1f * travel
}
