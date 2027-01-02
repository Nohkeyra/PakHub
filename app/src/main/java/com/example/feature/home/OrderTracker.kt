package com.example.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.WawasanMotion
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.isRemovedByRestaurant
import com.example.ui.theme.WawasanTheme

private const val ON_THE_WAY = 4
private val STEPS = listOf(
    R.string.progress_received, R.string.progress_approved, R.string.progress_invoiced,
    R.string.progress_delivery, R.string.progress_done,
)
private val RIDER = 32.dp
private val GAP = 4.dp

/** Steps already reached, out of: received, confirmed, invoiced, on the way, done. Null when the order was stopped. */
fun orderProgress(order: OrderRecord): Int? = when {
    order.status in setOf(OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.CANCEL_REQUESTED) || order.isRemovedByRestaurant -> null
    order.status == OrderStatus.COMPLETED || order.effectiveDeliveryStage == "delivered" -> 5
    order.effectiveDeliveryStage == "on_the_way" -> 4
    order.hasIssuedInvoice -> 3
    order.status == OrderStatus.APPROVED || order.status == OrderStatus.BILLED -> 2
    else -> 1
}

@Composable
fun progressText(reached: Int): String = stringResource(STEPS[reached - 1])

/**
 * The bar fills up to the step that was reached. On the way, the rider stands on the piece of the
 * road that is behind them ([ridden], from 0 to 1) and the light keeps running ahead of them.
 */
@Composable
fun OrderTracker(reached: Int, modifier: Modifier = Modifier, ridden: Float = 0.5f) {
    val isRiding = reached == ON_THE_WAY
    val goal = if (isRiding) reached - 1 + ridden.coerceIn(0f, 1f) else reached.toFloat()
    val filled = remember { Animatable(0f) }
    LaunchedEffect(goal) { filled.animateTo(goal, tween(WawasanMotion.GRAND, easing = LinearOutSlowInEasing)) }
    val run = if (isRiding) {
        rememberInfiniteTransition(label = "tracker").animateFloat(0f, 1f, infiniteRepeatable(tween(WawasanMotion.LOOP)), label = "run")
    } else {
        null
    }
    val gold = WawasanTheme.colors.accentFill
    val track = WawasanTheme.colors.surfaceElevated
    val label = progressText(reached)
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().height(if (isRiding) RIDER else 8.dp).clearAndSetSemantics { contentDescription = label },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.fillMaxWidth().height(8.dp).drawBehind {
                repeat(STEPS.size) { index ->
                    piece(index, 0f, 1f, track)
                    piece(index, 0f, filled.value - index, gold)
                }
                run?.let {
                    val from = filled.value - (ON_THE_WAY - 1)
                    val head = from + (1f - from) * it.value
                    piece(ON_THE_WAY - 1, from, head, gold.copy(alpha = 0.45f * (1f - it.value)))
                }
            },
        )
        if (isRiding) {
            val width = maxWidth
            Box(
                modifier = Modifier
                    .offset { IntOffset(((width - RIDER) * (filled.value / STEPS.size)).roundToPx(), 0) }
                    .size(RIDER)
                    .background(gold, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_rider), contentDescription = null,
                    tint = WawasanTheme.colors.onAccentFill, modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

/** The part of one step between [from] and [to], both from 0 to 1. */
private fun DrawScope.piece(index: Int, from: Float, to: Float, color: Color) {
    val start = from.coerceIn(0f, 1f)
    val end = to.coerceIn(0f, 1f)
    if (end <= start) return
    val gap = GAP.toPx()
    val width = (size.width - gap * (STEPS.size - 1)) / STEPS.size
    val left = index * (width + gap)
    drawRoundRect(color, Offset(left + width * start, 0f), Size(width * (end - start), size.height), CornerRadius(size.height / 2))
}
