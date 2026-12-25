package com.example.feature.documents

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.WawasanField
import com.example.domain.billing.formatCents
import com.example.domain.model.OrderCancellation
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.ui.theme.WawasanTheme

/**
 * The one place where the restaurant cancels an order or answers a customer who asks to cancel.
 * Each choice names what happens to the order. The same choices as `CancelOrderDialog.tsx` in Pu.
 */
@Composable
internal fun CancelOrderDialog(
    order: OrderRecord,
    /** The charge in cents, or null when the customer pays nothing. */
    onCancelOrder: (Long?) -> Unit,
    onKeepOrder: () -> Unit,
    onDismiss: () -> Unit,
) {
    var isCharging by rememberSaveable(order.id) { mutableStateOf(false) }
    var amount by rememberSaveable(order.id) { mutableStateOf("") }
    val isRequested = order.status == OrderStatus.CANCEL_REQUESTED
    val charge = OrderCancellation.parseCharge(amount)
    val error = MaterialTheme.colorScheme.error

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isRequested) R.string.admin_cancel_request_title else R.string.admin_cancel_order_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(order.displayClientTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (isCharging) {
                    CancelChargeForm(amount, { amount = it }, isWrong = amount.isNotBlank() && charge == null, isBilled = order.hasOwnInvoice)
                } else {
                    Choice(R.string.admin_cancel_without_charge, R.string.admin_cancel_without_charge_hint, "cancel_without_charge", error) {
                        onDismiss()
                        onCancelOrder(null)
                    }
                    Choice(R.string.admin_cancel_with_charge, R.string.admin_cancel_with_charge_hint, "cancel_with_charge", error) { isCharging = true }
                    if (isRequested) {
                        Choice(R.string.admin_keep_order, R.string.admin_keep_order_hint, "cancel_keep_order", MaterialTheme.colorScheme.primary) {
                            onDismiss()
                            onKeepOrder()
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isCharging) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onCancelOrder(charge)
                    },
                    enabled = charge != null,
                    modifier = Modifier.testTag("cancel_charge_confirm"),
                ) {
                    val text = stringResource(R.string.admin_cancel_with_charge)
                    Text(if (charge == null) text else "$text, ${formatCents(charge)}", color = if (charge == null) WawasanTheme.colors.textMuted else error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (isCharging) isCharging = false else onDismiss() }) { Text(stringResource(R.string.sheet_back)) }
        },
    )
}

private const val MAX_AMOUNT_LENGTH = 12

/** What the customer pays for an order that the kitchen had already worked on. */
@Composable
internal fun CancelChargeForm(amount: String, onAmount: (String) -> Unit, isWrong: Boolean, isBilled: Boolean) {
    WawasanField(
        value = amount,
        onValueChange = { onAmount(it.take(MAX_AMOUNT_LENGTH)) },
        label = stringResource(R.string.admin_cancel_charge_label),
        prefix = "RM",
        isError = isWrong,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("cancel_charge_amount"),
    )
    Text(stringResource(if (isBilled) R.string.admin_cancel_charge_hint_billed else R.string.admin_cancel_charge_hint))
}

@Composable
private fun Choice(name: Int, hint: Int, tag: String, color: Color, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp)
            .testTag(tag),
    ) {
        Text(stringResource(name), style = MaterialTheme.typography.titleMedium, color = color)
        Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted)
    }
}
