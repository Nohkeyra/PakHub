package com.example.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ConfirmDialog
import com.example.core.designsystem.SwitchRow
import com.example.core.designsystem.flushStart
import com.example.domain.booking.BookingPolicy
import com.example.domain.model.SavedLocation
import com.example.feature.booking.BookingTextField
import com.example.feature.booking.SuggestionList
import com.example.feature.more.ToolMessage

/** The saved addresses of the signed-in user, and what can be done with them. */
class SavedLocationActions(
    val locations: List<SavedLocation>,
    val onSave: (SavedLocation) -> Unit,
    val onRemove: (SavedLocation) -> Unit,
)

@Composable
fun SavedLocationsSection(actions: SavedLocationActions) {
    var opened by remember { mutableStateOf<SavedLocation?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.location_saved_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        if (actions.locations.isEmpty()) ToolMessage(stringResource(R.string.location_saved_empty))
        SuggestionList(
            items = actions.locations.map { (if (it.isMain) stringResource(R.string.location_main_label, it.label) else it.label) to it.address },
            onPick = { opened = actions.locations[it] },
        )
        TextButton(
            onClick = { opened = SavedLocation(label = "", address = "") },
            modifier = Modifier.flushStart().testTag("location_add"),
        ) { Text(stringResource(R.string.location_add)) }
    }
    opened?.let { SavedLocationDialog(it, actions, onDismiss = { opened = null }) }
}

@Composable
fun SavedLocationDialog(location: SavedLocation, actions: SavedLocationActions, onDismiss: () -> Unit) {
    var edited by remember(location) { mutableStateOf(location) }
    val isNew = location.id.isBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isNew) R.string.location_add else R.string.location_edit)) },
        text = {
            SavedLocationForm(edited, onChange = { edited = it }, onRemove = { onDismiss(); actions.onRemove(location) })
        },
        confirmButton = {
            TextButton(
                enabled = edited.label.isNotBlank() && edited.address.isNotBlank() && (isNew || edited != location),
                onClick = { onDismiss(); actions.onSave(edited) },
            ) { Text(stringResource(R.string.location_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.booking_picker_cancel)) } },
    )
}

@Composable
fun SavedLocationForm(location: SavedLocation, onChange: (SavedLocation) -> Unit, onRemove: () -> Unit) {
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
    var isRemoving by remember { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BookingTextField(
            location.label, { onChange(location.copy(label = it)) }, stringResource(R.string.location_label),
            placeholder = stringResource(R.string.location_label_hint), maxLength = 60, keyboardOptions = words,
            modifier = Modifier.testTag("location_label"),
        )
        BookingTextField(
            location.address, { onChange(location.copy(address = it)) }, stringResource(R.string.booking_location),
            maxLength = 500, minLines = 2, keyboardOptions = words,
        )
        BookingTextField(
            location.details, { onChange(location.copy(details = it)) }, stringResource(R.string.booking_location_details),
            placeholder = stringResource(R.string.booking_location_details_hint),
            maxLength = BookingPolicy.MAX_LOCATION_DETAILS,
        )
        SwitchRow(stringResource(R.string.location_main), body = null, checked = location.isMain) { onChange(location.copy(isMain = it)) }
        if (location.id.isNotBlank()) {
            TextButton(modifier = Modifier.flushStart(), onClick = { isRemoving = true }) {
                Text(stringResource(R.string.location_remove), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (isRemoving) {
        ConfirmDialog(
            title = stringResource(R.string.location_remove_title, location.label),
            body = stringResource(R.string.location_remove_body),
            confirm = stringResource(R.string.location_remove),
            onConfirm = onRemove,
            onDismiss = { isRemoving = false },
            isDanger = true,
        )
    }
}
