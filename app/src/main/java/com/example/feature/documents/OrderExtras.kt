package com.example.feature.documents

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.billing.RejectionReason
import com.example.domain.delivery.DeliveryWeather
import com.example.domain.model.OrderRecord
import com.example.feature.booking.BookingTextField
import java.util.Locale

/** Order actions beyond status, payment and documents. */
data class OrderExtraActions(
    val onPrice: (OrderRecord) -> Unit = {},
    val onReorder: (OrderRecord) -> Unit = {},
    val onTrack: (OrderRecord) -> Unit = {},
    val onRevisions: (OrderRecord) -> Unit = {},
    /** The admin reads and sends the reminder of an invoice unpaid for 30 days. */
    val onRemindPayment: (OrderRecord) -> Unit = {},
    /** The admin writes to the customer of this order. */
    val onMessage: (OrderRecord) -> Unit = {},
    val onEditOwn: (OrderRecord, time: String, notes: String) -> Unit = { _, _, _ -> },
    val onHideOwn: (OrderRecord) -> Unit = {},
    /** Without a reason the customer is told only that the order was not approved. */
    val onReject: (OrderRecord, reasonCode: String?) -> Unit = { _, _ -> },
    val onCancelAsAdmin: (OrderRecord, chargeCents: Long?) -> Unit = { _, _ -> },
    val onKeepAsAdmin: (OrderRecord) -> Unit = {},
    val onDeleteAsAdmin: (OrderRecord) -> Unit = {},
    /** The weather when the food arrives, or null when nobody needs it or nobody knows. */
    val weather: suspend (OrderRecord) -> DeliveryWeather? = { null },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditOrderDialog(order: OrderRecord, onSave: (String, String) -> Unit, onDismiss: () -> Unit) {
    var notes by remember { mutableStateOf(order.notes) }
    val picker = rememberTimePickerState(
        initialHour = order.time.substringBefore(':').toIntOrNull()?.coerceIn(0, 23) ?: 12,
        initialMinute = order.time.substringAfter(':', "").toIntOrNull()?.coerceIn(0, 59) ?: 0,
        is24Hour = false,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.order_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeInput(state = picker)
                BookingTextField(notes, { notes = it }, stringResource(R.string.booking_notes), maxLength = 5000, minLines = 3)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(String.format(Locale.ROOT, "%02d:%02d", picker.hour, picker.minute), notes) },
            ) { Text(stringResource(R.string.profile_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.booking_picker_cancel)) } },
    )
}

@Composable
fun RejectOrderDialog(onReject: (String?) -> Unit, onDismiss: () -> Unit) {
    // Null is "no reason", which may be sent as well.
    var chosen by remember { mutableStateOf<RejectionReason?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reject_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                (listOf<RejectionReason?>(null) + RejectionReason.entries).forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(chosen == reason, role = Role.RadioButton) { chosen = reason },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = chosen == reason, onClick = null)
                        Text(stringResource(reason?.labelResId() ?: R.string.reject_no_reason))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onReject(chosen?.code) }) {
                Text(stringResource(R.string.reject_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.booking_picker_cancel)) } },
    )
}

@StringRes
internal fun RejectionReason.labelResId(): Int = when (this) {
    RejectionReason.FULL -> R.string.reject_full
    RejectionReason.DATE -> R.string.reject_date
    RejectionReason.PAX -> R.string.reject_pax
    RejectionReason.AREA -> R.string.reject_area
}
