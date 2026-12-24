package com.example.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WawasanTheme

/**
 * One set of timings for the whole app. Every animation here stops by itself when the phone
 * has animations switched off, because Compose follows that system setting.
 */
object WawasanMotion {
    val Emphasized = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    const val QUICK = 160
    const val STANDARD = 300
    const val GRAND = 900
}

/** Sections settle into place one after another, only the first time a screen opens. */
@Composable
fun Modifier.riseIn(order: Int): Modifier {
    var hasRisen by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (hasRisen) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!hasRisen) {
            progress.animateTo(1f, tween(420, delayMillis = order * 60, easing = WawasanMotion.Emphasized))
            hasRisen = true
        }
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 24.dp.toPx()
    }
}

/** The surface gives way a little under the finger. */
@Composable
fun Modifier.pressScale(source: InteractionSource): Modifier {
    val isPressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) 0.975f else 1f, spring(dampingRatio = 0.6f), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** A number that rolls to its new value, so a change in a total or a count is noticed. */
@Composable
fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        transitionSpec = {
            (slideInVertically(tween(WawasanMotion.STANDARD)) { it / 2 } + fadeIn(tween(WawasanMotion.STANDARD)))
                .togetherWith(
                    slideOutVertically(tween(WawasanMotion.QUICK)) { -it / 2 } + fadeOut(tween(WawasanMotion.QUICK)),
                )
                .using(SizeTransform(clip = false))
        },
        label = "rolling",
    ) { shown -> Text(shown, style = style, color = color, maxLines = 1) }
}

/** Grey shapes in the form of the coming cards, instead of an empty screen with a spinner. */
@Composable
fun SkeletonCards(count: Int, modifier: Modifier = Modifier) {
    val shift by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1_300, easing = LinearEasing), RepeatMode.Restart),
        label = "shift",
    )
    val base = WawasanTheme.colors.surfaceElevated
    val shine = WawasanTheme.colors.border
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(count) {
            WawasanSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(0.35f, 0.8f, 0.55f).forEach { width ->
                        Box(
                            Modifier.fillMaxWidth(width).height(16.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                .drawBehind {
                                    val start = shift * size.width
                                    drawRect(
                                        Brush.linearGradient(
                                            listOf(base, shine, base),
                                            Offset(start, 0f),
                                            Offset(start + size.width, 0f),
                                        ),
                                    )
                                },
                        )
                    }
                }
            }
        }
    }
}
