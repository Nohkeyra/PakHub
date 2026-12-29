package com.example.feature.delivery

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ConfirmDialog
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.SwitchRow
import com.example.core.designsystem.failureText
import com.example.core.permissions.PermissionNotice
import com.example.core.time.formatTime
import com.example.core.time.malaysiaClock
import com.example.data.repository.AdminActionResult
import com.example.domain.model.OrderRecord
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage

/** What the rider sees under the map. */
data class RiderControlsState(
    /** The deliveries that would leave together; empty when this order cannot leave now. */
    val group: List<OrderRecord> = emptyList(),
    val isSharing: Boolean = false,
    val isSharingOther: Boolean = false,
    /** When the server ends the running session, from any phone. */
    val endsAt: Long? = null,
    val needsLocation: Boolean = false,
    val isNearby: Boolean = false,
    val isBusy: Boolean = false,
    /** Mark the order delivered on arrival; otherwise only the button does. */
    val isAutomatic: Boolean = false,
    val failure: AdminActionResult.Failure? = null,
    /** Something on this phone: no map or phone app, or location switched off. */
    @param:StringRes val problem: Int? = null,
)

data class RiderActions(
    val onLeave: () -> Unit,
    val onShare: () -> Unit,
    val onStop: () -> Unit,
    val onExtend: () -> Unit,
    val onNavigate: () -> Unit,
    val onCall: () -> Unit,
    val onNearby: () -> Unit,
    val onDelivered: () -> Unit,
    val onAutomatic: (Boolean) -> Unit,
    val onAllowLocation: () -> Unit,
)

/** The server ends a session after four hours; this long before it the rider is warned. */
private const val ENDING_MS = 20 * 60_000L

@Composable
fun RiderControls(order: OrderRecord, state: RiderControlsState, actions: RiderActions, now: Long = System.currentTimeMillis()) {
    var isLeaving by rememberSaveable { mutableStateOf(false) }
    var isHandingOver by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.group.isNotEmpty()) {
            BusyButton(stringResource(R.string.otw_start), onClick = { isLeaving = true }, isBusy = state.isBusy)
        }
        if (state.isSharing) {
            OutlineAction(stringResource(R.string.rider_stop), actions.onStop)
        } else {
            if (state.isSharingOther) ToolMessage(stringResource(R.string.rider_replaces))
            // One filled button at a time: first leave, then share.
            if (state.group.isEmpty()) {
                BusyButton(stringResource(R.string.rider_start), onClick = actions.onShare, isBusy = state.isBusy)
            } else {
                OutlineAction(stringResource(R.string.rider_start), actions.onShare, isEnabled = !state.isBusy)
            }
        }
        if (state.endsAt != null && state.endsAt > now) {
            val isEnding = state.endsAt - now <= ENDING_MS
            val until = malaysiaClock(state.endsAt)
            if (isEnding) ErrorNotice(stringResource(R.string.rider_ending, until)) else ToolMessage(stringResource(R.string.rider_until, until))
            OutlineAction(stringResource(R.string.rider_extend), actions.onExtend, isEnabled = !state.isBusy)
        }
        val hasPin = order.latitude != null && order.longitude != null
        SwitchRow(
            title = stringResource(R.string.rider_automatic),
            body = stringResource(if (hasPin) R.string.rider_automatic_at else R.string.rider_automatic_no_pin),
            checked = state.isAutomatic && hasPin,
            enabled = hasPin,
            onChange = actions.onAutomatic,
        )
        if (state.needsLocation) PermissionNotice(stringResource(R.string.rider_permission), actions.onAllowLocation)
        state.problem?.let { ErrorNotice(stringResource(it)) }
        state.failure?.let { ErrorNotice(riderMessage(it)) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlineAction(stringResource(R.string.tracking_navigate), actions.onNavigate, Modifier.weight(1f))
            if (order.contact.isNotBlank()) {
                OutlineAction(stringResource(R.string.rider_call), actions.onCall, Modifier.weight(1f))
            }
        }
        if (state.isNearby && order.contact.isNotBlank()) {
            OutlineAction(stringResource(R.string.rider_nearby), actions.onNearby)
        }
        OutlineAction(stringResource(R.string.admin_action_delivered), { isHandingOver = true }, isEnabled = !state.isBusy)
    }

    if (isLeaving) {
        val lines = state.group.joinToString("\n") { "${formatTime(it.time)} · ${it.displayClientTitle}" }
        ConfirmDialog(
            title = stringResource(R.string.otw_start),
            body = lines + "\n\n" + stringResource(R.string.otw_body),
            confirm = stringResource(R.string.otw_confirm),
            onConfirm = actions.onLeave,
            onDismiss = { isLeaving = false },
        )
    }
    if (isHandingOver) {
        ConfirmDialog(
            title = stringResource(R.string.rider_handed_over),
            body = order.displayClientTitle,
            confirm = stringResource(R.string.admin_action_delivered),
            onConfirm = actions.onDelivered,
            onDismiss = { isHandingOver = false },
        )
    }
}

@Composable
private fun OutlineAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, isEnabled: Boolean = true) {
    SoftButton(
        onClick = onClick,
        enabled = isEnabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) { Text(text) }
}

/** The codes that only delivery knows; the rest is the same as everywhere. */
@Composable
internal fun riderMessage(failure: AdminActionResult.Failure): String = when (failure.message) {
    "OTW_TODAY_ONLY" -> stringResource(R.string.otw_today_only)
    "OTW_DELIVERY_ONLY" -> stringResource(R.string.otw_delivery_only)
    "OTW_INVALID_EVENT_TIME" -> stringResource(R.string.otw_no_time)
    "ORDER_CHANGED", "OTW_ORDER_CLOSED", "ORDER_NOT_FOUND" -> stringResource(R.string.otw_changed)
    "ORDER_NOT_ELIGIBLE" -> stringResource(R.string.rider_not_eligible)
    "SESSION_REPLACED" -> stringResource(R.string.rider_replaced)
    "TRACKING_ENDED" -> stringResource(R.string.rider_ended)
    else -> failureText(failure)
}
