package com.example.feature.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BusyMark
import com.example.core.designsystem.Button
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.WawasanChip
import com.example.core.designsystem.WawasanField
import com.example.core.designsystem.WawasanTag
import com.example.core.designsystem.failureText
import com.example.data.remote.InvoiceEmailPreviewPayloadDto
import com.example.data.repository.CollectorSubmission
import com.example.domain.billing.FinanceEmail
import com.example.domain.billing.InvoiceRecipients
import com.example.domain.billing.PaymentReminder
import com.example.domain.model.OrderRecord
import com.example.ui.InvoiceEmailPreviewUiState
import com.example.ui.theme.asCode
import com.example.ui.theme.WawasanTheme

@Composable
fun AdminEmailPreviewDialog(
    state: InvoiceEmailPreviewUiState,
    defaultLang: String,
    onPreparePreview: (OrderRecord, InvoiceRecipients, String, String, CollectorSubmission) -> Unit,
    onInspectPdf: (OrderRecord, InvoiceEmailPreviewPayloadDto, String) -> Unit,
    onConfirmSend: (OrderRecord, InvoiceEmailPreviewPayloadDto) -> Unit,
    onDismiss: () -> Unit,
) {
    if (state is InvoiceEmailPreviewUiState.Idle) return

    val order = when (state) {
        is InvoiceEmailPreviewUiState.Form -> state.order
        is InvoiceEmailPreviewUiState.LoadingPreview -> state.order
        is InvoiceEmailPreviewUiState.ReadyToSend -> state.order
        is InvoiceEmailPreviewUiState.Sending -> state.order
        is InvoiceEmailPreviewUiState.Error -> state.order
        InvoiceEmailPreviewUiState.Idle -> return
    }

    var recipients by remember(order.id) { mutableStateOf(FinanceEmail.recipientsOf(order)) }
    var selectedLang by remember(order.id) { mutableStateOf(if (defaultLang == "en") "en" else "bm") }
    // Never the collector by itself: the admin first confirms that this order goes there.
    var submissionMode by remember(order.id, state.isReminder) { mutableStateOf(if (state.isReminder) PaymentReminder.MODE else "standard") }
    // A reminder opens prepared. The recipients are one press away.
    var isChangingRecipients by remember(order.id, state.isReminder) { mutableStateOf(false) }
    val showsForm = state is InvoiceEmailPreviewUiState.Form || state is InvoiceEmailPreviewUiState.Error ||
        (state is InvoiceEmailPreviewUiState.ReadyToSend && isChangingRecipients)
    var collector by remember(order.id) { mutableStateOf(CollectorSubmission()) }
    var leftOutFiles by remember(order.id) { mutableStateOf(emptyList<String>()) }
    val pickPdfs = rememberPdfPicker { picked ->
        val (files, leftOut) = addPdfs(collector.files, picked)
        collector = collector.copy(files = files)
        leftOutFiles = leftOut
    }

    AlertDialog(
        onDismissRequest = {
            if (state !is InvoiceEmailPreviewUiState.Sending) onDismiss()
        },
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Email,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = stringResource(id = if (state.isReminder) R.string.payment_reminder_title else R.string.admin_email_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when {
                    showsForm -> {
                        if (state is InvoiceEmailPreviewUiState.Error) {
                            ErrorNotice(failureText(state.failure))
                        }

                        Text(
                            text = order.documentReferenceLabel,
                            style = MaterialTheme.typography.labelLarge.asCode(),
                            color = MaterialTheme.colorScheme.primary,
                        )

                        InvoiceRecipientFields(
                            recipients = recipients,
                            hasCopy = submissionMode != "petronas_collector" && order.financeEmail.isNotBlank(),
                            onChange = { recipients = it },
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WawasanChip("BM", selectedLang == "bm", { selectedLang = "bm" }, isOnCard = true)
                            WawasanChip("EN", selectedLang == "en", { selectedLang = "en" }, isOnCard = true)
                        }

                        if (!state.isReminder) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WawasanChip(stringResource(id = R.string.admin_email_mode_standard), submissionMode == "standard", { submissionMode = "standard" }, isOnCard = true)
                                WawasanChip(stringResource(id = R.string.admin_email_mode_petronas), submissionMode == "petronas_collector", { submissionMode = "petronas_collector" }, isOnCard = true)
                            }
                        }
                        if (submissionMode == "petronas_collector") {
                            CollectorForm(
                                collector = collector,
                                leftOut = leftOutFiles,
                                onChange = { edited, leftOut ->
                                    collector = edited
                                    leftOutFiles = leftOut
                                },
                                onPick = pickPdfs,
                            )
                        }
                    }

                    state is InvoiceEmailPreviewUiState.LoadingPreview -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BusyMark()
                            Text(
                                text = stringResource(id = R.string.admin_email_preparing),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    state is InvoiceEmailPreviewUiState.ReadyToSend ||
                        state is InvoiceEmailPreviewUiState.Sending -> {
                        val preview = if (state is InvoiceEmailPreviewUiState.ReadyToSend) {
                            state.preview
                        } else {
                            (state as InvoiceEmailPreviewUiState.Sending).preview
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            preview.invoiceNumbers.forEach { no ->
                                WawasanTag(text = no, isMarked = true)
                            }
                            if (!preview.companyCode.isNullOrBlank()) {
                                WawasanTag(text = preview.companyCode)
                            }
                        }
                        Text(
                            text = "${stringResource(id = R.string.admin_email_recipient_label)}: ${preview.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!preview.cc.isNullOrBlank()) {
                            Text(
                                text = "${stringResource(id = R.string.admin_email_copy_sent_label)}: ${preview.cc}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (state.isReminder && state is InvoiceEmailPreviewUiState.ReadyToSend) {
                            TextButton(
                                onClick = { isChangingRecipients = true },
                                modifier = Modifier.offset(x = (-12).dp).testTag("payment_reminder_change_recipient"),
                            ) {
                                Text(text = stringResource(id = R.string.payment_reminder_change_recipient))
                            }
                        }
                        Text(
                            text = "${stringResource(id = R.string.admin_email_subject_label)}: ${preview.subject}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val kb = (preview.totalBytes / 1024L).coerceAtLeast(1L)
                        Text(
                            text = "${stringResource(id = R.string.admin_email_attachment_label)}: ${preview.filename} (${kb} KB)",
                            style = MaterialTheme.typography.bodySmall.asCode(),
                            color = WawasanTheme.colors.textMuted,
                        )
                        HorizontalDivider(color = WawasanTheme.colors.border)
                        Text(
                            text = preview.text.take(600),
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        SoftButton(
                            onClick = { onInspectPdf(order, preview, selectedLang) },
                            enabled = state !is InvoiceEmailPreviewUiState.Sending,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("email_preview_inspect_pdf_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(text = stringResource(id = R.string.admin_email_inspect_pdf))
                        }
                    }
                }
            }
        },
        confirmButton = {
            when {
                showsForm -> {
                    Button(
                        onClick = {
                            isChangingRecipients = false
                            onPreparePreview(order, recipients, selectedLang, submissionMode, collector)
                        },
                        enabled = recipients.to.contains("@") && (submissionMode != "petronas_collector" || collector.isConfirmed),
                        modifier = Modifier.testTag("email_preview_prepare_button"),
                    ) {
                        Text(text = stringResource(id = R.string.admin_email_prepare_button))
                    }
                }
                state is InvoiceEmailPreviewUiState.ReadyToSend -> {
                    Button(
                        onClick = { onConfirmSend(order, state.preview) },
                        modifier = Modifier.testTag("email_preview_confirm_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(text = stringResource(id = if (state.isReminder) R.string.payment_reminder_confirm else R.string.admin_email_confirm_send))
                    }
                }
                state is InvoiceEmailPreviewUiState.Sending -> {
                    Button(onClick = {}, enabled = false) {
                        BusyMark()
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(text = stringResource(id = R.string.admin_email_sending))
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = state !is InvoiceEmailPreviewUiState.Sending,
            ) {
                Text(text = stringResource(id = R.string.action_cancel))
            }
        },
    )
}

/** Who gets the invoice. The collector takes one address; a copy only makes sense beside a finance office. */
@Composable
internal fun InvoiceRecipientFields(recipients: InvoiceRecipients, hasCopy: Boolean, onChange: (InvoiceRecipients) -> Unit) {
    WawasanField(
        value = recipients.to,
        onValueChange = { onChange(recipients.copy(to = it)) },
        label = stringResource(id = R.string.admin_email_recipient_label),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth().testTag("email_preview_recipient_input"),
    )
    if (hasCopy) {
        WawasanField(
            value = recipients.cc,
            onValueChange = { onChange(recipients.copy(cc = it)) },
            label = stringResource(id = R.string.admin_email_copy_label),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth().testTag("email_preview_copy_input"),
        )
    }
}

@Composable
fun AdminWhatsappDialog(
    order: OrderRecord,
    defaultLang: String,
    onSend: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var phone by remember(order.id) { mutableStateOf(order.contact.trim()) }
    var lang by remember(order.id) { mutableStateOf(if (defaultLang == "en") "en" else "bm") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(id = R.string.admin_whatsapp_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = order.issuedInvoiceNumber.ifBlank { order.documentReferenceLabel },
                    style = MaterialTheme.typography.labelLarge.asCode(),
                    color = MaterialTheme.colorScheme.primary,
                )
                WawasanField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = stringResource(id = R.string.admin_whatsapp_phone_label),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whatsapp_phone_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WawasanChip("BM", lang == "bm", { lang = "bm" }, isOnCard = true)
                    WawasanChip("EN", lang == "en", { lang = "en" }, isOnCard = true)
                }
                Text(
                    text = stringResource(id = R.string.admin_whatsapp_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(phone.trim(), lang) },
                enabled = phone.count { it.isDigit() } >= 8,
                modifier = Modifier.testTag("whatsapp_confirm_send_button"),
            ) {
                Text(text = stringResource(id = R.string.admin_whatsapp_send_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = R.string.action_cancel))
            }
        },
    )
}
