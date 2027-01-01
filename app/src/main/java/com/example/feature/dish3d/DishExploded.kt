package com.example.feature.dish3d

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Size
import com.example.domain.booking.UploadedPicture
import com.example.feature.booking.webPicture
import com.example.feature.dish3d.DishMotion.Companion.mix
import com.example.feature.dish3d.DishMotion.Companion.smooth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * A dish or drink that opens as the owner's Google AI Studio picture: its ingredients rise out of it and hover above
 * it, a drink pours up out of its glass. The same pictures and motion as Wawasan Hub (VerticalExplodedStage.tsx).
 */
internal class DishExploded(
    val name: String,
    /** The row of the picture where the plate, bowl or glass begins. */
    val rim: Int,
    val pours: Boolean,
    /** What is in it, for a guest who cannot have something: the picture itself carries no names. */
    val contains: List<String>,
    /** Where a picture the owner uploaded is, or null for one inside the app. */
    val address: String? = null,
) {
    companion object {
        /** From the tap until the card is down and the dish open; what hovers settles a moment later. */
        const val OPEN_MS = 1_900

        /** Until the last of it is back on the plate. */
        const val CLOSE_MS = 1_400
        const val FOLDER = "dishes/exploded"

        @Volatile
        private var dishes: Map<String, DishExploded>? = null

        @Volatile
        private var words: Map<String, Pair<String, String>>? = null

        fun all(assets: AssetManager) = dishes ?: JSONObject(text(assets, "dishes")).let { json ->
            json.keys().asSequence().associateWith { name ->
                json.getJSONObject(name).run {
                    val parts = getJSONArray("contains")
                    DishExploded(name, getInt("rim"), getBoolean("pours"), List(parts.length()) { parts.getString(it) })
                }
            }
        }.also { dishes = it }

        /** The opened picture of a menu picture, or null when it has none. */
        fun find(assets: AssetManager, image: String?): DishExploded? = uploaded(assets, image)
            ?: image?.takeIf { "/cutouts/" in it }?.substringAfterLast('/')?.substringBefore('?')?.substringBeforeLast('.')?.let { all(assets)[it] }

        private fun uploaded(assets: AssetManager, image: String?): DishExploded? = UploadedPicture.read(image)?.run {
            DishExploded(id, rim, pours, has.filter { it in words(assets) }, webPicture(explodedPath))
        }

        /** The words for a part: English and Malay. */
        fun word(assets: AssetManager, part: String, english: Boolean): String =
            words(assets).getValue(part).let { if (english) it.first else it.second }

        private fun words(assets: AssetManager): Map<String, Pair<String, String>> = words ?: JSONObject(text(assets, "names")).let { json ->
                json.keys().asSequence().associateWith { key -> json.getJSONObject(key).run { getString("en") to getString("bm") } }
            }.also { words = it }

        private fun text(assets: AssetManager, name: String) = assets.open("$FOLDER/$name.json").bufferedReader().use { it.readText() }
    }
}

/** The picture cut into its layers, each a little picture of its own. Made away from the screen's own thread. */
internal class ExplodedArt(
    val layers: ExplodedLayers, val width: Int, val height: Int, val rim: Int, private val cuts: List<Cut>,
    plate: ExplodedPlate? = null, sheet: ImageBitmap? = null,
) {
    class Cut(val picture: ImageBitmap, val x: Int, val y: Int)

    /** What stands on the table. */
    val base = layers.layers.indexOfFirst { it.isBase }

    /** The dish with and without its toppings, for a dish that has both pictures. */
    val plate = if (plate == null || sheet == null) null else PlateArt(plate, sheet, cuts.map { Offset(it.x + it.picture.width / 2f, it.y + it.picture.height / 2f) }, base)

    /** The dish without what pours into it. */
    val dishLeft: Int
    val dishRight: Int
    val dishTop = rim
    val dishBottom: Int

    init {
        val dots = layers.labels.indices.filter { layers.labels[it] == base && it / layers.width >= rim * layers.height / height }
        dishLeft = dots.minOf { it % layers.width } * width / layers.width
        dishRight = (dots.maxOf { it % layers.width } + 1) * width / layers.width
        dishBottom = (layers.layers[base].bottom + 1) * height / layers.height
    }

    fun cut(layer: Int) = cuts[layer]

    companion object {
        private const val MAP_WIDTH = 128
        private const val EDGE = 2

        /** Dots over which what rose out of a bowl fades into it. */
        private const val ROOT_FADE = 26

        /** One the owner uploaded comes from the server the first time and from the phone after that. */
        suspend fun load(context: Context, dish: DishExploded): ExplodedArt {
            if (dish.address == null) return load(context.assets, dish)
            val request = ImageRequest.Builder(context).data(dish.address).size(Size.ORIGINAL).allowHardware(false)
                // This one is recycled after it is cut up.
                .memoryCachePolicy(CachePolicy.DISABLED).build()
            val picture = (context.imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap ?: error("No picture of ${dish.name}")
            return cutUp(picture, dish, null)
        }

        fun load(assets: AssetManager, dish: DishExploded): ExplodedArt {
            val picture = assets.open("${DishExploded.FOLDER}/${dish.name}.webp").use { BitmapFactory.decodeStream(it) }!!
            return cutUp(picture, dish, ExplodedPlate.all(assets)[dish.name])
        }

        private fun cutUp(picture: Bitmap, dish: DishExploded, plate: ExplodedPlate?): ExplodedArt {
            val width = picture.width
            // Below the upright picture some files hold the dish with and without its toppings.
            val height = plate?.from ?: picture.height
            val dots = IntArray(width * height).also { picture.getPixels(it, 0, width, 0, 0, width, height) }
            val sheet = plate?.let { Bitmap.createBitmap(picture, 0, height, width, picture.height - height).asImageBitmap() }
            picture.recycle()
            val mapHeight = (height * MAP_WIDTH.toFloat() / width).roundToInt()
            val sum = IntArray(MAP_WIDTH * mapHeight)
            val count = IntArray(sum.size)
            for (y in 0 until height) for (x in 0 until width) {
                val at = y * mapHeight / height * MAP_WIDTH + x * MAP_WIDTH / width
                sum[at] += dots[y * width + x] ushr 24
                count[at]++
            }
            val layers = ExplodedLayers.find(IntArray(sum.size) { sum[it] / count[it] }, MAP_WIDTH, mapHeight, dish.rim.toFloat() / height, dish.pours, plate?.parts)
            return ExplodedArt(
                layers, width, height, dish.rim, layers.layers.mapIndexed { index, _ -> cut(layers, index, dots, width, height, dish.rim) },
                plate, sheet,
            )
        }

        private fun cut(map: ExplodedLayers, index: Int, dots: IntArray, width: Int, height: Int, rim: Int): Cut {
            val layer = map.layers[index]
            val stepX = width.toFloat() / map.width
            val stepY = height.toFloat() / map.height
            val left = max(0, ((layer.left - EDGE) * stepX).toInt())
            val top = max(0, ((layer.top - EDGE) * stepY).toInt())
            val right = min(width, ((layer.right + 1 + EDGE) * stepX).toInt() + 1)
            val bottom = min(height, ((layer.bottom + 1 + EDGE) * stepY).toInt() + 1)
            fun isIn(x: Int, y: Int) = if (x in 0 until map.width && y in 0 until map.height && map.labels[y * map.width + x] == index) 1f else 0f
            val out = IntArray((right - left) * (bottom - top))
            for (y in top until bottom) {
                // The dish begins at its rim to the dot, not to the nearest step of the coarse map.
                if (layer.isBase && !map.isPour && y < rim) continue
                val fade = if (layer.isRooted) ((rim - y).toFloat() / ROOT_FADE).coerceIn(0f, 1f) else 1f
                if (fade == 0f) continue
                val mapY = (y + 0.5f) / stepY - 0.5f
                val rowY = kotlin.math.floor(mapY).toInt()
                val partY = mapY - rowY
                for (x in left until right) {
                    val dot = dots[y * width + x]
                    if (dot ushr 24 == 0) continue
                    val mapX = (x + 0.5f) / stepX - 0.5f
                    val rowX = kotlin.math.floor(mapX).toInt()
                    val partX = mapX - rowX
                    val share = mix(mix(isIn(rowX, rowY), isIn(rowX + 1, rowY), partX), mix(isIn(rowX, rowY + 1), isIn(rowX + 1, rowY + 1), partX), partY)
                    if (share == 0f) continue
                    val seen = (1 - (1 - share) * (1 - share)) * fade
                    out[(y - top) * (right - left) + x - left] = ((dot ushr 24) * seen).roundToInt() shl 24 or (dot and 0xFFFFFF)
                }
            }
            return Cut(Bitmap.createBitmap(out, right - left, bottom - top, Bitmap.Config.ARGB_8888).asImageBitmap(), left, top)
        }
    }
}

/** How the picture lies on the screen: whole over the plate on the card, open from the top of the screen to the card. */
internal class ExplodedView(private val art: ExplodedArt, private val frame: DishFrame, private val top: Float) {
    val middleX = (art.dishLeft + art.dishRight) / 2f
    val middleY = (art.dishTop + art.dishBottom) / 2f

    /** Pixels for one dot of the picture. */
    fun zoom(back: Float) = mix(
        // A tall glass is as high as its place on the card, a plate as wide.
        min(frame.picture * WHOLE / (art.dishRight - art.dishLeft), frame.picture * TALLEST / (art.dishBottom - art.dishTop)),
        min((frame.openY - top) / middleY, frame.width / (art.width * WIDEST)),
        back,
    )

    /** A flat plate lies a little lower on the card, as in its menu picture. */
    val drop = if (art.layers.isPour) 0f else max(0f, frame.picture * LOW - (art.dishBottom - art.dishTop) * zoom(0f) / 2)

    /** Where the dot of the picture's top left corner is. */
    fun corner(back: Float): Offset = zoom(back).let { zoom ->
        Offset(frame.plateX - mix(middleX, art.width / 2f, back) * zoom, mix(frame.plateY + drop, frame.openY, back) - middleY * zoom)
    }

    private companion object {
        const val WHOLE = 0.97f
        const val TALLEST = 0.86f

        /** The foot of every dish stands at least this far below the middle of its picture. */
        const val LOW = 0.24f

        /** Nothing in the pictures reaches their outer edges. */
        const val WIDEST = 0.78f
    }
}

/** Drawn over the whole card, straight to the draw phase. It takes no touches: those are for the card below it. */
@Composable
internal fun DishExplodedScene(
    dish: DishExploded, frame: DishFrame, top: Float, apart: DishApart, lean: () -> Offset, instant: Boolean, modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val art by produceState<ExplodedArt?>(null, dish) {
        value = withContext(Dispatchers.Default) { runCatching { ExplodedArt.load(context, dish) }.getOrNull() }
        if (value == null) apart.giveUp()
    }
    val shown = art ?: return
    val motion = remember(shown) { ExplodedMotion(shown.layers) }
    val view = remember(shown, frame) { ExplodedView(shown, frame, top) }
    var tick by remember { mutableLongStateOf(0L) }
    val isStill by rememberUpdatedState(instant)
    LaunchedEffect(shown) { apart.isReady = true }
    LaunchedEffect(motion, apart.isWanted) {
        var last = 0L
        fun step(now: Long): Boolean {
            val passed = if (last == 0L) 1f / 60 else ((now - last) / 1e9f).coerceIn(0.001f, 0.05f)
            last = now
            return motion.advance(passed, apart.isWanted, isStill).also { tick = now }
        }
        while (withFrameNanos(::step)) Unit
        // Open, everything hovers until it is closed; whole, nothing is drawn.
        while (apart.isWanted && !isStill) withInfiniteAnimationFrameNanos(::step)
    }
    Canvas(
        modifier.fillMaxSize()
            .graphicsLayer {
                // The whole picture turns a little with the phone, about the middle of what is open.
                val share = if (instant) 0f else motion.back.coerceIn(0f, 1f) * (if (tick >= 0) 1 else 0)
                rotationX = (-lean().y * TILT * share).coerceIn(-5f, 5f)
                rotationY = (lean().x * TILT * share).coerceIn(-5f, 5f)
                cameraDistance = 16f
                transformOrigin = TransformOrigin(0.5f, frame.openY / frame.height * 0.6f)
            }
            .clearAndSetSemantics { testTag = "dish_exploded" },
    ) {
        if (tick >= 0 && apart.open > 0f) drawExploded(shown, motion, view, if (instant) Offset.Zero else lean(), smooth(apart.open / 0.05f), instant)
    }
}

private fun DrawScope.drawExploded(art: ExplodedArt, motion: ExplodedMotion, view: ExplodedView, lean: Offset, arrived: Float, instant: Boolean) {
    val back = motion.back.coerceIn(0f, 1.06f)
    val open = back.coerceAtMost(1f)
    val zoom = view.zoom(back)
    val corner = view.corner(back)
    val time = motion.seconds
    val layers = art.layers
    val dish = layers.layers[art.base]
    val tall = (art.dishBottom - art.dishTop).toFloat()
    val wide = (art.dishRight - art.dishLeft).toFloat()
    val surface = art.dishTop + tall * 0.42f

    fun shadow(x: Float, y: Float, width: Float, height: Float, alpha: Float) {
        if (alpha <= 0.008f) return
        withTransform({ translate(x, y); scale(width / 2, height / 2, Offset.Zero) }) { drawCircle(SHADOW, 1f, Offset.Zero, alpha = alpha.coerceAtMost(1f)) }
    }

    withTransform({ translate(corner.x, corner.y); scale(zoom, zoom, Offset.Zero) }) {
        shadow(view.middleX, art.dishBottom - 8f, wide * 0.9f, max(38f, tall * if (layers.isPour) 0.09f else 0.3f), 0.28f * open * arrived)

        art.plate?.let { plate ->
            val bob = if (instant) 0f else sin(time * 1.2f + dish.phase) * 1.3f * open
            drawPlate(art, plate, motion, Offset(lean.x * dish.depth * LEAN_X * 0.09f * open, bob + lean.y * dish.depth * LEAN_Y * 0.09f * open), lean, arrived, instant)
            return@withTransform
        }

        // What flies comes up from behind the dish and never shows below it.
        clipRect(-4_000f, -4_000f, 4_000f, art.dishTop + tall * if (layers.isPour) 1f else 0.6f) {
            layers.layers.forEachIndexed { index, layer ->
                val at = motion.at(index).coerceIn(0f, 1.24f)
                if (layer.isBase || at <= 0.012f) return@forEachIndexed
                val share = at.coerceAtMost(1f)
                val cut = art.cut(index)
                val isHeavy = layer.weight == ExplodedLayers.Weight.HEAVY
                val sway = if (instant) 0f else (if (isHeavy) 4.9f + layer.depth * 5.9f else 8.6f + layer.depth * 13f) * share
                val middleX = cut.x + cut.picture.width / 2f
                val middleY = cut.y + cut.picture.height / 2f
                val lift = if (layers.isPour) 0f else min(0f, max(-(layer.lift - 1) * (art.rim - middleY) * at, -cut.y.toFloat()))
                val x = middleX + (view.middleX - middleX) * (1 - at) * (if (layers.isPour) 0.38f else 0.22f) +
                    cos(time * (if (isHeavy) 0.92f else 1.22f) + layer.phase * 1.3f) * sway * 0.42f + lean.x * layer.depth * LEAN_X * share
                val y = middleY + (art.rim - middleY) * (1 - at) * 0.96f + lift +
                    sin(time * (if (isHeavy) 1.2f else 1.62f) + layer.phase) * sway + lean.y * layer.depth * LEAN_Y * share
                val size = if (layers.isPour) 0.56f + at * 0.44f else if (isHeavy) 0.8f + at * 0.2f else 0.66f + at * 0.34f
                val turn = (1 - share) * (if (index % 2 == 1) 1 else -1) * (if (isHeavy) 0.03f else 0.08f) +
                    if (instant) 0f else sin(time * (if (isHeavy) 1.05f else 1.45f) + layer.phase) * (if (isHeavy) 0.012f else 0.028f) * share
                withTransform({
                    translate(x, y)
                    rotate(turn * 180f / PI.toFloat(), Offset.Zero)
                    scale(size, size, Offset.Zero)
                    translate(-cut.picture.width / 2f, -cut.picture.height / 2f)
                }) { drawImage(cut.picture, IntOffset.Zero, cut.picture.whole, filterQuality = FilterQuality.High, alpha = min(1f, share * 1.9f)) }
            }
        }

        val cut = art.cut(art.base)
        val bob = if (instant) 0f else sin(time * 1.2f + dish.phase) * 3.2f * open
        val leanX = lean.x * dish.depth * LEAN_X * 0.35f * open
        val leanY = lean.y * dish.depth * LEAN_Y * 0.35f * open
        if (!layers.isPour) {
            val breath = if (instant) 1f else 1 + sin(time * 1.25f) * 0.006f * open
            withTransform({ translate(leanX * 0.25f, bob * 0.42f + leanY * 0.25f); scale(breath, breath, Offset(view.middleX, view.middleY)) }) {
                drawImage(cut.picture, IntOffset.Zero, cut.picture.whole, IntOffset(cut.x, cut.y), cut.picture.whole, alpha = arrived, filterQuality = FilterQuality.High)
            }
        } else {
            val solid = (art.rim - cut.y).coerceIn(0, cut.picture.height - 1)
            val rest = IntSize(cut.picture.width, cut.picture.height - solid)
            withTransform({ translate(leanX * 0.14f, bob * 0.25f) }) {
                drawImage(cut.picture, IntOffset(0, solid), rest, IntOffset(cut.x, art.rim), rest, alpha = arrived, filterQuality = FilterQuality.High)
            }
            // The stream climbs out of the glass, sways while it is open and drains back.
            val poured = motion.at(art.base).coerceIn(0f, 1.06f)
            if (poured > 0.01f) clipRect(-4_000f, art.rim * (1 - poured) - 32f * poured, 4_000f, art.rim + 4f) {
                var row = 0
                while (row < solid) {
                    val rows = min(SLICE, solid - row)
                    val loose = (1 - row.toFloat() / solid).let { it * it }
                    // The head of the stream thins out, never a straight edge.
                    val head = soft((cut.y + row - art.rim * (1 - poured)) / (STREAM_HEAD * (1 - 0.9f * poured.coerceAtMost(1f).pow(8))))
                    val wave = if (instant) 0f else (sin(time * 2.25f + row * 0.013f) * 9.2f + sin(time * 1.15f - row * 0.008f) * 3.8f) * loose * poured.coerceAtMost(1f)
                    withTransform({ translate(wave + leanX * loose * 0.72f, bob * loose * 0.36f) }) {
                        drawImage(
                            cut.picture, IntOffset(0, row), IntSize(cut.picture.width, rows), IntOffset(cut.x, cut.y + row), IntSize(cut.picture.width, if (head < 1f) rows else rows + 1),
                            alpha = min(1f, poured / 0.14f) * head * arrived, filterQuality = FilterQuality.Medium,
                        )
                    }
                    row += rows
                }
            }
        }

        // Each thing in the air throws a soft shadow on the dish, fainter the higher it is. A glass has no room for one.
        if (layers.isPour) return@withTransform
        layers.layers.forEachIndexed { index, layer ->
            val share = motion.at(index).coerceIn(0f, 1f)
            if (layer.isBase || share <= 0.02f) return@forEachIndexed
            val piece = art.cut(index)
            val high = ((surface - piece.y - piece.picture.height / 2f) / (art.height * 0.68f)).coerceIn(0f, 1.35f)
            val across = min(wide * 0.62f, piece.picture.width * 0.88f) * (1 - min(0.46f, high * 0.38f))
            val away = ((piece.x + piece.picture.width / 2f - view.middleX) * 0.68f).coerceIn(-wide * 0.33f, wide * 0.33f)
            val strength = if (layer.weight == ExplodedLayers.Weight.HEAVY) 0.3f else 0.22f
            shadow(view.middleX + away, surface + (layer.middleY - 0.5f) * tall * 0.12f, across, across * 0.32f, share * strength * (1 - min(0.78f, high * 0.68f)))
        }
    }
}

private val ImageBitmap.whole get() = IntSize(width, height)

/** A circle of one dot, drawn to any size. */
private val SHADOW = Brush.radialGradient(
    0f to Color(0.04f, 0.024f, 0.016f, 0.92f), 0.55f to Color(0.04f, 0.024f, 0.016f, 0.42f), 1f to Color.Transparent, center = Offset.Zero, radius = 1f,
)

/** Rows of a stream that sway as one. */
private const val SLICE = 14

/** Dots over which the head of a rising stream thins out. */
private const val STREAM_HEAD = 150f

/** How far something near moves when the phone leans, in dots of the picture. */
internal const val LEAN_X = 32f
internal const val LEAN_Y = 27f
private const val TILT = 4f
