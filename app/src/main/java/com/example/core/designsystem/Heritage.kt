package com.example.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.UncialAntiquaFontFamily

/** Ink on the golden panel, the same in both themes. */
val HeritageInk = Color(0xFF211A19)
val HeritageCream = Color(0xFFFFF8EC)
private val GoldTop = Color(0xFFFFB843)
private val GoldBottom = Color(0xFFEE8E1C)
private val Engraving = Color(0xFF4A2200)

/**
 * The golden panel that opens a home screen, engraved with the restaurant's own Jawi
 * calligraphy. Ornament belongs here and in [BatikBand], never behind lists or figures.
 * One gleam crosses it the first time it appears.
 */
@Composable
fun HeritageHero(
    modifier: Modifier = Modifier,
    scrolled: () -> Float = { 0f },
    content: @Composable ColumnScope.() -> Unit,
) {
    var hasGleamed by rememberSaveable { mutableStateOf(false) }
    val gleam = remember { Animatable(if (hasGleamed) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!hasGleamed) {
            gleam.animateTo(1f, tween(1_500, delayMillis = 350))
            hasGleamed = true
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(GoldTop, GoldBottom)))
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
                    alpha = 0.34f
                    scaleX = 1.12f
                    scaleY = 1.12f
                    translationY = scrolled() * 0.3f
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    // The writing stays faint on the side where the text is read.
                    drawRect(
                        Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.2f), 0.75f to Color.Black),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

@Composable
fun HeritageWordmark() {
    Text(
        stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = UncialAntiquaFontFamily),
        color = HeritageInk,
        maxLines = 1,
    )
}

/** The hibiscus batik. It opens from the flower outward once. */
@Composable
fun BatikBand(modifier: Modifier = Modifier, delayMillis: Int = 0) {
    var hasOpened by rememberSaveable { mutableStateOf(false) }
    val opening = remember { Animatable(if (hasOpened) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!hasOpened) {
            opening.animateTo(1f, tween(WawasanMotion.GRAND, delayMillis, WawasanMotion.Emphasized))
            hasOpened = true
        }
    }
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.batik_hibiscus),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = opening.value
                    val scale = 0.9f + 0.1f * opening.value
                    scaleX = scale
                    scaleY = scale
                }
                .drawWithContent {
                    val half = size.width / 2 * opening.value
                    clipRect(left = size.width / 2 - half, right = size.width / 2 + half) { this@drawWithContent.drawContent() }
                },
        )
    }
}

/**
 * The restaurant's batik cloth as a header, with its title on the shaded side.
 * The same shape as [HeritageHero]. The dark theme wears the navy cloth, the light theme the white one.
 */
@Composable
fun BatikClothHeader(title: String, modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val ground = if (isDark) HeritageInk else HeritageCream
    Box(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(ground),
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
            modifier = Modifier.heightIn(min = 116.dp).wrapContentHeight(Alignment.Bottom).padding(20.dp).semantics { heading() },
        )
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

/** The six-petal flower on its stem. Its stem runs off the end of a header, or stands alone above an empty list. */
@Composable
fun BatikFlower(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.batik_flower), contentDescription = null, modifier = modifier.size(110.dp, 62.dp))
}
