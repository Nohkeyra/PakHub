package com.example.feature.dish3d

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.feature.dish3d.DishMotion.Companion.mix
import com.example.feature.dish3d.DishMotion.Companion.smooth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * A dish or drink that bursts open: every piece is thrown out of it, all of it hangs apart for a moment, then each
 * piece draws in to its ingredient's layer above the finished dish. The same pictures, places and timing as
 * Wawasan Hub (dishBurst.ts and burstScene in dishScene.ts). Places are in dots of a picture [width] by [height].
 */
internal class DishBurst(
    val name: String,
    val width: Float,
    val height: Float,
    /** The finished dish on the sheet, and where its top left corner stands. */
    val dish: DishPieces.Cut,
    val dishX: Float,
    val dishY: Float,
    /** Where everything comes from. */
    val mouthX: Float,
    val mouthY: Float,
    /** Highest first. */
    val pieces: List<Piece>,
    val drops: List<DishPieces.Cut>,
    val labels: List<Label>,
    /** What is in the dish but not in its picture, for a guest who cannot have it. */
    val also: List<String>,
    /** One picture of it all, where steam and pours join the pieces. */
    val hasPicture: Boolean,
) {
    class Piece(val cut: DishPieces.Cut, val x: Float, val y: Float, val width: Float, val height: Float, val layer: Int, index: Int, mouthX: Float) {
        private val loose = min(1f, 120f / max(width, height))
        private val reach = (0.45f + 0.55f * share(index, 0.7549f)) * loose

        /** Where it hangs in the cloud: large pieces keep nearer their place, the small ones are thrown widest. */
        val cloudX = x + (x - mouthX) * 0.35f * loose + cos(index * SPREAD) * 250f * reach
        val cloudY = y + sin(index * SPREAD) * 130f * reach
        val cloudSize = 1 + 0.45f * loose * share(index, 0.5698f)
        val turn = (if (index % 2 == 1) 1 else -1) * (0.15f + 1.5f * loose * share(index, 0.618f))
        val start = DIP + layer * AFTER + 0.05f * share(index, 0.3819f)
    }

    /** The end of the name's line, beside its layer. */
    class Label(val name: String, val x: Float, val y: Float)

    companion object {
        /** From the tap to every piece at rest. */
        const val OPEN_MS = 1_950
        const val DIP = 0.16f
        const val AFTER = 0.03f
        const val FLY = 1.5f
        const val DRAW_IN = 0.38f
        private const val SPREAD = 2.39996f
        const val FOLDER = "dishes/burst"

        private val read = LruCache<String, DishBurst>(24)

        @Volatile
        private var files: Set<String>? = null

        @Volatile
        private var words: Map<String, Pair<String, String>>? = null

        internal fun share(index: Int, step: Float) = (index * step) % 1f

        /** The burst of a menu picture, or null when it has none. */
        fun find(assets: AssetManager, image: String?): DishBurst? {
            val name = image?.substringAfterLast('/')?.substringBeforeLast('.') ?: return null
            val known = files ?: assets.list(FOLDER).orEmpty().toSet().also { files = it }
            if ("$name.json" !in known || name == "names") return null
            return read.get(name) ?: parse(name, text(assets, name)).also { read.put(name, it) }
        }

        /** The words for a part: English and Malay. */
        fun word(assets: AssetManager, part: String, english: Boolean): String {
            val known = words ?: JSONObject(text(assets, "names")).let { json ->
                json.keys().asSequence().associateWith { key -> json.getJSONObject(key).run { getString("en") to getString("bm") } }
            }.also { words = it }
            return known.getValue(part).let { if (english) it.first else it.second }
        }

        private fun text(assets: AssetManager, name: String) = assets.open("$FOLDER/$name.json").bufferedReader().use { it.readText() }

        fun parse(name: String, text: String): DishBurst {
            val json = JSONObject(text)
            val size = json.getJSONArray("size")
            val dish = json.getJSONArray("glass")
            val mouth = json.getJSONArray("mouth")
            val mouthX = mouth.number(0)
            return DishBurst(
                name = name,
                width = size.number(0), height = size.number(1),
                dish = dish.cut(), dishX = dish.number(4), dishY = dish.number(5),
                mouthX = mouthX, mouthY = mouth.number(1),
                pieces = json.getJSONArray("pieces").rows { index, row ->
                    Piece(row.cut(), row.number(4), row.number(5), row.number(6), row.number(7), row.optInt(8, index), index, mouthX)
                },
                drops = json.getJSONArray("drops").rows { _, row -> row.cut() },
                labels = json.getJSONArray("names").rows { _, row -> Label(row.getString(0), row.number(1), row.number(2)) },
                also = json.optJSONArray("also")?.let { list -> List(list.length()) { list.getString(it) } }.orEmpty(),
                hasPicture = json.optBoolean("picture"),
            )
        }

        private fun <T> JSONArray.rows(row: (Int, JSONArray) -> T) = List(length()) { row(it, getJSONArray(it)) }
        private fun JSONArray.number(at: Int) = getDouble(at).toFloat()
        private fun JSONArray.cut() = DishPieces.Cut(getInt(0), getInt(1), getInt(2), getInt(3))
    }
}

/** How the picture lies on the screen: whole over the plate on the card, apart from the top of the screen to the card. */
internal class DishBurstView(private val burst: DishBurst, private val frame: DishFrame, private val top: Float, private val names: Float) {
    private val dishMiddleX = burst.dishX + burst.dish.width / 2f
    private val dishMiddleY = burst.dishY + burst.dish.height / 2f

    /** Pixels for one dot of the picture. */
    fun zoom(back: Float) = mix(
        frame.picture * WHOLE / burst.dish.width,
        min((frame.openY - top) / dishMiddleY, (frame.width - 2 * names) / (burst.width * 0.72f)),
        back,
    )

    fun at(x: Float, y: Float, back: Float): Offset {
        val zoom = zoom(back)
        return Offset(
            frame.plateX + (x - mix(dishMiddleX, burst.width / 2, back)) * zoom,
            mix(frame.plateY, frame.openY, back) + (y - dishMiddleY) * zoom,
        )
    }

    private companion object {
        /** How much of the menu picture's width the dish and its shadow take. */
        const val WHOLE = 0.97f
    }
}

private fun glide(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * t * (t * (t * 6 - 15) + 10)
}

/** Thrown out hard, then nearly still: the slow moment when everything hangs apart. */
private fun thrown(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return 0.94f * (1 - exp(-11 * t)) + 0.06f * t
}

/** Drawn over the whole card. It takes no touches: those are for the card below it. */
@Composable
internal fun DishBurstScene(burst: DishBurst, view: DishBurstView, apart: DishApart, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val art by produceState<Pair<ImageBitmap, ImageBitmap?>?>(null, burst) {
        fun picture(end: String) = assets.open("${DishBurst.FOLDER}/${burst.name}$end.webp").use { BitmapFactory.decodeStream(it) }!!.asImageBitmap()
        value = withContext(Dispatchers.IO) {
            runCatching { picture("-letup") to if (burst.hasPicture) picture("") else null }.getOrNull()
        }
        if (value == null) apart.giveUp()
    }
    LaunchedEffect(art) { if (art != null) apart.isReady = true }
    Canvas(modifier.fillMaxSize().clearAndSetSemantics { testTag = "dish_burst" }) {
        val (sheet, picture) = art ?: return@Canvas
        val now = apart.open * DishBurst.OPEN_MS / 1000f
        if (now > 0f) drawBurst(burst, view, sheet, picture, now, apart.isWanted)
    }
}

private fun DrawScope.drawBurst(burst: DishBurst, view: DishBurstView, sheet: ImageBitmap, picture: ImageBitmap?, now: Float, isOpening: Boolean) {
    // The view draws back with the blast, not before it.
    val back = glide((now - 0.04f) / 0.5f)
    val zoom = view.zoom(back)

    fun part(cut: DishPieces.Cut, x: Float, y: Float, width: Float, height: Float, alpha: Float, turn: Float = 0f) {
        if (alpha <= 0.004f || width <= 0f || height <= 0f) return
        val middle = view.at(x, y, back)
        withTransform({
            translate(middle.x, middle.y)
            if (turn != 0f) rotate(turn * 180f / PI.toFloat(), Offset.Zero)
            scale(width * zoom / cut.width, height * zoom / cut.height, Offset.Zero)
            translate(-cut.width / 2f, -cut.height / 2f)
        }) {
            drawImage(
                sheet, IntOffset(cut.x, cut.y), IntSize(cut.width, cut.height), IntOffset.Zero, IntSize(cut.width, cut.height),
                alpha = alpha.coerceAtMost(1f), filterQuality = FilterQuality.High,
            )
        }
    }

    val landed = if (picture == null) 0f else smooth((now - (DishBurst.OPEN_MS / 1000f - 0.3f)) / 0.26f)
    val leaving = 1 - smooth(landed * 2 - 1)
    if (landed < 1f) {
        // A short warm flash as it lets go.
        val flash = ((now - DishBurst.DIP) / 0.05f).coerceIn(0f, 1f) * (1 - smooth((now - DishBurst.DIP) / 0.34f))
        if (isOpening && flash > 0.01f) {
            val mouth = view.at(burst.mouthX, burst.mouthY, back)
            val radius = 300 * zoom
            val glow = Brush.radialGradient(
                0f to Color(1f, 0.84f, 0.59f, 0.5f * flash), 0.35f to Color(0.9f, 0.59f, 0.31f, 0.2f * flash), 1f to Color.Transparent,
                center = mouth, radius = radius,
            )
            drawCircle(glow, radius, mouth)
        }

        fun piece(piece: DishBurst.Piece, at: Float, alpha: Float) {
            val flown = (at - piece.start) / DishBurst.FLY
            if (flown <= 0f) return
            val out = thrown(flown)
            val home = glide((flown - DishBurst.DRAW_IN) / (1 - DishBurst.DRAW_IN))
            val grown = mix(0.12f, mix(piece.cloudSize, 1f, home), out)
            part(
                piece.cut,
                mix(mix(burst.mouthX, piece.cloudX, out), piece.x, home), mix(mix(burst.mouthY + 30, piece.cloudY, out), piece.y, home),
                piece.width * grown, piece.height * grown,
                alpha * smooth(flown / 0.04f), piece.turn * (0.4f + out + 0.35f * flown) * (1 - home),
            )
        }
        for (one in burst.pieces.asReversed()) {
            // A fainter copy just behind it, only while it is fast.
            val speed = 1 - smooth((now - one.start) / 0.3f)
            if (isOpening && speed > 0.05f) piece(one, now - 0.022f, 0.35f * speed)
            piece(one, now, leaving)
        }

        // The dish squats, jumps a little and settles; what leaves it comes from behind it.
        val kick = ((now - DishBurst.DIP) / 0.42f).coerceIn(0f, 1f)
        val squash = if (now < DishBurst.DIP) {
            1 - 0.06f * sin(now / DishBurst.DIP * PI.toFloat() / 2)
        } else {
            1 - 0.06f * exp(-5 * kick) * cos(9 * kick) * (1 - kick)
        }
        val tall = burst.dish.height * squash
        part(
            burst.dish, burst.dishX + burst.dish.width / 2f, burst.dishY + burst.dish.height - tall / 2,
            burst.dish.width * (1 + (1 - squash) * 0.6f), tall, leaving * smooth(now / 0.07f),
        )

        // Loose bits fly out further than the rest, and are gone.
        if (isOpening && burst.drops.isNotEmpty()) for (index in 0 until DROPS) {
            fun share(step: Float) = (index * step + step) % 1f
            val t = (now - DishBurst.DIP - 0.09f * share(0.7549f)) / (0.7f + 0.35f * share(0.5698f))
            if (t <= 0f || t >= 1f) continue
            val cut = burst.drops[index % burst.drops.size]
            val lean = (share(0.618f) - 0.5f) * 2
            val speed = 420 + 1050 * share(0.7549f)
            val size = (0.25f + 0.6f * share(0.5698f)) * (1 - 0.4f * t)
            part(
                cut, burst.mouthX + lean * 380 * (1 - (1 - t) * (1 - t)), burst.mouthY - speed * t * 1.5f + 900 * t * t,
                cut.width * size, cut.height * size * (1 + 0.6f * (1 - t)), smooth(t / 0.06f) * min(1f, (1 - t) / 0.35f), lean * 0.9f * (1 - t),
            )
        }
    }
    if (picture != null && landed > 0f) {
        val corner = view.at(0f, 0f, back)
        withTransform({ translate(corner.x, corner.y); scale(zoom * burst.width / picture.width, zoom * burst.height / picture.height, Offset.Zero) }) {
            drawImage(picture, alpha = landed, filterQuality = FilterQuality.High)
        }
    }
}

private const val DROPS = 26

/** The names of the parts, on both sides, each with a line to its layer. */
@Composable
internal fun DishBurstNames(burst: DishBurst, view: DishBurstView, english: Boolean, shown: () -> Float, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val ink = MaterialTheme.colorScheme.onBackground
    val line = MaterialTheme.colorScheme.primary
    val words = remember(burst, english) { burst.labels.map { DishBurst.word(assets, it.name, english) } }
    Canvas(modifier.fillMaxSize()) {
        val progress = shown()
        if (progress <= 0f) return@Canvas
        val edge = 16.dp.toPx()
        burst.labels.forEachIndexed { index, label ->
            val share = (progress * (1 + burst.labels.size * NAME_STEP) - index * NAME_STEP).coerceIn(0f, 1f)
            if (share <= 0f) return@forEachIndexed
            val isRight = label.x > burst.width / 2
            val text = measurer.measure(
                words[index], style.copy(textAlign = if (isRight) TextAlign.End else TextAlign.Start),
                constraints = Constraints(maxWidth = NAME_WIDTH.dp.roundToPx()),
            )
            val to = view.at(label.x, label.y, 1f)
            drawText(text, ink, Offset(if (isRight) size.width - edge - text.size.width else edge, to.y - text.size.height / 2f), alpha = share)
            val side = if (isRight) 1 else -1
            // A name on two lines is narrower than the room it was given.
            val wide = (0 until text.lineCount).maxOf { text.getLineRight(it) - text.getLineLeft(it) }
            val from = (if (isRight) size.width - edge - wide else edge + wide) - side * 6.dp.toPx()
            if (side * (from - to.x) > 8.dp.toPx()) {
                drawLine(line, Offset(from, to.y), Offset(mix(from, to.x, share), to.y), 1.2.dp.toPx())
                if (share == 1f) drawCircle(line, 2.5.dp.toPx(), to)
            }
        }
    }
}

private const val NAME_STEP = 0.25f

/** The widest a name may be before it takes a second line. */
internal const val NAME_WIDTH = 92
