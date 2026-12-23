package com.example.core.designsystem

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize

/** Keeps a drawing of a list in [layer], for a bar of frosted glass above it. */
fun Modifier.seenThrough(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/**
 * Frosted glass over [behind], which starts at the same left edge and [top] pixels above the bar.
 * Android 11 and older cannot blur, so the glass is solid there.
 */
@Composable
fun Modifier.frostedGlass(behind: GraphicsLayer, ground: Color, edge: Color, top: () -> Int, strength: () -> Float): Modifier {
    val glass = rememberGraphicsLayer()
    return drawBehind {
        val amount = strength()
        if (amount == 0f) return@drawBehind
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val radius = 18.dp.toPx() * amount
            glass.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            glass.record(size = size.toIntSize()) {
                drawRect(ground)
                translate(top = -top().toFloat()) { drawLayer(behind) }
            }
            clipRect { drawLayer(glass) }
            drawRect(ground.copy(alpha = 0.6f * amount))
        } else {
            drawRect(ground.copy(alpha = amount))
        }
        val line = 1.dp.toPx()
        drawRect(edge.copy(alpha = edge.alpha * amount), topLeft = Offset(0f, size.height - line), size = size.copy(height = line))
    }
}
