package com.example.feature.calendar

import com.example.core.designsystem.ThemeSwitch
import com.example.core.designsystem.flushEnd
import com.example.core.designsystem.flushStart
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.failureText
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.domain.booking.BookingPolicy
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.formatMalaysiaDate
import com.example.feature.booking.BookingTextField
import com.example.feature.documents.OrderDocumentCard
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import com.example.ui.CalendarUiState
import com.example.ui.theme.WawasanTheme
import java.text.DateFormatSymbols
import java.util.Locale

@Composable
fun CalendarScreen(
    state: CalendarUiState,
    orders: List<OrderRecord>,
    english: Boolean,
    onChangeMonth: (Int) -> Unit,
    onSelect: (String) -> Unit,
    onSaveNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onBook: (String) -> Unit,
    onOpenOrder: (OrderRecord) -> Unit,
    onRetry: () -> Unit,
    today: String = CalendarMonth.todayKey(),
) {
    val active = remember(orders) {
        orders.filter { it.status != OrderStatus.CANCELLED && it.status != OrderStatus.REJECTED }.groupBy { it.eventDateKey }
    }
    val date = state.selectedDate
    val holiday = BookingPolicy.holiday(date)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("calendar_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${monthName(state.month.month, english)} ${state.month.year}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onChangeMonth(-1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.calendar_previous))
                    }
                    IconButton(onClick = { onChangeMonth(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.calendar_next))
                    }
                    ThemeSwitch()
                }
                if (state.isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            item {
                MonthGrid(state, today, english, hasOrders = { active[it].orEmpty().isNotEmpty() }, onSelect = onSelect)
            }
            state.error?.let { error ->
                item {
                    Column {
                        ToolMessage(failureText(error), isError = true)
                        TextButton(modifier = Modifier.flushStart(), onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                    }
                }
            }
            item {
                WawasanSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val sessions = state.sessions[date].orEmpty()
                        val isFree = sessions.values.all { it.count == 0 }
                        Row {
                            Text(
                                formatMalaysiaDate(date, null),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f).alignByBaseline(),
                            )
                            // Without an answer from the server, or beside an order of this day, it would be untrue.
                            if (isFree && state.error == null && active[date].isNullOrEmpty()) {
                                Text(
                                    stringResource(R.string.calendar_no_booking),
                                    color = WawasanTheme.colors.textMuted,
                                    modifier = Modifier.alignByBaseline(),
                                )
                            }
                        }
                        if (holiday != null) {
                            ToolMessage(
                                stringResource(R.string.booking_holiday, if (english) holiday.nameEn else holiday.nameBm),
                            )
                        }
                        if (!isFree) listOf(
                            "breakfast" to R.string.booking_meal_breakfast,
                            "lunch" to R.string.booking_meal_lunch,
                            "hi_tea" to R.string.booking_meal_hi_tea,
                        ).forEach { (meal, label) ->
                            val count = sessions[meal]
                            Row {
                                Text(
                                    stringResource(label),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (count == null || count.count == 0) {
                                        stringResource(R.string.calendar_no_booking)
                                    } else {
                                        stringResource(R.string.calendar_bookings, count.count, count.pax)
                                    },
                                    color = WawasanTheme.colors.textMuted,
                                )
                            }
                        }
                        if (date >= today) {
                            BusyButton(stringResource(R.string.calendar_book), onClick = { onBook(date) })
                        }
                    }
                }
            }
            items(active[date].orEmpty(), key = { it.id }) { order ->
                OrderDocumentCard(order = order, onClick = { onOpenOrder(order) })
            }
            item(key = "note_$date") {
                val notes = state.notes.filter { it.date == date }
                var text by rememberSaveable(date, notes.size) { mutableStateOf("") }
                WawasanSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.calendar_notes),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        notes.forEach { note ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(note.note, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        note.userName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WawasanTheme.colors.textMuted,
                                    )
                                }
                                TextButton(modifier = Modifier.flushEnd(), onClick = { onDeleteNote(note.id) }) {
                                    Text(stringResource(R.string.calendar_note_delete))
                                }
                            }
                        }
                        BookingTextField(text, { text = it }, stringResource(R.string.calendar_note_hint), maxLength = 500, minLines = 2)
                        TextButton(modifier = Modifier.flushStart(), onClick = { onSaveNote(text) }, enabled = text.isNotBlank()) {
                            Text(stringResource(R.string.calendar_note_save))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(
    state: CalendarUiState,
    today: String,
    english: Boolean,
    hasOrders: (String) -> Boolean,
    onSelect: (String) -> Unit,
) {
    val days = if (english) listOf("M", "T", "W", "T", "F", "S", "S") else listOf("I", "S", "R", "K", "J", "S", "A")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            days.forEach { day ->
                Text(
                    day,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        state.month.weeks().forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { day ->
                    if (day == null) {
                        Box(modifier = Modifier.weight(1f))
                    } else {
                        val date = state.month.dateKey(day)
                        val bookings = state.sessions[date].orEmpty().values.sumOf { it.count }
                        val label = stringResource(R.string.calendar_day_label, formatMalaysiaDate(date, null), bookings)
                        DayCell(
                            day = day,
                            label = label,
                            isSelected = date == state.selectedDate,
                            isToday = date == today,
                            isRestricted = BookingPolicy.isRestrictedDay(date),
                            hasBookings = bookings > 0 || hasOrders(date),
                            onClick = { onSelect(date) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    label: String,
    isSelected: Boolean,
    isToday: Boolean,
    isRestricted: Boolean,
    hasBookings: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.small
    val background = if (isSelected) WawasanTheme.colors.accentFill else MaterialTheme.colorScheme.surface
    val content = when {
        isSelected -> WawasanTheme.colors.onAccentFill
        isRestricted -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(background)
            .border(if (isToday) 2.dp else 0.dp, if (isToday) MaterialTheme.colorScheme.primary else background, shape)
            .selectable(isSelected, onClick = onClick)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("$day", style = MaterialTheme.typography.titleMedium, color = content)
        Box(
            Modifier.size(5.dp).background(
                if (!hasBookings) background else if (isSelected) content else MaterialTheme.colorScheme.primary,
                CircleShape,
            ),
        )
    }
}

private fun monthName(month: Int, english: Boolean): String {
    if (english) return DateFormatSymbols(Locale.ENGLISH).months[month - 1]
    return listOf(
        "Januari", "Februari", "Mac", "April", "Mei", "Jun",
        "Julai", "Ogos", "September", "Oktober", "November", "Disember",
    )[month - 1]
}
