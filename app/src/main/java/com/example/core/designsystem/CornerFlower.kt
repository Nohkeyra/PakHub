package com.example.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The batik flower in the lower right corner of a page. It is the last item of the list, so nothing ever lies on it.
 * Its stem stands on the lower edge of the list, which is the navigation bar where there is one: [margin] is the
 * lower content padding of the list. The list needs [FlowerAtFoot], which keeps the flower at the foot of a page that is not full.
 */
fun LazyListScope.cornerFlower(margin: Dp) = item(key = "corner_flower") {
    // Small and faded: it may not draw the eye away from the page.
    Box(Modifier.fillMaxWidth()) { BatikFlower(Modifier.align(Alignment.BottomEnd).offset(y = margin).alpha(0.5f), height = 68.dp) }
}

/** From the top down like [Arrangement.spacedBy], but the last item stands at the foot of the page. */
class FlowerAtFoot(override val spacing: Dp) : Arrangement.Vertical {
    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        var top = 0
        sizes.forEachIndexed { index, size ->
            outPositions[index] = top
            top += size + spacing.roundToPx()
        }
        if (sizes.isNotEmpty()) outPositions[sizes.lastIndex] = maxOf(outPositions[sizes.lastIndex], totalSize - sizes.last())
    }
}
