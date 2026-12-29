package com.example.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FigureSize
import com.example.ui.theme.figure

/** Ink on the golden panel, the same in both themes. */
val HeritageInk = Color(0xFF211A19)
val HeritageCream = Color(0xFFFFF8EC)
internal val GoldTop = Color(0xFFFFB843)
internal val GoldBottom = Color(0xFFEE8E1C)

/** The far corner of the golden panel at night, like embers. Not for buttons or states: there red means danger. */
internal val GoldEmber = Color(0xFFE85A22)
private val Engraving = Color(0xFF4A2200)

/**
 * The golden panel for the one thing that counts on a page, engraved with the restaurant's own Jawi
 * calligraphy. Ornament belongs here and in [BatikClothFoot], never behind lists or figures.
 * One gleam crosses it the first time it appears.
 */
@Composable
fun GoldPanel(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    contentPadding: PaddingValues = PaddingValues(24.dp),
    scrolled: () -> Float = { 0f },
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var hasGleamed by rememberSaveable { mutableStateOf(false) }
    val gleam = remember { Animatable(if (hasGleamed) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!hasGleamed) {
            gleam.animateTo(1f, tween(WawasanMotion.LOOP, delayMillis = WawasanMotion.STANDARD))
            hasGleamed = true
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(if (isDark) listOf(GoldTop, GoldBottom, GoldEmber) else listOf(GoldTop, GoldBottom)))
            .drawWithContent {
                drawContent()
                if (gleam.value > 0f && gleam.value < 1f) {
                    val band = size.width * 0.35f
                    val x = -band + gleam.value * (size.width + 2 * band)
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent),
                            Offset(x - band, 0f),
                            Offset(x + band * 0.4f, size.height),
                        ),
                    )
                }
            },
    ) {
        Image(
            painter = painterResource(R.drawable.jawi_calligraphy),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.CenterEnd,
            colorFilter = ColorFilter.tint(Engraving),
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    alpha = 0.13f
                    scaleX = 1.12f
                    scaleY = 1.12f
                    translationY = scrolled() * 0.3f
                },
        )
        Column(modifier = Modifier.fillMaxWidth().padding(contentPadding), content = content)
    }
}

/**
 * The restaurant's batik cloth as a header, with its title on the shaded side.
 * The same shape as [GoldPanel]. The dark theme wears the navy cloth, the light theme the white one.
 */
@Composable
fun BatikClothHeader(title: String, modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val ground = if (isDark) HeritageInk else HeritageCream
    Box(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(ground),
        contentAlignment = Alignment.BottomStart,
    ) {
        Image(
            painter = painterResource(if (isDark) R.drawable.batik_cloth else R.drawable.batik_cloth_light),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier.matchParentSize().background(
                Brush.horizontalGradient(0f to ground.copy(alpha = 0.92f), 0.55f to ground.copy(alpha = 0.8f), 0.95f to ground.copy(alpha = 0f)),
            ),
        )
        Text(
            title,
            style = MaterialTheme.typography.headlineLarge,
            color = if (isDark) HeritageCream else HeritageInk,
            modifier = Modifier.heightIn(min = 88.dp).wrapContentHeight(Alignment.Bottom)
                // Clear of the light switch in the corner.
                .padding(start = 20.dp, end = 72.dp, top = 16.dp, bottom = 16.dp).semantics { heading() },
        )
        ThemeSwitch(Modifier.align(Alignment.TopEnd).padding(12.dp))
    }
}

/** Batik cloth that rises from the foot of a screen and melts into its background. Buttons on it need a solid fill. */
@Composable
fun BatikClothFoot(modifier: Modifier = Modifier) {
    val ground = MaterialTheme.colorScheme.background
    val isDark = ground.luminance() < 0.5f
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(WawasanMotion.GRAND, easing = WawasanMotion.Emphasized)) }
    Image(
        painter = painterResource(if (isDark) R.drawable.batik_cloth else R.drawable.batik_cloth_light_tall),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alignment = Alignment.BottomCenter,
        modifier = modifier.fillMaxWidth().graphicsLayer { alpha = rise.value }.drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(0f to ground, 0.3f to ground.copy(alpha = 0.7f), 0.7f to ground.copy(alpha = 0.1f), 1f to ground.copy(alpha = 0.1f)))
        },
    )
}

/**
 * The cloth at the foot of the first screen. It thins out instead of being painted over, so the wall stays behind it.
 * In light mode it is calmer, most of all behind the buttons, and is cut and mirrored so the red flag is not on it.
 */
@Composable
fun WelcomeClothFoot(modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(WawasanMotion.GRAND, easing = WawasanMotion.Emphasized)) }
    // Height to how much of the cloth shows there.
    val shows = if (isDark) {
        arrayOf(0f to 0f, 0.3f to 0.3f, 0.7f to 0.9f, 1f to 0.9f)
    } else {
        arrayOf(0f to 0f, 0.15f to 0.15f, 0.3f to 0.29f, 0.45f to 0.4f, 0.6f to 0.39f, 0.72f to 0.34f, 0.85f to 0.43f, 1f to 0.62f)
    }.map { (at, alpha) -> at to Color.Black.copy(alpha = alpha) }.toTypedArray()
    Image(
        painter = painterResource(if (isDark) R.drawable.batik_cloth else R.drawable.welcome_batik_day),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alignment = Alignment.BottomCenter,
        modifier = modifier.fillMaxWidth()
            .graphicsLayer {
                alpha = rise.value
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(*shows), blendMode = BlendMode.DstIn)
            },
    )
}

/** One figure on a [GoldPanel] that is read before anything else, with what it counts. */
@Composable
fun BigFigure(number: Int, unit: String) = Column {
    RollingText(number.toString(), figure(FigureSize.HERO), HeritageInk)
    Text(unit, style = MaterialTheme.typography.titleSmall, color = HeritageInk)
}
