package com.example.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ActionLabel
import com.example.core.designsystem.ActionStep
import com.example.core.designsystem.Button
import com.example.core.designsystem.ConfirmDialog
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.RoundIconButton
import com.example.core.designsystem.ThemeSwitch
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.failureText
import com.example.core.designsystem.flushEnd
import com.example.core.designsystem.flushStart
import com.example.core.time.formatDay
import com.example.core.designsystem.EndsRow
import com.example.core.designsystem.StatusTone
import com.example.core.designsystem.StatusWord
import com.example.core.time.rememberToday
import com.example.data.repository.AdminActionResult
import com.example.data.repository.FailureKind
import com.example.data.remote.CalendarNoteDto
import com.example.domain.booking.BookingPolicy
import com.example.domain.calendar.MealBooking
import com.example.domain.calendar.mealBookings
import com.example.domain.model.OrderRecord
import com.example.domain.model.isRemovedByRestaurant
import com.example.feature.booking.BookingTextField
import com.example.feature.documents.OrderDocumentCard
import com.example.feature.more.ToolMessage
import com.example.ui.CalendarUiState
import com.example.ui.NoteChange
import com.example.ui.NoteConflict
import com.example.ui.theme.FigureSize
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.figure
import java.text.DateFormatSymbols
import java.util.Locale

class NoteActions(
    val edit: (String) -> Unit = {},
    val save: () -> Unit = {},
    val discard: () -> Unit = {},
    val delete: (CalendarNoteDto) -> Unit = {},
    val replaceTheirs: (NoteConflict) -> Unit = {},
    val keepTheirs: (NoteConflict) -> Unit = {},
    val closeConflict: () -> Unit = {},
)

@Composable
fun CalendarScreen(
    isAdmin: Boolean,
    state: CalendarUiState,
    orders: List<OrderRecord>,
    /** The server keeps one note per person and day under this name. */
    ownNoteId: String,
    english: Boolean,
    onChangeMonth: (Int) -> Unit,
    onSelect: (String) -> Unit,
    noteActions: NoteActions,
    onBook: (String) -> Unit,
    onOpenOrder: (OrderRecord) -> Unit,
    onRetry: () -> Unit,
    today: String = rememberToday(),
) {
    val active = remember(orders) {
        orders.filter { !it.isStopped && !it.isRemovedByRestaurant }.groupBy { it.eventDateKey }
    }
    val isBooked = { day: String -> !active[day].isNullOrEmpty() || state.sessions[day].orEmpty().values.any { it.count > 0 } }
    val date = state.selectedDate
    val holiday = BookingPolicy.holiday(date)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("calendar_screen"),
            // The last lines come free of the button that floats over them.
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
                        Text(
                            monthName(state.month.month, english),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text("${state.month.year}", style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted)
                    }
                    RoundIconButton(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.calendar_previous), { onChangeMonth(-1) },
                    )
                    RoundIconButton(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.calendar_next), { onChangeMonth(1) },
                    )
                    ThemeSwitch()
                }
                if (state.isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            item {
                MonthGrid(state, today, english, bookings = { day -> if (isAdmin) active[day]?.size else null }, isBooked = isBooked, onSelect = onSelect)
            }
            state.error?.let { error ->
                item {
                    ErrorNotice(failureText(error), onRetry = onRetry)
                }
            }
            item {
                // Customers read only whether the day is taken; how much is the restaurant's business.
                val meals = if (isAdmin) mealBookings(active[date].orEmpty()) else emptyMap()
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.padding(top = 8.dp)) {
                        Text(
                            formatDay(date, "EEEE, d MMMM", english),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f).alignByBaseline().semantics { heading() },
                        )
                        if (meals.isNotEmpty()) {
                            Text(
                                stringResource(R.string.documents_detail_pax_format, meals.values.sumOf { it.pax }),
                                style = figure(FigureSize.SMALL),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.alignByBaseline(),
                            )
                        } else if (isBooked(date)) {
                            Text(
                                stringResource(R.string.calendar_booked),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.alignByBaseline(),
                            )
                        } else if (state.error == null) {
                            // Without an answer from the server it would be untrue.
                            Text(
                                stringResource(R.string.calendar_no_booking),
                                color = WawasanTheme.colors.textMuted,
                                modifier = Modifier.alignByBaseline(),
                            )
                        }
                    }
                    if (holiday != null) {
                        ToolMessage(stringResource(R.string.booking_holiday, if (english) holiday.nameEn else holiday.nameBm))
                    }
                    if (meals.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DAY_PARTS.forEach { part ->
                                val first = active[date].orEmpty().filter { it.meals.singleOrNull() == part.meal && it.time.isNotBlank() }.minOfOrNull { it.time }
                                MealLine(first ?: part.start, stringResource(part.label), meals[part.meal])
                            }
                        }
                    }
                }
            }
            items(active[date].orEmpty(), key = { it.id }) { order ->
                OrderDocumentCard(order = order, onClick = { onOpenOrder(order) })
            }
            if (isAdmin) {
                item(key = "note_$date") {
                    DayNotes(state, ownNoteId, noteActions, onRetry)
                }
            }
        }
        if (date in today..BookingPolicy.LAST_DATE) {
            Button(
                onClick = { onBook(date) },
                contentPadding = PaddingValues(start = 16.dp, end = 24.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .shadow(8.dp, CircleShape)
                    .heightIn(min = 56.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.calendar_book))
            }
        }
    }
}

/** The three meals of a day with the hour they begin. */
private class DayPart(val meal: String, val label: Int, val start: String)

private val DAY_PARTS = listOf(
    DayPart("breakfast", R.string.booking_meal_breakfast, "07:00"),
    DayPart("lunch", R.string.booking_meal_lunch, "12:00"),
    DayPart("hi_tea", R.string.booking_meal_hi_tea, "15:00"),
)

/** The own note stands in the field, because saving replaces it. The admin also sees the notes of customers. */
@Composable
private fun DayNotes(
    state: CalendarUiState,
    ownNoteId: String,
    actions: NoteActions,
    onRetry: () -> Unit,
) {
    val notes = state.notes?.filter { it.date == state.selectedDate }
    val own = notes?.firstOrNull { it.id == ownNoteId }
    val draft = state.drafts[state.selectedDate]
    val isBusy = state.busyDate != null
    var isDiscarding by remember(state.selectedDate) { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CalendarNoteDto?>(null) }
    WawasanSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EndsRow {
                Text(
                    stringResource(R.string.calendar_notes),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (draft != null) StatusWord(stringResource(R.string.calendar_note_unsaved), StatusTone.WARNING)
            }
            notes.orEmpty().filter { it.id != ownNoteId }.forEach { note ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(note.note, color = MaterialTheme.colorScheme.onSurface)
                        Text(note.userName, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
                    }
                    TextButton(modifier = Modifier.flushEnd(), onClick = { deleting = note }, enabled = !isBusy) {
                        Text(stringResource(R.string.calendar_note_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            BookingTextField(draft?.text ?: own?.note.orEmpty(), actions.edit, stringResource(R.string.calendar_note_hint), maxLength = 500, minLines = 2)
            state.notesError?.let { ErrorNotice(failureText(it), onRetry = onRetry) }
            state.failures[state.selectedDate]?.let { ErrorNotice(noteFailureText(it)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val done = state.done?.takeIf { it.date == state.selectedDate }
                val step = when {
                    state.busyDate == state.selectedDate -> ActionStep.BUSY
                    done != null && draft == null -> ActionStep.DONE
                    else -> ActionStep.READY
                }
                TextButton(
                    modifier = Modifier.flushStart().testTag("note_save"),
                    onClick = actions.save,
                    enabled = !isBusy && step == ActionStep.READY && !draft?.text.isNullOrBlank(),
                    colors = if (step == ActionStep.DONE) {
                        ButtonDefaults.textButtonColors(disabledContentColor = MaterialTheme.colorScheme.primary)
                    } else {
                        ButtonDefaults.textButtonColors()
                    },
                ) {
                    val said = if (done?.change == NoteChange.DELETED) R.string.calendar_note_deleted else R.string.calendar_note_saved
                    ActionLabel(step, stringResource(R.string.calendar_note_save), stringResource(said))
                }
                if (draft != null) {
                    TextButton(onClick = { isDiscarding = true }, enabled = !isBusy) { Text(stringResource(R.string.calendar_note_discard)) }
                } else if (own != null && step == ActionStep.READY) {
                    TextButton(onClick = { deleting = own }, enabled = !isBusy) {
                        Text(stringResource(R.string.calendar_note_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    deleting?.let { note ->
        ConfirmDialog(
            title = stringResource(R.string.calendar_note_delete_title),
            body = note.note,
            confirm = stringResource(R.string.calendar_note_delete),
            onConfirm = { actions.delete(note) },
            onDismiss = { deleting = null },
            isDanger = true,
        )
    }
    if (isDiscarding && draft != null) {
        ConfirmDialog(
            title = stringResource(R.string.calendar_note_discard_title),
            body = draft.text,
            confirm = stringResource(R.string.calendar_note_discard),
            onConfirm = actions.discard,
            onDismiss = { isDiscarding = false },
            isDanger = true,
        )
    }
    state.conflict?.let { conflict ->
        ConfirmDialog(
            title = stringResource(R.string.calendar_note_conflict_title),
            body = stringResource(R.string.calendar_note_conflict_both, conflict.theirs, conflict.mine),
            confirm = stringResource(R.string.calendar_note_conflict_mine),
            onConfirm = { actions.replaceTheirs(conflict) },
            onDismiss = actions.closeConflict,
            isDanger = true,
            dismiss = stringResource(R.string.calendar_note_conflict_theirs),
            onDecline = { actions.keepTheirs(conflict) },
        )
    }
}

@Composable
private fun noteFailureText(failure: AdminActionResult.Failure): String = when (failure.kind) {
    FailureKind.UNCERTAIN -> stringResource(R.string.calendar_note_uncertain)
    FailureKind.CONFLICT -> stringResource(R.string.calendar_note_changed)
    else -> failureText(failure)
}

@Composable
private fun MealLine(time: String, meal: String, bookings: MealBooking?) {
    val count = bookings?.count ?: 0
    val isBusy = count > 0
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            time,
            style = figure(FigureSize.SMALL),
            color = if (isBusy) MaterialTheme.colorScheme.primary else WawasanTheme.colors.textMuted,
            softWrap = false,
            modifier = Modifier.widthIn(min = 48.dp).align(Alignment.CenterVertically),
        )
        Box(
            Modifier.width(4.dp).fillMaxHeight()
                .background(if (isBusy) WawasanTheme.colors.accentFill else WawasanTheme.colors.surfaceElevated, CircleShape),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .background(if (isBusy) MaterialTheme.colorScheme.surface else Color.Transparent, MaterialTheme.shapes.medium)
                .padding(horizontal = 16.dp, vertical = if (isBusy) 12.dp else 4.dp),
        ) {
            Text(meal, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(
                if (bookings != null && isBusy) {
                    pluralStringResource(R.plurals.calendar_bookings, count, count, bookings.pax)
                } else {
                    stringResource(R.string.calendar_no_booking)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = WawasanTheme.colors.textMuted,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    state: CalendarUiState,
    today: String,
    english: Boolean,
    /** Null where only [isBooked] may be told. */
    bookings: (String) -> Int?,
    isBooked: (String) -> Boolean,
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
                        val name = formatDay(date, "d MMMM yyyy", english)
                        val count = bookings(date)
                        val label = if (count != null) {
                            pluralStringResource(R.plurals.calendar_day_label, count, name, count)
                        } else {
                            val word = if (isBooked(date)) R.string.calendar_booked else R.string.calendar_no_booking
                            stringResource(R.string.calendar_day_state, name, stringResource(word))
                        }
                        DayCell(
                            day = day,
                            label = label,
                            isSelected = date == state.selectedDate,
                            isToday = date == today,
                            isRestricted = BookingPolicy.isRestrictedDay(date),
                            dots = count?.coerceAtMost(MOST_DOTS) ?: if (isBooked(date)) 1 else 0,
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
    dots: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.medium
    val content = when {
        isSelected -> WawasanTheme.colors.onAccentFill
        isRestricted -> WawasanTheme.colors.statusWarning
        else -> MaterialTheme.colorScheme.onBackground
    }
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(if (isSelected) WawasanTheme.colors.accentFill else Color.Transparent)
            .then(if (isToday) Modifier.border(2.dp, WawasanTheme.colors.accentFill, shape) else Modifier)
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Text("$day", style = MaterialTheme.typography.titleMedium, color = content)
        Row(Modifier.height(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(dots) {
                Box(Modifier.size(4.dp).background(if (isSelected) content else MaterialTheme.colorScheme.primary, CircleShape))
            }
        }
    }
}

private const val MOST_DOTS = 3

private fun monthName(month: Int, english: Boolean): String {
    if (english) return DateFormatSymbols(Locale.ENGLISH).months[month - 1]
    return listOf(
        "Januari", "Februari", "Mac", "April", "Mei", "Jun",
        "Julai", "Ogos", "September", "Oktober", "November", "Disember",
    )[month - 1]
}
