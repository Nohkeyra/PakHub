package com.example.feature.documents

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.chatWith
import com.example.core.designsystem.EndsRow
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.SkeletonCards
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.WawasanField
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.announced
import com.example.core.designsystem.failureText
import com.example.data.remote.MessageRecipientDto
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
        subtitle = order.documentReferenceLabel,
        onBack = goBack,
        bottomBar = when {
            recipient == null -> null
            recipient.hasAppAccount -> { { if (isChecking) SendBar(state, actions) else CheckButton(state, actions) } }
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
                item { Recipient(order, recipient) }
                item {
                    WawasanSurfaceCard {
                        Text(
                            stringResource(R.string.message_no_account),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("message_no_account"),
                        )
                    }
                }
            }
            isChecking -> {
                item { Recipient(order, recipient) }
                item {
                    WawasanSurfaceCard {
                        Text(
                            stringResource(R.string.message_from_restaurant),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            state.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 4.dp).testTag("message_preview"),
                        )
                    }
                }
                item { ToolMessage(stringResource(R.string.message_check_hint)) }
            }
            else -> {
                item { Recipient(order, recipient) }
                state.sent?.let { sent ->
                    item {
                        WawasanSurfaceCard {
                            Column(Modifier.announced().testTag("message_sent"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    stringResource(R.string.message_done),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    stringResource(sent.resultResId()),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (sent.notification != SENT && hasPhone) {
                                SoftButton(
                                    onClick = openWhatsapp,
                                    modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp).testTag("message_whatsapp"),
                                ) { Text(stringResource(R.string.message_whatsapp), textAlign = TextAlign.Center) }
                                if (hasNoApp) ErrorNotice(stringResource(R.string.rider_no_app))
                            }
                        }
                    }
                }
                item { MessageField(state, actions.write) }
                if (state.messages.isNotEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.message_history),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = 12.dp).semantics { heading() },
                        )
                    }
                }
                items(state.messages, key = { it.id }) { SentMessage(it) }
            }
        }
    }
}

@Composable
private fun CheckButton(state: OrderMessageUiState, actions: OrderMessageActions) = BusyButton(
    stringResource(R.string.message_check), actions.check, Modifier.testTag("message_check"), enabled = state.canCheck,
)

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
private fun Recipient(order: OrderRecord, recipient: MessageRecipientDto) {
    val company = recipient.company.ifBlank { order.to }
    val name = recipient.name.ifBlank { order.name }.ifBlank { company }
    Column {
        Text(stringResource(R.string.message_to), style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
        Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        if (company.isNotBlank() && company != name) {
            Text(company, style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted)
        }
    }
}

@Composable
private fun MessageField(state: OrderMessageUiState, onWrite: (String) -> Unit) {
    val muted = WawasanTheme.colors.textMuted
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WawasanField(
            value = state.text,
            onValueChange = onWrite,
            label = stringResource(if (state.sent == null) R.string.message_label else R.string.message_another),
            minLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("message_text"),
        )
        EndsRow {
            Text(
                stringResource(R.string.message_hint),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                modifier = Modifier.weight(1f),
            )
            Text("${state.text.length}/${OrderMessageViewModel.MAX_LENGTH}", style = MaterialTheme.typography.bodySmall, color = muted)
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

private const val SENT = "sent"
private const val SAVED = "saved"

private fun OrderMessageDto.resultResId() = when (notification) {
    SENT -> R.string.message_result_sent
    SAVED -> R.string.message_result_saved
    else -> R.string.message_result_unknown
}

private fun OrderMessageDto.stateResId() = when (notification) {
    SENT -> R.string.message_state_sent
    SAVED -> R.string.message_state_saved
    else -> R.string.message_state_unknown
}
