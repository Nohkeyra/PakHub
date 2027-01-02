package com.example.feature.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BatikClothFoot
import com.example.core.designsystem.BrandHeader
import com.example.core.designsystem.EndsRow
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.GoldPanel
import com.example.core.designsystem.BigFigure
import com.example.core.designsystem.HeritageCream
import com.example.core.designsystem.HeritageInk
import com.example.core.designsystem.RollingText
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.SkeletonCards
import com.example.core.designsystem.StatusTone
import com.example.core.designsystem.StatusWord
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.bleed
import com.example.core.designsystem.flushStart
import com.example.core.designsystem.pressScale
import com.example.core.designsystem.riseIn
import com.example.core.time.formatDay
import com.example.core.time.formatTime
import com.example.core.time.rememberToday
import com.example.domain.billing.PaymentReminder
import com.example.domain.billing.formatCents
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.AdminDay
import com.example.domain.model.BackendHealthState
import com.example.domain.model.DocumentFilter
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.feature.documents.OrderStatusWord
import com.example.feature.more.ToolMessage
import com.example.ui.theme.FigureSize
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.figure

/** The admin's first screen. It answers one question: what do I have to do today? */
@Composable
fun DashboardScreen(
    ordersState: LiveDataState<List<OrderRecord>>,
    backendHealth: BackendHealthState,
    unreviewedAdviceCount: Int,
    english: Boolean,
    onOpenOrder: (OrderRecord) -> Unit,
    onShowOrders: (DocumentFilter) -> Unit,
    onPaymentAdvice: () -> Unit,
    onCalendar: () -> Unit,
    onCheckBackendHealth: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    today: String = rememberToday(),
    conflictCount: Int = 0,
    onConflicts: () -> Unit = {},
    onKitchen: () -> Unit = {},
    onDebts: () -> Unit = {},
) {
    val day = remember(ordersState, today) {
        (ordersState as? LiveDataState.Ready)?.data?.let { AdminDay.from(it, today) }
    }
    val list = rememberLazyListState()
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("dashboard_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp),
            verticalArrangement = LastAtTheFoot,
        ) {
            item { BrandHeader(formatDay(today, "EEEE, d MMMM", english)) }
            if (day != null) {
                item {
                    TodayPanel(day, english, onOpenOrder) {
                        if (list.firstVisibleItemIndex < 2) list.firstVisibleItemScrollOffset.toFloat() else 0f
                    }
                }
            }
            if (backendHealth is BackendHealthState.Unavailable) {
                item {
                    ErrorNotice(stringResource(R.string.admin_home_server_down), onRetry = onCheckBackendHealth)
                }
            }
            if (day == null) {
                item {
                    if (ordersState is LiveDataState.Error) {
                        val text = if (ordersState.permissionDenied) R.string.documents_error_permission else R.string.documents_error_generic
                        ErrorNotice(stringResource(text), onRetry = onRetry)
                    } else {
                        SkeletonCards(3)
                    }
                }
                return@LazyColumn
            }

            item { SectionTitle(stringResource(R.string.admin_home_todo)) }
            item(key = "todo") { Box(Modifier.riseIn(1)) { Todos(day, today, english, unreviewedAdviceCount, conflictCount, onOpenOrder, onShowOrders, onPaymentAdvice, onConflicts, onDebts) } }

            item {
                SectionTitle(stringResource(R.string.admin_home_today))
            }
            item {
                WawasanSurfaceCard(Modifier.riseIn(2), contentPadding = rowPadding(day.today.isEmpty())) {
                    if (day.today.isEmpty()) {
                        ToolMessage(stringResource(R.string.admin_home_today_empty))
                    } else {
                        day.today.forEach { order ->
                            val time = formatTime(order.time).ifBlank { "—" }
                            AgendaRow(order, time.substringBefore(' '), time.substringAfter(' ', "").ifBlank { null }, isToday = true) { onOpenOrder(order) }
                        }
                    }
                }
            }

            if (day.today.isNotEmpty() || day.next.any { it.eventDateKey == CalendarMonth.dayAfter(today) }) {
                item {
                    TextButton(modifier = Modifier.flushStart().testTag("dashboard_kitchen"), onClick = onKitchen) {
                        Text(stringResource(R.string.kitchen_title))
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.admin_home_next)) }
            item {
                WawasanSurfaceCard(Modifier.riseIn(3), contentPadding = rowPadding(day.next.isEmpty())) {
                    if (day.next.isEmpty()) ToolMessage(stringResource(R.string.home_no_upcoming))
                    day.next.forEach { order ->
                        AgendaRow(
                            order,
                            formatDay(order.eventDateKey, "d MMM", english),
                            formatDay(order.eventDateKey, "EEE", english),
                        ) { onOpenOrder(order) }
                    }
                }
            }
            item { TextButton(modifier = Modifier.flushStart(), onClick = onCalendar) { Text(stringResource(R.string.admin_home_calendar)) } }
            item { BatikClothFoot(Modifier.bleed(20.dp).height(160.dp)) }
        }
    }
}

/** On a short day the cloth still lies at the foot of the screen, not in the middle of it. */
private object LastAtTheFoot : Arrangement.Vertical {
    override val spacing = 12.dp

    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        var top = 0
        sizes.forEachIndexed { index, size ->
            outPositions[index] = top
            top += size + spacing.roundToPx()
        }
        if (sizes.isNotEmpty()) outPositions[sizes.lastIndex] = maxOf(outPositions.last(), totalSize - sizes.last())
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

private fun rowPadding(isEmpty: Boolean) = if (isEmpty) PaddingValues(16.dp) else RowCardPadding

/** The day in two figures, and the event that comes first. */
@Composable
private fun TodayPanel(day: AdminDay, english: Boolean, onOpenOrder: (OrderRecord) -> Unit, scrolled: () -> Float) {
    GoldPanel(scrolled = scrolled) {
        Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            BigFigure(day.today.size, pluralStringResource(R.plurals.admin_home_events_today, day.today.size))
            if (day.today.isNotEmpty()) BigFigure(day.today.sumOf { it.quantity }, "pax")
        }
        val isToday = day.today.isNotEmpty()
        val order = day.today.firstOrNull { it.effectiveDeliveryStage != "delivered" } ?: day.next.firstOrNull() ?: return@GoldPanel
        val lead = if (isToday && order in day.today) formatTime(order.time).ifBlank { "—" } else formatDay(order.eventDateKey, "d MMM", english)
        Surface(
            onClick = { onOpenOrder(order) },
            shape = CircleShape,
            color = HeritageInk,
            contentColor = HeritageCream,
            modifier = Modifier.padding(top = 16.dp).fillMaxWidth().testTag("dashboard_first"),
        ) {
            Row(
                Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, Modifier.size(20.dp))
                Text(
                    listOf(lead, order.displayClientTitle, stringResource(R.string.documents_detail_pax_format, order.quantity)).joinToString(" · "),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

private class Todo(
    val title: String,
    val detail: String?,
    val count: Int,
    val leads: Boolean = false,
    val nearest: Nearest? = null,
    val onClick: () -> Unit,
)

/** The day of the waiting order that comes first. It is urgent from the day before. */
private class Nearest(val text: String, val isUrgent: Boolean)

@Composable
private fun nearest(order: OrderRecord, today: String, english: Boolean): Nearest {
    val date = order.eventDateKey
    val day = when (date) {
        today -> stringResource(R.string.admin_home_day_today)
        CalendarMonth.dayAfter(today) -> stringResource(R.string.admin_home_day_tomorrow)
        else -> formatDay(date, "d MMM", english)
    }
    val pax = stringResource(R.string.documents_detail_pax_format, order.quantity)
    val text = if (date < today) R.string.admin_home_late else R.string.admin_home_nearest
    return Nearest(stringResource(text, "$day · $pax"), date <= CalendarMonth.dayAfter(today))
}

@Composable
private fun Todos(
    day: AdminDay,
    today: String,
    english: Boolean,
    unreviewedAdviceCount: Int,
    conflictCount: Int,
    onOpenOrder: (OrderRecord) -> Unit,
    onShowOrders: (DocumentFilter) -> Unit,
    onPaymentAdvice: () -> Unit,
    onConflicts: () -> Unit,
    onDebts: () -> Unit,
) {
    val todos = listOf(
        Todo(
            stringResource(R.string.admin_home_waiting),
            if (day.cancelRequests > 0) stringResource(R.string.admin_home_cancel_requests, day.cancelRequests) else null,
            day.waiting.size,
            leads = true,
            nearest = day.nearestWaiting?.let { nearest(it, today, english) },
        ) { onShowOrders(DocumentFilter.PENDING) },
        // One opened and sent again leaves the list, so the next press opens the next one.
        Todo(stringResource(R.string.admin_home_email_problem), null, day.emailProblems.size) {
            day.emailProblems.firstOrNull()?.let(onOpenOrder)
        },
        // The one that has waited longest opens first; after its reminder it leaves the list.
        Todo(stringResource(R.string.admin_home_reminder), null, day.reminders.size) {
            day.reminders.maxByOrNull { PaymentReminder.dueDays(it) }?.let(onOpenOrder)
        },
        Todo(
            stringResource(R.string.admin_home_unpaid),
            formatCents(day.unpaidCents),
            day.unpaid.size,
            onClick = onDebts,
        ),
        Todo(
            stringResource(R.string.admin_home_advice),
            null,
            unreviewedAdviceCount,
            onClick = onPaymentAdvice,
        ),
        Todo(stringResource(R.string.conflicts_title), null, conflictCount, onClick = onConflicts),
    ).filter { it.count > 0 }

    if (todos.isEmpty()) {
        WawasanSurfaceCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = WawasanTheme.colors.statusSuccess)
                ToolMessage(stringResource(R.string.admin_home_all_done))
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // New orders come first: a customer waits for the answer.
        val (lead, others) = todos.partition { it.leads }
        lead.forEach { LeadingTodo(it) }
        if (others.isNotEmpty()) WawasanSurfaceCard(contentPadding = RowCardPadding) { others.forEach { TodoRow(it) } }
    }
}

@Composable
private fun LeadingTodo(todo: Todo) {
    val press = remember { MutableInteractionSource() }
    Surface(
        onClick = todo.onClick,
        interactionSource = press,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().pressScale(press).testTag("todo_waiting"),
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            RollingText(todo.count.toString(), figure(FigureSize.HERO), MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(todo.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                if (todo.nearest != null) {
                    Text(
                        todo.nearest.text,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (todo.nearest.isUrgent) MaterialTheme.colorScheme.error else WawasanTheme.colors.textMuted,
                    )
                }
                if (todo.detail != null) {
                    Text(todo.detail, style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted)
                }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = WawasanTheme.colors.textMuted)
        }
    }
}

@Composable
private fun TodoRow(todo: Todo) {
    EndsRow(Modifier.clickable(onClick = todo.onClick).heightIn(min = 60.dp).padding(vertical = 8.dp)) {
        Box(Modifier.widthIn(min = 32.dp)) { RollingText(todo.count.toString(), figure(FigureSize.MEDIUM), MaterialTheme.colorScheme.primary) }
        Text(todo.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (todo.detail != null) {
            Text(todo.detail, style = figure(FigureSize.SMALL), color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun AgendaRow(order: OrderRecord, lead: String, leadDetail: String?, isToday: Boolean = false, onClick: () -> Unit) {
    val isDone = isToday && !order.isWaiting && order.effectiveDeliveryStage == "delivered"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(vertical = 8.dp)
            .testTag("agenda_${order.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.widthIn(min = 64.dp)) {
            Text(lead, style = figure(if (leadDetail == null) FigureSize.MEDIUM else FigureSize.SMALL), color = if (isDone) WawasanTheme.colors.textMuted else MaterialTheme.colorScheme.primary)
            if (leadDetail != null) {
                Text(leadDetail, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                order.displayClientTitle,
                style = MaterialTheme.typography.titleMedium,
                color = if (isDone) WawasanTheme.colors.textMuted else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val pax = stringResource(R.string.documents_detail_pax_format, order.quantity)
            Text(
                listOf(pax, order.location.trim()).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = WawasanTheme.colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isToday) TodayStatusWord(order) else OrderStatusWord(order)
    }
}

/** On the day itself the delivery counts, not the bill. An order that still waits for an answer or a price keeps saying so. */
@Composable
private fun TodayStatusWord(order: OrderRecord) = when {
    order.isWaiting -> OrderStatusWord(order)
    order.effectiveDeliveryStage == "delivered" -> StatusWord(stringResource(R.string.status_order_delivered), StatusTone.GOOD)
    order.isOnTheWay -> StatusWord(stringResource(R.string.admin_home_on_the_way), StatusTone.ACTIVE)
    order.isDelivery -> StatusWord(stringResource(R.string.admin_home_not_sent), StatusTone.QUIET)
    else -> OrderStatusWord(order)
}
