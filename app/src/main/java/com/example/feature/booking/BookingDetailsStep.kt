package com.example.feature.booking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.Restaurant
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.WawasanChip
import com.example.core.designsystem.bleed
import com.example.core.designsystem.flushStart
import com.example.data.remote.LocationSuggestionDto
import com.example.domain.billing.FinanceOffice
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingField
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.DeliveryMethod
import com.example.domain.booking.withCompany
import com.example.domain.model.SavedLocation
import com.example.domain.model.formatMalaysiaDate
import com.example.feature.delivery.MapPickerDialog
import com.example.feature.profile.SavedLocationActions
import com.example.feature.profile.SavedLocationDialog
import com.example.ui.theme.WawasanTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun BookingDetailsStep(
    draft: BookingDraft,
    issues: Map<BookingField, BookingIssue>,
    locationSuggestions: List<LocationSuggestionDto>,
    isAddressMissing: Boolean,
    english: Boolean,
    onEdit: ((BookingDraft) -> BookingDraft) -> Unit,
    onSearchLocation: (String) -> Unit,
    onPickLocation: (LocationSuggestionDto) -> Unit,
    onPickOnMap: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
    savedLocations: SavedLocationActions? = null,
    onPickSaved: (SavedLocation) -> Unit = {},
    financeOffice: FinanceOffice = FinanceOffice(),
) {
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
    val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        FormSection(stringResource(R.string.booking_when)) {
            DateTimeFields(draft, issues, onEdit)
            BookingPolicy.holiday(draft.date)?.let { holiday ->
                Text(
                    text = stringResource(R.string.booking_holiday, if (english) holiday.nameEn else holiday.nameBm),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
            }
        }

        FormSection(stringResource(R.string.booking_where)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ChoiceTile(
                    title = stringResource(R.string.booking_delivery),
                    description = stringResource(R.string.booking_delivery_hint),
                    icon = Icons.Outlined.LocalShipping,
                    selected = draft.delivery == DeliveryMethod.DELIVERY,
                    onClick = { onEdit { it.copy(delivery = DeliveryMethod.DELIVERY) } },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                ChoiceTile(
                    title = stringResource(R.string.booking_pickup),
                    description = stringResource(R.string.booking_pickup_hint),
                    icon = Icons.Outlined.Storefront,
                    selected = draft.delivery == DeliveryMethod.PICKUP,
                    onClick = { onEdit { it.copy(delivery = DeliveryMethod.PICKUP) } },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            if (draft.isDelivery) {
                DeliveryPlace(draft, issues, locationSuggestions, isAddressMissing, onEdit, onSearchLocation, onPickLocation, onPickOnMap, savedLocations, onPickSaved)
            } else {
                Text(
                    Restaurant.ADDRESS,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("booking_pickup_address"),
                )
            }
        }

        if (draft.eventType == BookingEventType.OFFICE) {
            FormSection(stringResource(R.string.booking_company_section)) {
                CompanyField(
                    value = draft.company,
                    onChange = { text -> onEdit { it.withCompany(text) } },
                    issue = issues[BookingField.COMPANY],
                    onConfirm = { text -> onEdit { it.copy(company = text) } },
                    modifier = Modifier.showsProblemOf(BookingField.COMPANY),
                )
                BookingTextField(
                    value = draft.department,
                    onValueChange = { text -> onEdit { it.copy(department = text) } },
                    label = stringResource(R.string.booking_department),
                    keyboardOptions = words,
                )
                BookingTextField(
                    value = draft.attn,
                    onValueChange = { text -> onEdit { it.copy(attn = text) } },
                    label = stringResource(R.string.booking_attn),
                    keyboardOptions = words,
                )
                BookingTextField(
                    value = draft.billingAddress,
                    onValueChange = { text -> onEdit { it.copy(billingAddress = text, isBillingAddressTyped = true) } },
                    label = stringResource(R.string.booking_billing_address),
                    maxLength = 1000,
                    minLines = 2,
                    keyboardOptions = words,
                )
            }
        }

        FormSection(stringResource(R.string.booking_contact_section)) {
            BookingTextField(
                value = draft.name,
                onValueChange = { text -> onEdit { it.copy(name = text) } },
                label = stringResource(if (draft.eventType == BookingEventType.OFFICE) R.string.booking_name_pic else R.string.booking_name),
                issue = issues[BookingField.NAME],
                keyboardOptions = words,
                modifier = Modifier.showsProblemOf(BookingField.NAME).testTag("booking_name"),
            )
            BookingTextField(
                value = draft.phone,
                onValueChange = { text -> onEdit { it.copy(phone = text) } },
                label = stringResource(R.string.booking_phone),
                placeholder = "012-345 6789",
                issue = issues[BookingField.PHONE],
                maxLength = 50,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.showsProblemOf(BookingField.PHONE).testTag("booking_phone"),
            )
            BookingTextField(
                value = draft.email,
                onValueChange = { text -> onEdit { it.copy(email = text) } },
                label = stringResource(if (draft.eventType == BookingEventType.OFFICE) R.string.booking_email_own else R.string.booking_email),
                issue = issues[BookingField.EMAIL],
                maxLength = 150,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.showsProblemOf(BookingField.EMAIL).testTag("booking_email"),
            )
            // Asked once. Afterwards the profile holds it, and this only shows that office's answer.
            if (draft.eventType == BookingEventType.OFFICE && financeOffice.fits(draft.company)) {
                val isSaved = financeOffice.email.isNotBlank()
                FinanceEmailField(
                    value = financeOffice.email.ifBlank { draft.financeEmail },
                    answer = financeOffice.answer,
                    onValueChange = if (isSaved) null else { text -> onEdit { it.copy(financeEmail = text) } },
                    issue = issues[BookingField.FINANCE_EMAIL],
                    modifier = Modifier.showsProblemOf(BookingField.FINANCE_EMAIL).testTag("booking_finance_email"),
                )
            }
            BookingTextField(
                value = draft.notes,
                onValueChange = { text -> onEdit { it.copy(notes = text) } },
                label = stringResource(R.string.booking_notes),
                placeholder = stringResource(R.string.booking_notes_hint),
                maxLength = 5000,
                minLines = 3,
                keyboardOptions = sentences,
            )
        }
    }
}

/** Where the food goes. Not asked of a customer who collects it. */
@Composable
private fun DeliveryPlace(
    draft: BookingDraft,
    issues: Map<BookingField, BookingIssue>,
    locationSuggestions: List<LocationSuggestionDto>,
    isAddressMissing: Boolean,
    onEdit: ((BookingDraft) -> BookingDraft) -> Unit,
    onSearchLocation: (String) -> Unit,
    onPickLocation: (LocationSuggestionDto) -> Unit,
    onPickOnMap: (Double, Double) -> Unit,
    savedLocations: SavedLocationActions?,
    onPickSaved: (SavedLocation) -> Unit,
) {
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
    val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    val saved = savedLocations?.locations.orEmpty()
    if (saved.isNotEmpty()) SavedLocationChips(saved, draft, onPickSaved)
    BookingTextField(
        value = draft.location,
        onValueChange = onSearchLocation,
        label = stringResource(R.string.booking_location),
        placeholder = stringResource(R.string.booking_location_hint),
        issue = issues[BookingField.LOCATION],
        maxLength = 500,
        keyboardOptions = words,
        modifier = Modifier.showsProblemOf(BookingField.LOCATION).testTag("booking_location"),
    )
    SuggestionList(
        items = locationSuggestions.map { it.title.ifBlank { it.displayName } to it.subtitle },
        onPick = { onPickLocation(locationSuggestions[it]) },
    )
    var showMap by rememberSaveable { mutableStateOf(false) }
    TextButton(modifier = Modifier.flushStart(), onClick = { showMap = true }) {
        Text(stringResource(if (draft.latitude == null) R.string.map_pick else R.string.map_pick_again))
    }
    if (isAddressMissing) ErrorNotice(stringResource(R.string.map_address_missing))
    if (showMap) {
        MapPickerDialog(
            latitude = draft.latitude,
            longitude = draft.longitude,
            onPick = { latitude, longitude -> showMap = false; onPickOnMap(latitude, longitude) },
            onDismiss = { showMap = false },
        )
    }
    BookingTextField(
        value = draft.locationDetails,
        onValueChange = { text -> onEdit { it.copy(locationDetails = text) } },
        label = stringResource(R.string.booking_location_details),
        placeholder = stringResource(R.string.booking_location_details_hint),
        maxLength = BookingPolicy.MAX_LOCATION_DETAILS,
        keyboardOptions = sentences,
    )
    if (savedLocations != null && draft.location.isNotBlank() && saved.none { it.address == draft.location.trim() }) {
        var isSaving by rememberSaveable { mutableStateOf(false) }
        TextButton(modifier = Modifier.flushStart().testTag("location_save_this"), onClick = { isSaving = true }) {
            Text(stringResource(R.string.location_save_this))
        }
        if (isSaving) {
            val location = remember {
                SavedLocation(label = "", address = draft.location.trim(), details = draft.locationDetails.trim())
            }
            SavedLocationDialog(location, savedLocations, onDismiss = { isSaving = false })
        }
    }
}

@Composable
private fun SavedLocationChips(saved: List<SavedLocation>, draft: BookingDraft, onPick: (SavedLocation) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.location_saved_title),
            style = MaterialTheme.typography.bodySmall,
            color = WawasanTheme.colors.textMuted,
        )
        LazyRow(
            modifier = Modifier.bleed(20.dp).selectableGroup(),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(saved, key = { it.id }) { location ->
                val isSelected = draft.location == location.address && draft.locationDetails == location.details
                WawasanChip(
                    text = location.label,
                    isChosen = isSelected,
                    onClick = { onPick(location) },
                    icon = if (isSelected) Icons.Rounded.Check else Icons.Outlined.Place,
                    modifier = Modifier.testTag("saved_location_${location.id}"),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeFields(
    draft: BookingDraft,
    issues: Map<BookingField, BookingIssue>,
    onEdit: ((BookingDraft) -> BookingDraft) -> Unit,
) {
    var showDate by rememberSaveable { mutableStateOf(false) }
    var showTime by rememberSaveable { mutableStateOf(false) }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PickerField(
            label = stringResource(R.string.booking_date),
            value = if (draft.date.isBlank()) {
                stringResource(R.string.booking_choose)
            } else {
                formatMalaysiaDate(draft.date, null)
            },
            icon = Icons.Outlined.CalendarMonth,
            isError = BookingField.DATE in issues,
            onClick = { showDate = true },
            modifier = Modifier.weight(1f).showsProblemOf(BookingField.DATE).testTag("booking_date"),
        )
        PickerField(
            label = stringResource(R.string.booking_time),
            value = formatTime(draft.time),
            icon = Icons.Outlined.Schedule,
            isError = BookingField.TIME in issues,
            onClick = { showTime = true },
            modifier = Modifier.weight(1f).showsProblemOf(BookingField.TIME).testTag("booking_time"),
        )
    }
    issues[BookingField.DATE]?.let { IssueText(it) }
    issues[BookingField.TIME]?.let { IssueText(it) }

    if (showDate) {
        val lastDate = remember { utcMillis(BookingPolicy.LAST_DATE) ?: Long.MAX_VALUE }
        val firstDate = remember { utcMillis(BookingPolicy.earliestDate(draft.quantity, System.currentTimeMillis())) ?: 0L }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = utcMillis(draft.date),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis in firstDate..lastDate
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedDateMillis != null,
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onEdit { it.copy(date = utcDateFormat().format(Date(millis))) }
                        }
                        showDate = false
                    },
                ) { Text(stringResource(R.string.booking_picker_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.booking_picker_cancel)) }
            },
        ) { DatePicker(state = pickerState) }
    }

    if (showTime) {
        val pickerState = rememberTimePickerState(
            initialHour = draft.time.substringBefore(':').toIntOrNull() ?: 12,
            initialMinute = draft.time.substringAfter(':').toIntOrNull() ?: 0,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val time = String.format(Locale.ROOT, "%02d:%02d", pickerState.hour, pickerState.minute)
                        onEdit { it.copy(time = time) }
                        showTime = false
                    },
                ) { Text(stringResource(R.string.booking_picker_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.booking_picker_cancel)) }
            },
            title = { Text(stringResource(R.string.booking_time)) },
            text = { TimePicker(state = pickerState) },
        )
    }
}

@Composable
private fun PickerField(
    label: String,
    value: String,
    icon: ImageVector,
    isError: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = if (isError) BorderStroke(2.dp, MaterialTheme.colorScheme.error) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Column {
                Text(label, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
                Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** 14:30 to 2:30 PM. */
fun formatTime(time: String): String {
    val hour = time.substringBefore(':').toIntOrNull() ?: return time
    val minutes = time.substringAfter(':')
    return "${if (hour % 12 == 0) 12 else hour % 12}:$minutes ${if (hour < 12) "AM" else "PM"}"
}

// Material's date picker works in UTC midnights.
private fun utcDateFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}

private fun utcMillis(date: String): Long? =
    if (date.isBlank()) null else runCatching { utcDateFormat().parse(date)?.time }.getOrNull()
