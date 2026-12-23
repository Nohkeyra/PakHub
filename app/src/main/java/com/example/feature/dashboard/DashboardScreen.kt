package com.example.feature.dashboard

import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.ui.unit.Density
import com.example.core.designsystem.BatikClothFoot
import com.example.core.designsystem.bleed
import com.example.core.designsystem.flushStart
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.core.designsystem.RowCardPadding
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.HeritageHero
import com.example.core.designsystem.HeritageInk
import com.example.core.designsystem.HeritageWordmark
import com.example.core.designsystem.RollingText
import com.example.core.designsystem.SkeletonCards
import com.example.core.designsystem.WawasanStatusBadge
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.riseIn
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.AdminDay
import com.example.domain.model.BackendHealthState
import com.example.domain.model.DocumentFilter
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.domain.billing.formatCents
import com.example.feature.documents.isPositiveHighlight
import com.example.feature.documents.labelResId
import com.example.feature.home.greeting
import com.example.feature.more.ToolMessage
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WawasanTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** The admin's first screen. It answers one question: what do I have to do today? */
@Composable
fun DashboardScreen(
    name: String,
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
    today: String = CalendarMonth.todayKey(),
    conflictCount: Int = 0,
    onConflicts: () -> Unit = {},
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
            item {
                HeritageHero(scrolled = { if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else 0f }) {
                    HeritageWordmark()
                    Text(
                        formatDay(today, "EEEE, d MMMM yyyy", english),
                        style = MaterialTheme.typography.bodyMedium,
                        color = HeritageInk,
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(greeting(name), style = MaterialTheme.typography.titleMedium, color = HeritageInk)
                    if (day != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RollingText(
                                day.today.size.toString(),
                                MaterialTheme.typography.displayLarge.copy(fontFamily = PlusJakartaSansFontFamily),
                                HeritageInk,
                            )
                            Text(
                                pluralStringResource(R.plurals.admin_home_events_today, day.today.size, day.today.sumOf { it.quantity }),
                                style = MaterialTheme.typography.bodyMedium,
                                color = HeritageInk,
                            )
                        }
                    }
                }
            }
            if (backendHealth is BackendHealthState.Unavailable) {
                item {
                    WawasanSurfaceCard {
                        ToolMessage(stringResource(R.string.admin_home_server_down), isError = true)
                        TextButton(modifier = Modifier.flushStart(), onClick = onCheckBackendHealth) { Text(stringResource(R.string.action_retry)) }
                    }
                }
            }
            if (day == null) {
                item {
                    if (ordersState is LiveDataState.Error) {
                        WawasanSurfaceCard {
                            ToolMessage(
                                stringResource(
                                    if (ordersState.permissionDenied) {
                                        R.string.documents_error_permission
                                    } else {
                                        R.string.documents_error_generic
                                    },
                                ),
                                isError = true,
                            )
                            TextButton(modifier = Modifier.flushStart(), onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                        }
                    } else {
                        SkeletonCards(3)
                    }
                }
                return@LazyColumn
            }

            item { SectionTitle(stringResource(R.string.admin_home_todo)) }
            item(key = "todo") { Box(Modifier.riseIn(1)) { TodoCard(day, unreviewedAdviceCount, conflictCount, onShowOrders, onPaymentAdvice, onConflicts) } }

            item {
                SectionTitle(stringResource(R.string.admin_home_today))
            }
            item {
                WawasanSurfaceCard(Modifier.riseIn(2), contentPadding = rowPadding(day.today.isEmpty())) {
                    if (day.today.isEmpty()) {
                        ToolMessage(stringResource(R.string.admin_home_today_empty))
                    } else {
                        day.today.forEachIndexed { index, order ->
                            if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
                            AgendaRow(order, order.time.ifBlank { "—" }, null) { onOpenOrder(order) }
                        }
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.admin_home_next)) }
            item {
                WawasanSurfaceCard(Modifier.riseIn(3), contentPadding = rowPadding(day.next.isEmpty())) {
                    if (day.next.isEmpty()) ToolMessage(stringResource(R.string.home_no_upcoming))
                    day.next.forEachIndexed { index, order ->
                        if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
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

private class Todo(
    val icon: ImageVector,
    val title: String,
    val detail: String?,
    val count: Int,
    val onClick: () -> Unit,
)

@Composable
private fun TodoCard(
    day: AdminDay,
    unreviewedAdviceCount: Int,
    conflictCount: Int,
    onShowOrders: (DocumentFilter) -> Unit,
    onPaymentAdvice: () -> Unit,
    onConflicts: () -> Unit,
) {
    val todos = listOf(
        Todo(
            Icons.Outlined.PendingActions,
            stringResource(R.string.admin_home_waiting),
            if (day.cancelRequests > 0) stringResource(R.string.admin_home_cancel_requests, day.cancelRequests) else null,
            day.waiting.size,
        ) { onShowOrders(DocumentFilter.PENDING) },
        Todo(
            Icons.Outlined.ReceiptLong,
            stringResource(R.string.admin_home_unpaid),
            formatCents(day.unpaidCents),
            day.unpaid.size,
        ) { onShowOrders(DocumentFilter.UNPAID) },
        Todo(
            Icons.Outlined.MarkEmailRead,
            stringResource(R.string.admin_home_advice),
            null,
            unreviewedAdviceCount,
            onPaymentAdvice,
        ),
        Todo(Icons.Outlined.SyncProblem, stringResource(R.string.conflicts_title), null, conflictCount, onConflicts),
    ).filter { it.count > 0 }

    WawasanSurfaceCard(contentPadding = rowPadding(todos.isEmpty())) {
        if (todos.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = WawasanTheme.colors.statusSuccess)
                ToolMessage(stringResource(R.string.admin_home_all_done))
            }
        }
        todos.forEachIndexed { index, todo ->
            if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = todo.onClick).heightIn(min = 60.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(todo.icon, contentDescription = null, tint = WawasanTheme.colors.textMuted)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        todo.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (todo.detail != null) {
                        Text(
                            todo.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                        )
                    }
                }
                RollingText(
                    text = todo.count.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = WawasanTheme.colors.textMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun AgendaRow(order: OrderRecord, lead: String, leadDetail: String?, onClick: () -> Unit) {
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
        Column(modifier = Modifier.width(60.dp)) {
            Text(lead, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            if (leadDetail != null) {
                Text(leadDetail, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                order.displayClientTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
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
        WawasanStatusBadge(
            text = stringResource(order.status.labelResId()),
            highlighted = order.status.isPositiveHighlight(),
        )
    }
}

private fun formatDay(dateKey: String, pattern: String, english: Boolean): String {
    val utc = TimeZone.getTimeZone("UTC")
    val date: Date = runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = utc }.parse(dateKey)
    }.getOrNull() ?: return dateKey
    val locale = Locale.forLanguageTag(if (english) "en" else "ms")
    return SimpleDateFormat(pattern, locale).apply { timeZone = utc }.format(date)
}
