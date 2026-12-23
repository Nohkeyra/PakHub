package com.example.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.Button
import com.example.core.designsystem.HeritageCream
import com.example.core.designsystem.HeritageHero
import com.example.core.designsystem.HeritageInk
import com.example.core.designsystem.HeritageWordmark
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.SkeletonCards
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.flushStart
import com.example.domain.booking.MenuDish
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.ordersToRepeat
import com.example.feature.documents.OrderDocumentCard
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import com.example.ui.theme.WawasanTheme
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/** Steps already reached, out of: received, confirmed, invoiced, on the way, done. Null when the order was stopped. */
fun orderProgress(order: OrderRecord): Int? = when {
    order.status in setOf(OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.CANCEL_REQUESTED) -> null
    order.status == OrderStatus.COMPLETED || order.effectiveDeliveryStage == "delivered" -> 5
    order.effectiveDeliveryStage == "on_the_way" -> 4
    order.hasIssuedInvoice -> 3
    order.status == OrderStatus.APPROVED || order.status == OrderStatus.BILLED -> 2
    else -> 1
}

@Composable
fun CustomerHomeScreen(
    name: String,
    ordersState: LiveDataState<List<OrderRecord>>,
    onBook: () -> Unit,
    onOpenOrder: (OrderRecord) -> Unit,
    onTrack: (OrderRecord) -> Unit,
    onViewOrders: () -> Unit,
    onRetry: () -> Unit,
    menu: List<MenuDish> = emptyList(),
    english: Boolean = false,
    onPickDish: (MenuDish) -> Unit = {},
    onReorder: (OrderRecord) -> Unit = {},
    today: String = CalendarMonth.todayKey(),
) {
    val orders = (ordersState as? LiveDataState.Ready)?.data.orEmpty()
    val upcoming = remember(orders, today) {
        orders.filter { it.eventDateKey >= today && orderProgress(it).let { step -> step != null && step < 5 } }
            .sortedBy { it.eventDateKey }
    }
    val repeat = remember(orders, today) { ordersToRepeat(orders, today) }
    val list = rememberLazyListState()
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("customer_home"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                HeritageHero(scrolled = { if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else 0f }) {
                    HeritageWordmark()
                    Text(greeting(name), style = MaterialTheme.typography.bodyMedium, color = HeritageInk)
                    Spacer(Modifier.height(20.dp))
                    Text(
                        stringResource(R.string.home_book_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = HeritageInk,
                    )
                    Text(
                        stringResource(R.string.home_book_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = HeritageInk,
                    )
                    Button(
                        onClick = onBook,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = HeritageInk, contentColor = HeritageCream),
                        modifier = Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 52.dp).testTag("home_book"),
                    ) { Text(stringResource(R.string.home_book)) }
                }
            }
            item {
                Text(
                    stringResource(R.string.home_upcoming),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            when {
                ordersState is LiveDataState.Loading -> item { SkeletonCards(2) }
                ordersState is LiveDataState.Error -> item {
                    Column {
                        ToolMessage(stringResource(R.string.home_orders_failed), isError = true)
                        TextButton(modifier = Modifier.flushStart(), onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                    }
                }
                upcoming.isEmpty() -> item { ToolMessage(stringResource(R.string.home_no_upcoming)) }
            }
            items(upcoming, key = { it.id }) { order ->
                OrderDocumentCard(order = order, modifier = Modifier.animateItem(), onClick = { onOpenOrder(order) }) {
                    Column(modifier = Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        orderProgress(order)?.let { OrderTracker(it) }
                        if (order.effectiveDeliveryStage == "on_the_way") {
                            BusyButton(stringResource(R.string.tracking_open), onClick = { onTrack(order) })
                        }
                    }
                }
            }
            if (repeat.isNotEmpty()) item(key = "repeat") { RepeatOrders(repeat, onReorder) }
            if (menu.isNotEmpty()) item(key = "dishes") { TemptingDishes(menu, english, onPickDish) }
            if (orders.size > upcoming.size) {
                item { TextButton(modifier = Modifier.flushStart(), onClick = onViewOrders) { Text(stringResource(R.string.home_all_orders)) } }
            }
        }
    }
}

/** One press fills a new booking with an old order; only the date is left to choose. */
@Composable
private fun RepeatOrders(orders: List<OrderRecord>, onReorder: (OrderRecord) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.order_reorder),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        WawasanSurfaceCard(contentPadding = RowCardPadding) {
            orders.forEachIndexed { index, order ->
                if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = stringResource(R.string.order_reorder)) { onReorder(order) }
                        .heightIn(min = 64.dp)
                        .padding(vertical = 8.dp)
                        .testTag("home_repeat_${order.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            order.dishNames.ifBlank { order.displayClientTitle },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            order.displayEventDate + " · " + stringResource(R.string.documents_detail_pax_format, order.quantity),
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                        )
                    }
                    Icon(Icons.Outlined.Replay, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/** "Good morning, Noh" by the clock in Malaysia, with the first name only. */
@Composable
fun greeting(name: String): String {
    val hour = remember { GregorianCalendar(TimeZone.getTimeZone("Asia/Kuala_Lumpur")).get(Calendar.HOUR_OF_DAY) }
    val text = stringResource(
        when (hour) {
            in 0..11 -> R.string.greeting_morning
            in 12..13 -> R.string.greeting_noon
            in 14..18 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        },
    )
    val first = name.trim().substringBefore(' ')
    return if (first.isBlank()) text else "$text, $first"
}

/** The line fills up to the step that was reached; on the way, the line to the last step keeps moving. */
@Composable
fun OrderTracker(reached: Int, modifier: Modifier = Modifier) {
    val steps = listOf(
        R.string.progress_received, R.string.progress_approved, R.string.progress_invoiced,
        R.string.progress_delivery, R.string.progress_done,
    )
    val filled = remember { Animatable(0f) }
    LaunchedEffect(reached) { filled.animateTo(reached.toFloat(), tween(reached * 170, easing = LinearOutSlowInEasing)) }
    val pulse = if (reached == ON_THE_WAY) {
        rememberInfiniteTransition(label = "tracker")
            .animateFloat(0f, 1f, infiniteRepeatable(tween(1_400)), label = "pulse")
    } else {
        null
    }
    val gold = WawasanTheme.colors.accentFill
    val track = WawasanTheme.colors.border
    Row(
        modifier = modifier.fillMaxWidth().drawBehind {
            val slot = size.width / steps.size
            val y = 12.dp.toPx()
            val end = slot * (steps.size - 0.5f)
            val width = 3.dp.toPx()
            drawLine(track, Offset(slot / 2, y), Offset(end, y), width)
            val done = (slot * (filled.value - 0.5f)).coerceIn(slot / 2, end)
            drawLine(gold, Offset(slot / 2, y), Offset(done, y), width)
            pulse?.let {
                val from = slot * (reached - 0.5f) + 12.dp.toPx()
                val dash = 7.dp.toPx()
                clipRect(left = from, right = end - 12.dp.toPx()) {
                    var x = from + dash * 2 * (it.value * 2 % 1f - 1f)
                    while (x < end) {
                        drawLine(gold, Offset(x, y), Offset(x + dash, y), width, StrokeCap.Round)
                        x += dash * 2
                    }
                }
                drawCircle(gold.copy(alpha = 0.5f * (1f - it.value)), (12 + 10 * it.value).dp.toPx(), Offset(slot * (reached - 0.5f), y))
            }
        },
    ) {
        steps.forEachIndexed { index, label ->
            val isDone = filled.value >= index + 0.6f
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val dot by animateColorAsState(if (isDone) gold else track, label = "dot")
                Box(
                    modifier = Modifier.size(24.dp).background(dot, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.animation.AnimatedVisibility(isDone, enter = scaleIn(spring(0.5f)) + fadeIn(), exit = fadeOut()) {
                        Icon(
                            if (reached == ON_THE_WAY && index == ON_THE_WAY - 1) {
                                painterResource(R.drawable.ic_rider)
                            } else {
                                rememberVectorPainter(Icons.Rounded.Check)
                            },
                            contentDescription = null,
                            tint = WawasanTheme.colors.onAccentFill,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (index < reached) MaterialTheme.colorScheme.onBackground else WawasanTheme.colors.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private const val ON_THE_WAY = 4
