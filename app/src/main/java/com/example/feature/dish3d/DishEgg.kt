package com.example.feature.dish3d

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.feature.dish3d.DishMotion.Companion.burst
import com.example.feature.dish3d.DishMotion.Companion.mix
import com.example.feature.dish3d.DishMotion.Companion.smooth
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A fried egg is not taken apart: a raw egg appears above it, cracks and opens, and floats there until the
 * dish is closed. The same pictures, places and timing as Wawasan Hub (dishScene.ts).
 * Places are in dots of the picture on the menu, which is [DishPieces.PICTURE] wide.
 */
internal object DishEgg {
    const val SHEET = "dishes/egg/telur_mata_sapi.webp"

    /** From the tap to the cracked egg at rest. */
    const val OPEN_MS = 1_650

    fun isFor(image: String?) = image?.substringAfterLast('/')?.substringBeforeLast('.') == "telur_mata_sapi"

    /** Art on the sheet, its size, and its centre in the closed and the cracked egg. */
    class Part(
        val cut: DishPieces.Cut, val width: Float, val height: Float,
        val closedX: Float, val closedY: Float, val openX: Float, val openY: Float,
        /** How far a half leans while the shell is still closed, in radians. */
        val turn: Float = 0f,
    )

    val whole = DishPieces.Cut(4, 389, 392, 292)
    val cracked = DishPieces.Cut(404, 389, 392, 292)
    const val WIDTH = 217.9f
    const val HEIGHT = 163.2f
    const val X = 256f
    const val Y = 20f

    val halves = listOf(
        Part(DishPieces.Cut(4, 4, 281, 297), 156.5f, 165.4f, 225.3f, 20f, 168.2f, -49.6f, 0.3f),
        Part(DishPieces.Cut(293, 4, 272, 298), 151.1f, 165.8f, 289.4f, 20f, 346.5f, -47.5f, -0.3f),
    )
    val yolk = Part(DishPieces.Cut(573, 4, 225, 377), 124.9f, 209.7f, 256f, 20f, 257.3f, 87.5f)
}

/** Leaves gently and arrives gently. */
private fun glide(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * t * (t * (t * 6 - 15) + 10)
}

/**
 * Drawn over the whole card, over the plate the card already shows. [centre] is the middle of that plate and
 * [picture] its width, both in pixels. It takes no touches: those are for the card below it.
 */
@Composable
internal fun DishEggScene(apart: DishApart, centre: () -> Offset, picture: Float, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val sheet by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching { assets.open(DishEgg.SHEET).use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
        }
        if (value == null) apart.giveUp()
    }
    LaunchedEffect(sheet) { if (sheet != null) apart.isReady = true }
    Canvas(modifier.fillMaxSize().clearAndSetSemantics { testTag = "dish_egg" }) {
        val art = sheet ?: return@Canvas
        val now = apart.open * DishEgg.OPEN_MS / 1000f
        if (now <= 0f) return@Canvas
        drawEgg(art, centre(), picture / DishPieces.PICTURE, now)
    }
}

/** [unit] is one dot of the picture on the menu, in pixels; [now] is seconds since the tap. */
private fun DrawScope.drawEgg(art: ImageBitmap, centre: Offset, unit: Float, now: Float) {
    fun at(x: Float, y: Float) = Offset(
        centre.x + (x - DishPieces.PICTURE / 2) * unit, centre.y + (y - DishPieces.PICTURE / 2) * unit,
    )

    fun part(cut: DishPieces.Cut, middle: Offset, width: Float, height: Float, alpha: Float, turn: Float = 0f, share: Float = 1f) {
        if (alpha <= 0.004f || width <= 0f || height <= 0f) return
        val shown = (cut.height * share).toInt()
        withTransform({
            translate(middle.x, middle.y)
            if (turn != 0f) rotate(turn * 180f / PI.toFloat(), Offset.Zero)
            scale(width * unit / cut.width, height * unit / cut.height, Offset.Zero)
            translate(-cut.width / 2f, -cut.height / 2f)
        }) {
            drawImage(
                art, IntOffset(cut.x, cut.y), IntSize(cut.width, shown), IntOffset.Zero, IntSize(cut.width, shown),
                alpha = alpha.coerceAtMost(1f), filterQuality = FilterQuality.High,
            )
        }
    }

    // Faint and high on the white, so it never dirties the fried yolk.
    val under = at(DishEgg.X, DishPieces.PICTURE * 0.3f)
    val radius = DishEgg.WIDTH * 0.42f * unit
    withTransform({ scale(1f, 0.31f, under) }) {
        drawCircle(
            Brush.radialGradient(listOf(Color.Black, Color.Transparent), center = under, radius = radius),
            radius, under, alpha = 0.16f * smooth(now / 0.5f),
        )
    }

    // The halves fly apart and settle; the yolk falls with a little weight and stretches on the way.
    val split = burst((now - 0.7f) / 0.55f)
    val halves = smooth((now - 0.69f) / 0.06f)
    for (half in DishEgg.halves) {
        part(
            half.cut, at(mix(half.closedX, half.openX, split), mix(half.closedY, half.openY, split)),
            half.width, half.height, halves, half.turn * (1 - split),
        )
    }

    val yolk = DishEgg.yolk
    val fall = ((now - 0.74f) / 0.45f).coerceIn(0f, 1f)
    val drop = fall * fall
    val settle = ((now - 1.19f) / 0.2f).coerceIn(0f, 1f)
    val bounce = sin(settle * PI.toFloat()) * -7f
    val grown = mix(0.6f, 1f, glide(fall))
    val stretch = 1 + 0.12f * sin(PI.toFloat() * fall)
    // The white below the yolk runs down after it.
    val run = mix(0.7f, 1f, glide((now - 1.05f) / 0.6f))
    val wide = yolk.width * grown
    val tall = yolk.height * grown * stretch
    val top = mix(yolk.closedY, yolk.openY, drop) + bounce - tall / 2
    // Only the upper `run` of the art is drawn, hanging from the same top edge.
    val middle = at(mix(yolk.closedX, yolk.openX, drop), top + tall / 2)
    val alpha = smooth((now - 0.72f) / 0.08f)
    part(yolk.cut, middle, wide, tall, alpha, share = run)

    // The closed egg: it comes up from the fried one, shakes, shows its crack and gives way to the halves.
    val rise = glide(now / 0.4f)
    val closed = smooth(now / 0.18f) * (1 - smooth((now - 0.7f) / 0.08f))
    val shake = if (now > 0.4f && now < 0.68f) sin((now - 0.4f) / 0.28f * PI.toFloat() * 4) * 0.08f else 0f
    val size = mix(0.7f, 1f, rise)
    val lifted = at(DishEgg.X, DishEgg.Y + (1 - rise) * 110f)
    part(DishEgg.whole, lifted, DishEgg.WIDTH * size, DishEgg.HEIGHT * size, closed, shake)
    part(DishEgg.cracked, lifted, DishEgg.WIDTH * size, DishEgg.HEIGHT * size, closed * smooth((now - 0.52f) / 0.06f), shake)
}
