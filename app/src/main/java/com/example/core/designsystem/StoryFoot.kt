package com.example.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

/**
 * The work of the restaurant from one edge of the page to the other: the order comes in, the boxes are packed, the
 * rider brings them. It is the last item of the list, so nothing ever lies on it, and it stands on the lower edge of the
 * list, which is the navigation bar where there is one. [margin] is the lower content padding of the list, which needs
 * [LastAtFoot] and 20 dp at its sides.
 */
fun LazyListScope.storyFoot(margin: Dp) = item(key = "story_foot") {
    val ink = MaterialTheme.colorScheme.primary
    Image(
        painterResource(R.drawable.story_strip),
        contentDescription = null,
        colorFilter = ColorFilter.tint(ink),
        // Faded: it may not draw the eye away from the page.
        modifier = Modifier.bleed(20.dp).offset(y = margin).alpha(0.5f).fillMaxWidth().drawBehind {
            val line = 1.dp.toPx()
            drawLine(ink, Offset(0f, size.height - line / 2), Offset(size.width, size.height - line / 2), line)
        }.aspectRatio(1648f / 264f),
    )
}

/** From the top down like [Arrangement.spacedBy], but the last item stands at the foot of the page. */
class LastAtFoot(override val spacing: Dp) : Arrangement.Vertical {
    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        var top = 0
        sizes.forEachIndexed { index, size ->
            outPositions[index] = top
            top += size + spacing.roundToPx()
        }
        if (sizes.isNotEmpty()) outPositions[sizes.lastIndex] = maxOf(outPositions[sizes.lastIndex], totalSize - sizes.last())
    }
}
