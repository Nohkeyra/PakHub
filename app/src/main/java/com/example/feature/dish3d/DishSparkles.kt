package com.example.feature.dish3d

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.feature.dish3d.DishMotion.Companion.mix
import com.example.feature.dish3d.DishMotion.Companion.smooth
import com.example.ui.theme.WawasanTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Soft warm studio spotlight centered on the dish as it opens. */
@Composable
internal fun DishStageGlow(
    frame: DishFrame,
    open: () -> Float,
    isDark: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val highlight = MaterialTheme.colorScheme.primaryContainer
    val edge = WawasanTheme.colors.accentFill
    Canvas(modifier.fillMaxSize()) {
        val progress = smooth(open() / 0.55f)
        if (progress <= 0.01f) return@Canvas
        val centerY = mix(frame.plateY, frame.openY - 115f * frame.unit, progress)
        val radius = maxOf(frame.picture * 1.45f, 220f * frame.unit)
        val warmCore = if (isDark) accent.copy(alpha = 0.22f * progress) else highlight.copy(alpha = 0.42f * progress)
        val warmMid = if (isDark) edge.copy(alpha = 0.08f * progress) else accent.copy(alpha = 0.14f * progress)
        drawCircle(
            brush = Brush.radialGradient(
                0f to warmCore,
                0.48f to warmMid,
                1f to Color.Transparent,
                center = Offset(frame.plateX, centerY),
                radius = radius,
            ),
            radius = radius,
            center = Offset(frame.plateX, centerY),
        )
    }
}

/**
 * Finite golden stardust burst and (for bowl/soup dishes) warm steam wisps triggered when a dish
 * opens or closes. Finishes cleanly so resting screens and Compose UI tests stay completely idle.
 */
@Composable
internal fun DishSparkles(
    seed: String,
    frame: DishFrame,
    isBowl: Boolean,
    open: () -> Float,
    isWanted: Boolean,
    instant: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    if (instant) return
    val specs = remember(seed) {
        val rng = Random(seed.hashCode())
        List(SPARKLE_COUNT) {
            SparkleSpec(
                angle = rng.nextFloat() * 2f - 1f,
                baseRadius = 0.18f + rng.nextFloat() * 0.88f,
                heightFrac = 0.10f + rng.nextFloat() * 0.88f,
                riseFrac = 0.25f + rng.nextFloat() * 0.45f,
                phase = rng.nextFloat(),
                size = 2.0f + rng.nextFloat() * 4.4f,
                isStar = rng.nextFloat() > 0.46f,
                twinkleSpeed = 2.4f + rng.nextFloat() * 3.6f,
                sway = 6f + rng.nextFloat() * 14f,
            )
        }
    }
    val steamSpecs = remember(seed, isBowl) {
        if (!isBowl) emptyList() else {
            val rng = Random(seed.hashCode() xor 0x5A17)
            List(STEAM_COUNT) { index ->
                SteamSpec(
                    xFrac = -0.34f + index * (0.68f / (STEAM_COUNT - 1)) + (rng.nextFloat() - 0.5f) * 0.08f,
                    phase = rng.nextFloat(),
                    amplitude = 8f + rng.nextFloat() * 10f,
                    strokeWidth = 6f + rng.nextFloat() * 8f,
                )
            }
        }
    }

    // Finite burst timeline (0 -> 1 over BURST_MS) on open/close changes: zero idle CPU or test hangs.
    val burst = remember(seed) { Animatable(0f) }
    val wasWanted = remember(seed) { BooleanArray(1) { isWanted } }

    LaunchedEffect(isWanted) {
        if (wasWanted[0] != isWanted) {
            wasWanted[0] = isWanted
            burst.snapTo(0f)
            burst.animateTo(1f, tween(BURST_DURATION_MS, easing = LinearEasing))
        }
    }

    val goldGlow = MaterialTheme.colorScheme.primary
    val goldCore = lerp(goldGlow, MaterialTheme.colorScheme.onPrimary, if (isDark) 0.55f else 0.35f)
    val steamColor = if (isDark) {
        lerp(MaterialTheme.colorScheme.onBackground, goldGlow, 0.14f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Canvas(modifier.fillMaxSize()) {
        val openProgress = open()
        val burstProgress = burst.value
        val isBurstActive = burstProgress > 0f && burstProgress < 1f
        val restingAlpha = smooth(openProgress / 0.3f) * 0.55f
        val burstFade = if (isBurstActive) sin(burstProgress * PI.toFloat()).coerceIn(0f, 1f) else 0f
        val visibility = maxOf(restingAlpha, burstFade)
        if (visibility <= 0.01f) return@Canvas

        val t = burstProgress * (BURST_DURATION_MS / 1000f)
        val plateY = mix(frame.plateY, frame.openY, smooth(openProgress / 0.6f))
        val spreadX = maxOf(frame.picture * 0.68f, 128f * frame.unit)
        val topReach = 370f * frame.unit

        // Menu-aware rising steam wisps exclusively for bowl dishes (soups/curries/noodles).
        if (steamSpecs.isNotEmpty() && openProgress > 0.08f) {
            val steamAlphaBase = (if (isDark) 0.11f else 0.22f) * smooth((openProgress - 0.08f) / 0.3f) *
                (0.55f + 0.45f * burstFade)
            for (wisp in steamSpecs) {
                val life = (burstProgress * 0.85f + wisp.phase) % 1f
                val env = (0.35f + 0.65f * sin(life * PI.toFloat()).coerceIn(0f, 1f))
                val baseX = frame.plateX + wisp.xFrac * frame.picture * 0.85f
                val startY = plateY - 12f * frame.unit - life * 62f * frame.unit
                val riseH = (82f + life * 68f) * frame.unit
                val wave1 = sin(t * 2.2f + wisp.phase * 6.28f) * wisp.amplitude * frame.unit
                val wave2 = cos(t * 1.7f + wisp.phase * 4.5f) * wisp.amplitude * frame.unit
                val path = Path().apply {
                    moveTo(baseX, startY)
                    cubicTo(
                        baseX + wave1, startY - riseH * 0.35f,
                        baseX - wave2, startY - riseH * 0.72f,
                        baseX + wave1 * 0.5f, startY - riseH,
                    )
                }
                drawPath(
                    path = path,
                    color = steamColor.copy(alpha = steamAlphaBase * env),
                    style = Stroke(width = wisp.strokeWidth * frame.unit, cap = StrokeCap.Round),
                )
            }
        }

        // Golden floating stardust particles.
        for (spec in specs) {
            val twinkle = 0.55f + 0.45f * (0.5f + 0.5f * sin(t * spec.twinkleSpeed + spec.phase * 19f))
            val alpha = visibility * twinkle * (0.45f + 0.55f * burstFade)
            if (alpha < 0.03f) continue

            val driftX = sin(t * 1.2f + spec.phase * 12f) * spec.sway * frame.unit
            val lift = burstProgress * spec.riseFrac * topReach * 0.55f
            val px = frame.plateX + spec.angle * spreadX * spec.baseRadius + driftX
            val py = plateY - (spec.heightFrac * topReach * 0.78f + lift)
            val r = spec.size * frame.unit * (0.85f + 0.32f * burstFade)

            drawCircle(
                color = goldGlow.copy(alpha = alpha * 0.28f),
                radius = r * 2.1f,
                center = Offset(px, py),
            )
            if (spec.isStar) {
                drawSparkleStar(Offset(px, py), r * 1.35f, goldCore.copy(alpha = alpha * 0.95f))
            } else {
                drawCircle(
                    color = goldCore.copy(alpha = alpha * 0.92f),
                    radius = r * 0.72f,
                    center = Offset(px, py),
                )
            }
        }
    }
}

private fun DrawScope.drawSparkleStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.24f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}

private const val SPARKLE_COUNT = 28
private const val STEAM_COUNT = 4
private const val BURST_DURATION_MS = 2_200

private data class SparkleSpec(
    val angle: Float,
    val baseRadius: Float,
    val heightFrac: Float,
    val riseFrac: Float,
    val phase: Float,
    val size: Float,
    val isStar: Boolean,
    val twinkleSpeed: Float,
    val sway: Float,
)

private data class SteamSpec(
    val xFrac: Float,
    val phase: Float,
    val amplitude: Float,
    val strokeWidth: Float,
)
