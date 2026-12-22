package com.example.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.WawasanBrandEmblem
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.WawasanWordmark
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.feature.documents.OrderDocumentCard
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import com.example.ui.theme.WawasanTheme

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
    today: String = CalendarMonth.todayKey(),
) {
    val orders = (ordersState as? LiveDataState.Ready)?.data.orEmpty()
    val upcoming = remember(orders, today) {
        orders.filter { it.eventDateKey >= today && orderProgress(it).let { step -> step != null && step < 5 } }
            .sortedBy { it.eventDateKey }
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("customer_home"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WawasanBrandEmblem(size = 56.dp)
                    WawasanWordmark(subtitle = stringResource(R.string.home_greeting, name))
                }
            }
            item {
                WawasanSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            stringResource(R.string.home_book_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ToolMessage(stringResource(R.string.home_book_body))
                        BusyButton(stringResource(R.string.home_book), onClick = onBook, modifier = Modifier.testTag("home_book"))
                    }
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
                ordersState is LiveDataState.Loading -> item { CircularProgressIndicator() }
                ordersState is LiveDataState.Error -> item {
                    Column {
                        ToolMessage(stringResource(R.string.home_orders_failed, ordersState.detail), isError = true)
                        TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                    }
                }
                upcoming.isEmpty() -> item { ToolMessage(stringResource(R.string.home_no_upcoming)) }
            }
            items(upcoming, key = { it.id }) { order ->
                OrderDocumentCard(order = order, onClick = { onOpenOrder(order) }) {
                    Column(modifier = Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        orderProgress(order)?.let { OrderTracker(it) }
                        if (order.effectiveDeliveryStage == "on_the_way") {
                            BusyButton(stringResource(R.string.tracking_open), onClick = { onTrack(order) })
                        }
                    }
                }
            }
            if (orders.size > upcoming.size) {
                item { TextButton(onClick = onViewOrders) { Text(stringResource(R.string.home_all_orders)) } }
            }
        }
    }
}

@Composable
fun OrderTracker(reached: Int, modifier: Modifier = Modifier) {
    val steps = listOf(
        R.string.progress_received, R.string.progress_approved, R.string.progress_invoiced,
        R.string.progress_delivery, R.string.progress_done,
    )
    Row(modifier = modifier.fillMaxWidth()) {
        steps.forEachIndexed { index, label ->
            val isDone = index < reached
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier.size(24.dp).background(
                        if (isDone) MaterialTheme.colorScheme.primary else WawasanTheme.colors.border,
                        CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isDone) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDone) MaterialTheme.colorScheme.onBackground else WawasanTheme.colors.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
