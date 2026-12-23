package com.example.feature.boxpreview

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A dish made ready for its container. In a carton, [mound] tells how high the food lies at each grid point; soup lies level. */
internal class BoxFood(val picture: Bitmap, val mound: FloatArray?) {
    val isSoup get() = mound == null
}

/**
 * The dish pictures show food on a round plate. Inside the carton the ring of the plate becomes
 * greaseproof paper. The ring is found by its place and not only by its colour, so white rice or
 * egg in the middle stays. The rules are copied from `cartonFoodLiner.ts` in Pu.
 */
internal object FoodLiner {
    class Plate(val cx: Float, val cy: Float, val rx: Float, val ry: Float)

    private const val OPAQUE = 128
    private val LINER = intArrayOf(224, 203, 168)

    fun findPlate(pixels: IntArray, width: Int, height: Int): Plate? {
        var minX = width; var maxX = -1; var minY = height; var maxY = -1
        for (y in 0 until height) for (x in 0 until width) {
            if (pixels[y * width + x] ushr 24 < OPAQUE) continue
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
        if (maxX < 0) return null
        return Plate((minX + maxX + 1) / 2f, (minY + maxY + 1) / 2f, (maxX - minX + 1) / 2f, (maxY - minY + 1) / 2f)
    }

    /**
     * The opening of the bowl in the picture. A bowl is seen from the side, so its opening is the
     * oval around the widest rows, and the rest below is only the outside of the bowl.
     */
    fun findOpening(pixels: IntArray, width: Int, height: Int): Plate? {
        val outline = findPlate(pixels, width, height) ?: return null
        val spans = IntArray(height) { y ->
            val row = (0 until width).filter { pixels[y * width + it] ushr 24 >= OPAQUE }
            if (row.isEmpty()) 0 else row.last() - row.first() + 1
        }
        val widest = spans.max() * 0.99f
        val middle = (spans.indexOfFirst { it >= widest } + spans.indexOfLast { it >= widest } + 1) / 2f
        return Plate(outline.cx, middle, outline.rx, middle - (outline.cy - outline.ry))
    }

    /** How much of a pixel becomes paper, from 0 to 1. [rho] is 1 on the rim of the plate. */
    fun weight(rho: Float, pixel: Int): Float {
        if (pixel ushr 24 < OPAQUE) return 1f
        val r = pixel shr 16 and 255
        val g = pixel shr 8 and 255
        val b = pixel and 255
        val light = (r + g + b) / 3f
        val chroma = (maxOf(r, g, b) - minOf(r, g, b)).toFloat()
        val plate = smoothstep(light, 165f, 200f) * (1 - smoothstep(chroma, 45f, 75f))
        return maxOf(smoothstep(rho, 0.93f, 0.97f), smoothstep(rho, 0.72f, 0.88f) * plate)
    }

    /** Repaints [pixels] in place and returns the height of the food, 0 to 1, for every pixel. */
    fun dress(pixels: IntArray, width: Int, height: Int, plate: Plate): FloatArray {
        val mound = FloatArray(width * height)
        for (y in 0 until height) {
            val dy = (y + 0.5f - plate.cy) / plate.ry
            for (x in 0 until width) {
                val dx = (x + 0.5f - plate.cx) / plate.rx
                val rho = sqrt(dx * dx + dy * dy)
                val index = y * width + x
                val pixel = pixels[index]
                val weight = weight(rho, pixel)
                mound[index] = (1 - weight) * (1 - smoothstep(rho, 0.3f, 0.95f))
                if (weight == 0f) continue
                val opaque = pixel ushr 24 >= OPAQUE
                val light = if (opaque) ((pixel shr 16 and 255) + (pixel shr 8 and 255) + (pixel and 255)) / 765f else 1f
                fun channel(shift: Int, liner: Int): Int {
                    // Some of the old light stays, so the paper keeps soft folds.
                    val paper = liner * (0.84f + 0.16f * light)
                    val old = if (opaque) (pixel shr shift and 255).toFloat() else paper
                    return (old + (paper - old) * weight).roundToInt().coerceIn(0, 255)
                }
                pixels[index] = (255 shl 24) or (channel(16, LINER[0]) shl 16) or (channel(8, LINER[1]) shl 8) or channel(0, LINER[2])
            }
        }
        return mound
    }
}

internal object BoxPictures {
    private const val FOOD_SIZE = 512
    private const val PLATE_SAMPLE = 128

    /** Inside the rim of the bowl in the picture there is only soup. */
    private const val SOUP_PART = 0.85f

    /** Slow work: call it away from the main thread. [dish] must be a software bitmap. */
    fun food(dish: Bitmap): BoxFood {
        val cropWidth = minOf(dish.width.toFloat(), dish.height * KraftBox.FOOD_ASPECT)
        val cropHeight = cropWidth / KraftBox.FOOD_ASPECT
        val left = (dish.width - cropWidth) / 2
        val top = (dish.height - cropHeight) / 2
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

        val picture = Bitmap.createBitmap(FOOD_SIZE, FOOD_SIZE, Bitmap.Config.ARGB_8888)
        val source = Rect(left.toInt(), top.toInt(), (left + cropWidth).toInt(), (top + cropHeight).toInt())
        Canvas(picture).drawBitmap(dish, source, Rect(0, 0, FOOD_SIZE, FOOD_SIZE), smooth)
        val pixels = IntArray(FOOD_SIZE * FOOD_SIZE)
        picture.getPixels(pixels, 0, FOOD_SIZE, 0, 0, FOOD_SIZE, FOOD_SIZE)

        // The plate is measured on the whole picture, because the crop cuts off its top and bottom.
        val found = FoodLiner.findPlate(sample(dish), PLATE_SAMPLE, PLATE_SAMPLE)
            ?: return BoxFood(picture, FloatArray((KraftBox.FOOD_COLUMNS + 1) * (KraftBox.FOOD_ROWS + 1)))
        val scaleX = dish.width.toFloat() / PLATE_SAMPLE
        val scaleY = dish.height.toFloat() / PLATE_SAMPLE
        val zoomX = FOOD_SIZE / cropWidth
        val zoomY = FOOD_SIZE / cropHeight
        val plate = FoodLiner.Plate(
            (found.cx * scaleX - left) * zoomX, (found.cy * scaleY - top) * zoomY,
            found.rx * scaleX * zoomX, found.ry * scaleY * zoomY,
        )
        val mound = FoodLiner.dress(pixels, FOOD_SIZE, FOOD_SIZE, plate)
        picture.setPixels(pixels, 0, FOOD_SIZE, 0, 0, FOOD_SIZE, FOOD_SIZE)
        return BoxFood(picture, gridOf(mound))
    }

    /** Only the soup, stretched from the oval in the picture to the round paper bowl. Slow work, like [food]. */
    fun soup(dish: Bitmap): BoxFood {
        val opening = FoodLiner.findOpening(sample(dish), PLATE_SAMPLE, PLATE_SAMPLE)
        val half = PLATE_SAMPLE / 2f
        val (cx, cy) = (opening?.cx ?: half) to (opening?.cy ?: half)
        val (rx, ry) = (opening?.rx ?: half) * SOUP_PART to (opening?.ry ?: half) * SOUP_PART
        val scaleX = dish.width.toFloat() / PLATE_SAMPLE
        val scaleY = dish.height.toFloat() / PLATE_SAMPLE
        val source = Rect(
            ((cx - rx) * scaleX).toInt(), ((cy - ry) * scaleY).toInt(), ((cx + rx) * scaleX).toInt(), ((cy + ry) * scaleY).toInt(),
        )
        val picture = Bitmap.createBitmap(FOOD_SIZE, FOOD_SIZE, Bitmap.Config.ARGB_8888)
        Canvas(picture).drawBitmap(dish, source, Rect(0, 0, FOOD_SIZE, FOOD_SIZE), Paint(Paint.FILTER_BITMAP_FLAG))
        return BoxFood(picture, mound = null)
    }

    private fun sample(dish: Bitmap): IntArray {
        val small = Bitmap.createBitmap(PLATE_SAMPLE, PLATE_SAMPLE, Bitmap.Config.ARGB_8888)
        Canvas(small).drawBitmap(dish, null, Rect(0, 0, PLATE_SAMPLE, PLATE_SAMPLE), Paint(Paint.FILTER_BITMAP_FLAG))
        val pixels = IntArray(PLATE_SAMPLE * PLATE_SAMPLE)
        small.getPixels(pixels, 0, PLATE_SAMPLE, 0, 0, PLATE_SAMPLE, PLATE_SAMPLE)
        small.recycle()
        return pixels
    }

    /** One averaged height for every grid point, so the mound has soft edges. */
    private fun gridOf(mound: FloatArray): FloatArray {
        val stride = KraftBox.FOOD_COLUMNS + 1
        val reach = 8
        return FloatArray(stride * (KraftBox.FOOD_ROWS + 1)) { index ->
            val (u, v) = KraftBox.foodUv(index % stride, index / stride)
            val x = (u * FOOD_SIZE).toInt()
            val y = (v * FOOD_SIZE).toInt()
            var sum = 0f
            var count = 0
            for (py in y - reach..y + reach step 4) for (px in x - reach..x + reach step 4) {
                if (px !in 0 until FOOD_SIZE || py !in 0 until FOOD_SIZE) continue
                sum += mound[py * FOOD_SIZE + px]
                count++
            }
            if (count == 0) 0f else sum / count
        }
    }

    /** Paper grain and fibres, always the same because the seed is fixed. */
    fun kraft(): Bitmap {
        val size = 256
        var seed = 7429
        fun random(): Float {
            seed = seed * 1664525 + 1013904223
            return (seed.toLong() and 0xFFFFFFFFL) / 4294967296f
        }
        val grain = IntArray(size * size) { (237 + random() * 18).toInt().let { Color.rgb(it, it, it) } }
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(grain, 0, size, 0, 0, size, size)
        val canvas = Canvas(bitmap)
        val fibre = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(3300) { index ->
            val x = random() * size
            val y = random() * size
            val direction = (if (index % 3 != 0) 0.36f else 1.4f) + (random() - 0.5f) * 1.2f
            val length = 1 + random() * 8
            fibre.color = if (index % 4 != 0) Color.argb(43, 53, 29, 10) else Color.argb(115, 255, 250, 237)
            fibre.strokeWidth = 0.25f + random() * 0.68f
            canvas.drawLine(x, y, x + cos(direction) * length, y + sin(direction) * length, fibre)
        }
        return bitmap
    }

    /** The threads of a table cloth, over and under each other. */
    fun linen(): Bitmap {
        val size = 128
        val thread = 4
        var seed = 511
        fun random(): Float {
            seed = seed * 1664525 + 1013904223
            return (seed.toLong() and 0xFFFFFFFFL) / 4294967296f
        }
        val along = FloatArray(size / thread) { random() }
        val across = FloatArray(size / thread) { random() }
        val pixels = IntArray(size * size) { index ->
            val x = index % size
            val y = index / size
            val isAcross = (x / thread + y / thread) % 2 == 0
            val edge = if (isAcross) y % thread else x % thread
            val own = if (isAcross) across[y / thread] else along[x / thread]
            val light = 0.86f + 0.1f * own + (if (edge == 0) -0.1f else 0f) + (if (isAcross) 0.03f else 0f)
            (255 * light).toInt().let { Color.rgb(it, it, it) }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    /** The batik the carton stands on, with a gold hem. It is squeezed into a square; [KraftBox.cloth] stretches it back. */
    fun cloth(batik: Bitmap): Bitmap {
        val size = 1024
        val cloth = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(cloth)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(batik, null, Rect(0, 0, size, size), paint)
        canvas.scale(size / KraftBox.CLOTH_X, size / KraftBox.CLOTH_Z)
        paint.style = Paint.Style.STROKE
        fun hem(inset: Float, width: Float, colour: Int) {
            paint.color = colour
            paint.strokeWidth = width
            canvas.drawRect(inset, inset, KraftBox.CLOTH_X - inset, KraftBox.CLOTH_Z - inset, paint)
        }
        hem(0.06f, 0.12f, 0xFF0B1730.toInt())
        hem(0.12f, 0.025f, 0xFFD9962B.toInt())
        return cloth
    }

    /** Batik that goes on and on from left to right, with a gold hem on its two long sides. */
    fun runner(batik: Bitmap): Bitmap {
        val size = 1024
        val cloth = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(cloth)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(batik, null, Rect(0, 0, size, size), paint)
        for ((colour, near, far) in listOf(Triple(0xFF0B1730.toInt(), 0f, 34f), Triple(0xFFD9962B.toInt(), 22f, 32f))) {
            paint.color = colour
            canvas.drawRect(0f, near, size.toFloat(), far, paint)
            canvas.drawRect(0f, size - far, size.toFloat(), size - near, paint)
        }
        return cloth
    }

    /** A dark patch that fades to nothing at its edges. */
    fun softPatch(): Bitmap {
        val size = 128
        val pixels = IntArray(size * size) { index ->
            val x = (index % size + 0.5f) / size * 2 - 1
            val y = (index / size + 0.5f) / size * 2 - 1
            val inside = (1 - smoothstep(abs(x), 0.45f, 1f)) * (1 - smoothstep(abs(y), 0.45f, 1f))
            Color.argb((175 * inside).toInt(), 12, 7, 4)
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    /** The colour of a drink: the middle of its picture, without the clear and the nearly white parts. */
    fun drinkColour(picture: Bitmap): Int? {
        val sums = LongArray(3)
        var count = 0
        sample(picture).forEachIndexed { index, pixel ->
            val x = index % PLATE_SAMPLE
            val y = index / PLATE_SAMPLE
            if (x !in 44..84 || y !in 44..100 || Color.alpha(pixel) < 200) return@forEachIndexed
            val parts = intArrayOf(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
            if (parts.min() > 215) return@forEachIndexed
            parts.forEachIndexed { part, value -> sums[part] += value.toLong() }
            count++
        }
        if (count < 40) return null
        return Color.rgb((sums[0] / count).toInt(), (sums[1] / count).toInt(), (sums[2] / count).toInt())
    }

    fun frontPrint(): Bitmap = print { canvas, paint ->
        paint.color = 0xFF3C281B.toInt()
        canvas.scale(WIDTH / (256 * 2.8f), HEIGHT / 256f)
        canvas.centred("WAWASAN", 358f, 91f, 89f, 7f, paint)
        canvas.centred("PAK USOP CATERING", 358f, 187f, 31f, 3f, paint)
    }

    fun sticker(): Bitmap = print { canvas, paint ->
        canvas.scale(WIDTH / 384f, HEIGHT / 144f)
        paint.color = 0xFFFFF9EE.toInt()
        canvas.drawRoundRect(RectF(3f, 3f, 381f, 141f), 10f, 10f, paint)
        paint.color = 0xFF3E2A1B.toInt()
        canvas.centred("WAWASAN", 192f, 73f, 55f, 5f, paint)
    }

    private const val WIDTH = 1024
    private const val HEIGHT = 256

    private fun print(draw: (Canvas, Paint) -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap), Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = Typeface.DEFAULT_BOLD })
        return bitmap
    }

    private fun Canvas.centred(text: String, x: Float, middle: Float, size: Float, spacing: Float, paint: Paint) {
        paint.textSize = size
        paint.letterSpacing = spacing / size
        val metrics = paint.fontMetrics
        drawText(text, x - paint.measureText(text) / 2, middle - (metrics.ascent + metrics.descent) / 2, paint)
    }
}
