package com.example.feature.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import com.example.core.designsystem.Button
import com.example.core.designsystem.flushStart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.example.core.designsystem.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.billing.OrderPricing
import com.example.domain.billing.RejectionReason
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.feature.booking.BookingTextField
import com.example.feature.more.ConfirmDialog
import java.util.Locale

/** Order actions beyond status, payment and documents. */
data class OrderExtraActions(
    val onPrice: (OrderRecord) -> Unit = {},
    val onReorder: (OrderRecord) -> Unit = {},
    val onTrack: (OrderRecord) -> Unit = {},
    val onRevisions: (OrderRecord) -> Unit = {},
    val onEditOwn: (OrderRecord, time: String, notes: String) -> Unit = { _, _, _ -> },
    val onHideOwn: (OrderRecord) -> Unit = {},
    val onReject: (OrderRecord, reasonCode: String) -> Unit = { _, _ -> },
    val onDeleteAsAdmin: (OrderRecord) -> Unit = {},
)

private enum class ExtraDialog { EDIT, HIDE }

@Composable
fun OrderExtraButtons(order: OrderRecord, isAdmin: Boolean, actions: OrderExtraActions, onDone: () -> Unit) {
    var dialog by remember { mutableStateOf<ExtraDialog?>(null) }
    val run = { action: () -> Unit -> onDone(); action() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val canPrice = isAdmin && OrderPricing.canPrice(order)
        val isPriced = (order.totalAmount ?: 0.0) > 0
        // Setting the price is the next step for a new order; changing it later is only one of the options.
        if (canPrice && !isPriced) {
            Button(
                onClick = { run { actions.onPrice(order) } },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("order_price"),
            ) {
                Text(stringResource(R.string.pricing_title))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canPrice && isPriced) {
                OutlinedButton(onClick = { run { actions.onPrice(order) } }, modifier = Modifier.testTag("order_price")) {
                    Text(stringResource(R.string.pricing_change))
                }
            }
            if (order.canUpdateDeliveryStage) {
                OutlinedButton(onClick = { run { actions.onTrack(order) } }) {
                    Text(stringResource(if (isAdmin) R.string.rider_open else R.string.tracking_open))
                }
            }
            OutlinedButton(onClick = { run { actions.onReorder(order) } }, modifier = Modifier.testTag("order_reorder")) {
                Text(stringResource(R.string.order_reorder))
            }
            if (isAdmin && order.hasInvoiceVersions) {
                OutlinedButton(onClick = { run { actions.onRevisions(order) } }, modifier = Modifier.testTag("order_revisions")) {
                    Text(stringResource(R.string.revisions_title))
                }
            }
            if (!isAdmin && order.status == OrderStatus.PENDING) {
                OutlinedButton(onClick = { dialog = ExtraDialog.EDIT }) { Text(stringResource(R.string.order_edit)) }
            }
            // The server removes an order from the customer's history only after billing.
            if (!isAdmin && order.status == OrderStatus.BILLED) {
                TextButton(onClick = { dialog = ExtraDialog.HIDE }) { Text(stringResource(R.string.order_hide)) }
            }
        }
    }

    when (dialog) {
        ExtraDialog.EDIT -> EditOrderDialog(
            order = order,
            onSave = { time, notes -> run { actions.onEditOwn(order, time, notes) } },
            onDismiss = { dialog = null },
        )
        ExtraDialog.HIDE -> ConfirmDialog(
            title = stringResource(R.string.order_hide),
            body = stringResource(R.string.order_hide_body),
            confirm = stringResource(R.string.order_hide),
            onConfirm = { run { actions.onHideOwn(order) } },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }
}

@Composable
fun OrderDeleteButton(order: OrderRecord, actions: OrderExtraActions, onDone: () -> Unit) {
    var isAsking by remember { mutableStateOf(false) }
    TextButton(onClick = { isAsking = true }, modifier = Modifier.flushStart().testTag("order_delete")) {
        Text(stringResource(R.string.order_delete), color = MaterialTheme.colorScheme.error)
    }
    if (isAsking) {
        ConfirmDialog(
            title = stringResource(R.string.order_delete),
            body = stringResource(R.string.order_delete_body, order.documentReferenceLabel),
            confirm = stringResource(R.string.order_delete),
            onConfirm = { onDone(); actions.onDeleteAsAdmin(order) },
            onDismiss = { isAsking = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditOrderDialog(order: OrderRecord, onSave: (String, String) -> Unit, onDismiss: () -> Unit) {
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
fun RejectOrderDialog(onReject: (String) -> Unit, onDismiss: () -> Unit) {
    var chosen by remember { mutableStateOf<RejectionReason?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reject_title)) },
        text = {
            Column {
                RejectionReason.entries.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(chosen == reason, role = Role.RadioButton) { chosen = reason },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = chosen == reason, onClick = null)
                        Text(
                            stringResource(
                                when (reason) {
                                    RejectionReason.FULL -> R.string.reject_full
                                    RejectionReason.DATE -> R.string.reject_date
                                    RejectionReason.PAX -> R.string.reject_pax
                                    RejectionReason.AREA -> R.string.reject_area
                                },
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = chosen != null, onClick = { chosen?.let { onDismiss(); onReject(it.code) } }) {
                Text(stringResource(R.string.reject_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.booking_picker_cancel)) } },
    )
}
