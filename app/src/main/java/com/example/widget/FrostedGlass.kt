package com.example.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.example.ui.theme.WawasanDarkError
import com.example.ui.theme.WawasanDarkTextMuted
import com.example.ui.theme.WawasanLightError
import com.example.ui.theme.WawasanLightTextMuted
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Two passes of a box blur in each direction. */
internal fun blur(source: IntArray, width: Int, height: Int, radius: Int): IntArray {
    var pixels = source
    repeat(2) {
        pixels = blurLines(pixels, width, height, radius, step = 1, lineStep = width, length = width, lines = height)
        pixels = blurLines(pixels, width, height, radius, step = width, lineStep = 1, length = height, lines = width)
    }
    return pixels
}

private fun blurLines(
    source: IntArray, width: Int, height: Int, radius: Int, step: Int, lineStep: Int, length: Int, lines: Int,
): IntArray {
    val result = IntArray(width * height)
    val count = 2 * radius + 1
    for (line in 0 until lines) {
        val start = line * lineStep
        var red = 0
        var green = 0
        var blue = 0
        fun add(index: Int, sign: Int) {
            val color = source[start + index.coerceIn(0, length - 1) * step]
            red += sign * Color.red(color)
            green += sign * Color.green(color)
            blue += sign * Color.blue(color)
        }
        for (i in -radius..radius) add(i, 1)
        for (i in 0 until length) {
            result[start + i * step] = Color.rgb(red / count, green / count, blue / count)
            add(i + radius + 1, 1)
            add(i - radius, -1)
        }
    }
    return result
}

/**
 * Dimpled glass over the wallpaper: every small lens bends the blurred picture behind it. A tint of
 * the theme covers it, as strong as this wallpaper needs for the words to stay readable.
 */
internal object FrostedGlass {
    /** WCAG contrast between the glass and the grey and red words, with something to spare for the shine. */
    private const val CONTRAST = 4.6
    private const val DARK_TINT = 0xFF15100E.toInt()
    private const val LIGHT_TINT = 0xFFFFFAF2.toInt()
    private const val MIN_TINT = 0.42f
    private const val MAX_TINT = 0.94f

    /** A lens shows this many times its own size of the picture. */
    private const val BEND = 6f
    private const val SHINE = 9f

    /** Enough for clear lenses, and far below what Android accepts in one widget. */
    private const val MAX_PIXELS = 420_000f

    /** [place] is the widget on the screen, both in pixels. */
    fun paint(scene: WallpaperScene, screenWidth: Int, screenHeight: Int, place: RectF, density: Float, isDark: Boolean): Bitmap {
        val shrink = minOf(1f, sqrt(MAX_PIXELS / (place.width() * place.height())))
        val width = (place.width() * shrink).roundToInt().coerceAtLeast(1)
        val height = (place.height() * shrink).roundToInt().coerceAtLeast(1)
        val dp = density * shrink
        val toSceneX = scene.width.toFloat() / screenWidth / shrink
        val toSceneY = scene.height.toFloat() / screenHeight / shrink
        val offsetX = place.left * shrink
        val offsetY = place.top * shrink

        val tint = if (isDark) DARK_TINT else LIGHT_TINT
        val cover = cover(scene, place, screenWidth, screenHeight, isDark)
        val lens = 6f * dp
        val rowHeight = lens * 0.866f
        val half = lens / 2
        val color = FloatArray(3)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val row = floor(y / rowHeight).toInt()
            val centerY = (row + 0.5f) * rowHeight
            val shift = if (row % 2 == 0) 0f else half
            for (x in 0 until width) {
                val centerX = (floor((x - shift) / lens) + 0.5f) * lens + shift
                val u = (x - centerX) / half
                val v = (y - centerY) / half
                val round = (1 - u * u - v * v).coerceAtLeast(0f)
                // A convex lens turns the picture over.
                scene.sample(
                    (offsetX + centerX - u * half * BEND * round) * toSceneX,
                    (offsetY + centerY - v * half * BEND * round) * toSceneY,
                    color,
                )
                val shine = -(u + v) * round * SHINE
                pixels[y * width + x] = Color.rgb(
                    mix(color[0], Color.red(tint), cover, shine),
                    mix(color[1], Color.green(tint), cover, shine),
                    mix(color[2], Color.blue(tint), cover, shine),
                )
            }
        }
        return rounded(Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888), 24 * dp, 1.25f * dp, isDark)
    }

    private fun mix(color: Float, tint: Int, cover: Float, shine: Float) =
        (color * (1 - cover) + tint * cover + shine).roundToInt().coerceIn(0, 255)

    /** The weakest tint with which nearly all of the glass leaves the words readable. */
    private fun cover(scene: WallpaperScene, place: RectF, screenWidth: Int, screenHeight: Int, isDark: Boolean): Float {
        val columns = (place.left * scene.width / screenWidth).toInt()..(place.right * scene.width / screenWidth).toInt() step 3
        val rows = (place.top * scene.height / screenHeight).toInt()..(place.bottom * scene.height / screenHeight).toInt() step 3
        val colors = rows.flatMap { y -> columns.map { x -> scene.at(x, y) } }
        val words = if (isDark) listOf(WawasanDarkTextMuted, WawasanDarkError) else listOf(WawasanLightTextMuted, WawasanLightError)
        val levels = words.map { ColorUtils.calculateLuminance(it.toArgb()) }
        // The glass must stay below this luminance in the dark theme, above it in the light one.
        val limit = if (isDark) (levels.min() + 0.05) / CONTRAST - 0.05 else (levels.max() + 0.05) * CONTRAST - 0.05
        val tint = if (isDark) DARK_TINT else LIGHT_TINT
        val shine = if (isDark) SHINE / 2 else -SHINE / 2
        var cover = MIN_TINT
        while (cover < MAX_TINT) {
            val bad = colors.count { color ->
                val level = ColorUtils.calculateLuminance(
                    Color.rgb(
                        mix(Color.red(color).toFloat(), Color.red(tint), cover, shine),
                        mix(Color.green(color).toFloat(), Color.green(tint), cover, shine),
                        mix(Color.blue(color).toFloat(), Color.blue(tint), cover, shine),
                    ),
                )
                if (isDark) level > limit else level < limit
            }
            if (bad <= colors.size / 100) break
            cover += 0.04f
        }
        return cover
    }

    private fun WallpaperScene.at(x: Int, y: Int) = pixels[y.coerceIn(0, height - 1) * width + x.coerceIn(0, width - 1)]

    private fun WallpaperScene.sample(x: Float, y: Float, into: FloatArray) {
        val left = floor(x)
        val top = floor(y)
        val u = x - left
        val v = y - top
        into.fill(0f)
        fun add(color: Int, weight: Float) {
            into[0] += Color.red(color) * weight
            into[1] += Color.green(color) * weight
            into[2] += Color.blue(color) * weight
        }
        add(at(left.toInt(), top.toInt()), (1 - u) * (1 - v))
        add(at(left.toInt() + 1, top.toInt()), u * (1 - v))
        add(at(left.toInt(), top.toInt() + 1), (1 - u) * v)
        add(at(left.toInt() + 1, top.toInt() + 1), u * v)
    }

    private fun rounded(glass: Bitmap, corner: Float, rim: Float, isDark: Boolean): Bitmap {
        val result = Bitmap.createBitmap(glass.width, glass.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(glass, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        val edge = RectF(0f, 0f, glass.width.toFloat(), glass.height.toFloat())
        canvas.drawRoundRect(edge, corner, corner, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = rim
        paint.color = if (isDark) 0xB3FFFFFF.toInt() else 0xE6FFFFFF.toInt()
        edge.inset(rim / 2, rim / 2)
        canvas.drawRoundRect(edge, corner - rim / 2, corner - rim / 2, paint)
        return result
    }
}
