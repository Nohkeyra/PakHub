package com.example.feature.documents

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.chatWith
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.SkeletonCards
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.WawasanField
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.announced
import com.example.core.designsystem.failureText
import com.example.data.remote.OrderMessageDto
import com.example.domain.model.OrderRecord
import com.example.feature.delivery.whatsappNumber
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.OrderMessageUiState
import com.example.ui.OrderMessageViewModel
import com.example.ui.theme.WawasanTheme

class OrderMessageActions(
    val write: (String) -> Unit,
    val check: () -> Unit,
    val edit: () -> Unit,
    val send: () -> Unit,
    val another: () -> Unit,
    val retry: () -> Unit,
)

/** The admin writes to the customer of one order. The customer reads it in the app and answers on WhatsApp. */
@Composable
fun OrderMessageScreen(order: OrderRecord, state: OrderMessageUiState, actions: OrderMessageActions, onBack: () -> Unit) {
    val context = LocalContext.current
    var hasNoApp by remember { mutableStateOf(false) }
    val recipient = state.recipient
    val isChecking = state.isChecking && recipient != null
    val goBack = { if (isChecking && !state.isSending) actions.edit() else onBack() }
    BackHandler(enabled = isChecking && !state.isSending, onBack = actions.edit)

    val openWhatsapp = { hasNoApp = !context.chatWith(whatsappNumber(order.contact)) }
    val hasPhone = order.contact.any(Char::isDigit)
    ToolScreen(
        title = stringResource(if (isChecking) R.string.message_check_title else R.string.message_title),
        subtitle = recipient?.let {
            val name = it.name.ifBlank { order.name }.ifBlank { it.company }.ifBlank { order.to }
            stringResource(R.string.message_to, name) + " · " + order.documentReferenceLabel
        } ?: order.documentReferenceLabel,
        onBack = goBack,
        bottomBar = when {
            recipient == null -> null
            recipient.hasAppAccount -> {
                {
                    when {
                        isChecking -> SendBar(state, actions)
                        state.sent != null -> AnotherButton(actions)
                        else -> CheckButton(state, actions)
                    }
                }
            }
            hasPhone -> { { WhatsappBar(openWhatsapp, hasNoApp) } }
            else -> null
        },
    ) {
        when {
            state.loadFailure != null && recipient == null -> item {
                ErrorNotice(failureText(state.loadFailure), onRetry = actions.retry)
            }
            recipient == null -> item { SkeletonCards(2) }
            !recipient.hasAppAccount -> {
                item { ToolMessage(stringResource(R.string.message_no_account), Modifier.testTag("message_no_account")) }
            }
            isChecking -> {
                item {
                    WawasanSurfaceCard {
                        Text(
                            state.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("message_preview"),
                        )
                    }
                }
                item { ToolMessage(stringResource(R.string.message_check_hint)) }
            }
            else -> {
                state.sent?.let { sent ->
                    item {
                        WawasanSurfaceCard {
                            Column(Modifier.announced().testTag("message_sent"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    stringResource(R.string.message_done),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                // A notification that went out needs no word.
                                if (sent.notification != SENT) {
                                    Text(
                                        stringResource(sent.stateResId()),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (sent.notification != SENT && hasPhone) {
                                SoftButton(
                                    onClick = openWhatsapp,
                                    modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp).testTag("message_whatsapp"),
                                ) { Text(stringResource(R.string.message_whatsapp)) }
                                if (hasNoApp) ErrorNotice(stringResource(R.string.rider_no_app))
                            }
                        }
                    }
                }
                if (state.sent == null) item { MessageField(state, actions.write) }
                if (state.messages.isNotEmpty()) item { SentMessages(state.messages) }
            }
        }
    }
}

@Composable
private fun CheckButton(state: OrderMessageUiState, actions: OrderMessageActions) = BusyButton(
    stringResource(R.string.message_check), actions.check, Modifier.testTag("message_check"), enabled = state.canCheck,
)

@Composable
private fun AnotherButton(actions: OrderMessageActions) = SoftButton(
    onClick = actions.another,
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("message_another"),
) { Text(stringResource(R.string.message_another)) }

/** The only way to this customer, so it stands where the other steps have their button. */
@Composable
private fun WhatsappBar(onOpen: () -> Unit, hasNoApp: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hasNoApp) ErrorNotice(stringResource(R.string.rider_no_app))
        BusyButton(stringResource(R.string.message_whatsapp), onOpen, Modifier.testTag("message_whatsapp"))
    }
}

@Composable
private fun SendBar(state: OrderMessageUiState, actions: OrderMessageActions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.sendFailure?.let {
            ErrorNotice(if (state.isUncertain) stringResource(R.string.message_uncertain) else failureText(it))
        }
        BusyButton(stringResource(R.string.message_send), actions.send, Modifier.testTag("message_send"), isBusy = state.isSending)
        SoftButton(
            onClick = actions.edit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("message_edit"),
            enabled = !state.isSending,
        ) { Text(stringResource(R.string.message_edit)) }
    }
}

@Composable
private fun MessageField(state: OrderMessageUiState, onWrite: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WawasanField(
            value = state.text,
            onValueChange = onWrite,
            label = stringResource(R.string.message_label),
            minLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("message_text"),
        )
        // The length matters only when the end comes near.
        if (state.text.length > OrderMessageViewModel.MAX_LENGTH - NEAR_THE_END) {
            Text(
                "${state.text.length}/${OrderMessageViewModel.MAX_LENGTH}",
                style = MaterialTheme.typography.bodySmall,
                color = WawasanTheme.colors.textMuted,
            )
        }
    }
}

/** Only their number, until the admin wants to read them. */
@Composable
private fun SentMessages(messages: List<OrderMessageDto>) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val openState = stringResource(if (isOpen) R.string.help_open else R.string.help_closed)
    Column {
        Row(
            Modifier.fillMaxWidth().clickable { isOpen = !isOpen }.heightIn(min = 48.dp)
                .semantics { stateDescription = openState }.testTag("message_history"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                pluralStringResource(R.plurals.message_history, messages.size, messages.size),
                style = MaterialTheme.typography.bodyMedium,
                color = WawasanTheme.colors.textMuted,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = WawasanTheme.colors.textMuted,
                modifier = Modifier.rotate(if (isOpen) 180f else 0f),
            )
        }
        AnimatedVisibility(isOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { messages.forEach { SentMessage(it) } }
        }
    }
}

@Composable
private fun SentMessage(message: OrderMessageDto) {
    WawasanSurfaceCard {
        Text(message.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            "${malaysiaTime(message.at)} · ${stringResource(message.stateResId())}",
            style = MaterialTheme.typography.bodySmall,
            color = WawasanTheme.colors.textMuted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

private const val NEAR_THE_END = 100
private const val SENT = "sent"
private const val SAVED = "saved"

private fun OrderMessageDto.stateResId() = when (notification) {
    SENT -> R.string.message_state_sent
    SAVED -> R.string.message_state_saved
    else -> R.string.message_state_unknown
}
