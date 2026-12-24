package com.example.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WawasanTheme

// Light marks one thing that is happening now. On a whole list it would mark nothing.

private const val TAIL_PIECES = 24

/** A light that runs around the edge of the one card that is under way. */
@Composable
fun Modifier.travellingLight(shape: Shape): Modifier {
    val colour = WawasanTheme.colors.accentFill
    val place = rememberInfiniteTransition(label = "light").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(WawasanMotion.AMBIENT, easing = LinearEasing), RepeatMode.Restart),
        label = "place",
    )
    return drawWithCache {
        val edge = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        val measure = PathMeasure().apply { setPath(edge, true) }
        val length = measure.length
        val piece = length * 0.28f / TAIL_PIECES
        val part = Path()
        val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Butt)
        onDrawWithContent {
            drawContent()
            // The edge keeps its colour when the phone has animations switched off.
            drawPath(edge, colour.copy(alpha = 0.35f), style = stroke)
            val head = place.value * length
            repeat(TAIL_PIECES) { index ->
                val start = (head - piece * (index + 1) + length) % length
                part.reset()
                measure.getSegment(start, minOf(start + piece, length), part)
                if (start + piece > length) measure.getSegment(0f, start + piece - length, part)
                drawPath(part, colour.copy(alpha = 1f - index / TAIL_PIECES.toFloat()), style = stroke)
            }
        }
    }
}

/** One sweep of light over finished work. It touches only what is drawn, so it also works on letters. */
@Composable
fun Modifier.gleam(isPlaying: Boolean, delayMillis: Int = 0): Modifier {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shine = if (isDark) Color.White.copy(alpha = 0.55f) else WawasanTheme.colors.accentFill.copy(alpha = 0.5f)
    val place = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            place.snapTo(0f)
            place.animateTo(1f, tween(WawasanMotion.GRAND, delayMillis, WawasanMotion.Emphasized))
        }
    }
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        if (place.value > 0f && place.value < 1f) {
            val band = maxOf(size.width * 0.3f, size.height)
            val start = -band + (size.width + 2 * band) * place.value
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, shine, Color.Transparent),
                    Offset(start - band / 2, 0f),
                    Offset(start + band / 2, band / 3),
                ),
                blendMode = BlendMode.SrcAtop,
            )
        }
    }
}

/** Two rings that open once around a round mark of success. */
@Composable
fun Modifier.openingRings(): Modifier {
    val colour = WawasanTheme.colors.accentFill
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(WawasanMotion.GRAND, delayMillis = WawasanMotion.QUICK, easing = WawasanMotion.Emphasized)) }
    return drawBehind {
        listOf(0f, 0.25f).forEach { wait ->
            val open = ((progress.value - wait) / (1f - wait)).coerceIn(0f, 1f)
            if (open > 0f && open < 1f) {
                drawCircle(colour.copy(alpha = 0.6f * (1f - open)), size.minDimension / 2 + 36.dp.toPx() * open, style = Stroke(2.dp.toPx()))
            }
        }
    }
}

/** The shadow of a plate that stands out of its card. */
fun Modifier.plateShadow(strength: Float = 0.42f): Modifier = drawBehind {
    val wide = size.width * 0.5f
    // Drawn as a circle and pressed flat, so its edge fades evenly.
    scale(scaleX = 1f, scaleY = 0.34f, pivot = Offset(size.width / 2, size.height * 0.84f)) {
        val middle = Offset(size.width / 2, size.height * 0.84f)
        drawCircle(
            Brush.radialGradient(
                0f to Color.Black.copy(alpha = strength),
                0.55f to Color.Black.copy(alpha = strength * 0.6f),
                1f to Color.Transparent,
                center = middle,
                radius = wide,
            ),
            wide,
            middle,
        )
    }
}
