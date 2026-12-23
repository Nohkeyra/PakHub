package com.example.feature.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import com.example.core.designsystem.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.core.designsystem.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.WawasanStatusBadge
import com.example.core.designsystem.failureText
import com.example.data.remote.InvoiceEmailPreviewPayloadDto
import com.example.domain.model.OrderRecord
import com.example.ui.InvoiceEmailPreviewUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WawasanTheme
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import com.example.data.local.WhatsappSendLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun AdminEmailPreviewDialog(
    state: InvoiceEmailPreviewUiState,
    defaultLang: String,
    onPreparePreview: (OrderRecord, String, String, String) -> Unit,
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

    var recipientEmail by remember(order.id) { mutableStateOf(order.email.trim()) }
    var selectedLang by remember(order.id) { mutableStateOf(if (defaultLang == "en") "en" else "bm") }
    var submissionMode by remember(order.id) {
        mutableStateOf(
            if (order.hasValidPetronasCodeFormat) "petronas_collector" else "standard",
        )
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
                text = stringResource(id = R.string.admin_email_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (state) {
                    is InvoiceEmailPreviewUiState.Form,
                    is InvoiceEmailPreviewUiState.Error -> {
                        if (state is InvoiceEmailPreviewUiState.Error) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = failureText(state.failure),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        Text(
                            text = order.documentReferenceLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )

                        OutlinedTextField(
                            value = recipientEmail,
                            onValueChange = { recipientEmail = it },
                            label = { Text(stringResource(id = R.string.admin_email_recipient_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("email_preview_recipient_input"),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedLang == "bm",
                                onClick = { selectedLang = "bm" },
                                label = { Text("BM") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WawasanTheme.colors.accentSoft,
                                    selectedLabelColor = WawasanTheme.colors.accentSoftContent,
                                ),
                            )
                            FilterChip(
                                selected = selectedLang == "en",
                                onClick = { selectedLang = "en" },
                                label = { Text("EN") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WawasanTheme.colors.accentSoft,
                                    selectedLabelColor = WawasanTheme.colors.accentSoftContent,
                                ),
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = submissionMode == "standard",
                                onClick = { submissionMode = "standard" },
                                label = { Text(stringResource(id = R.string.admin_email_mode_standard)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WawasanTheme.colors.accentSoft,
                                    selectedLabelColor = WawasanTheme.colors.accentSoftContent,
                                ),
                            )
                            FilterChip(
                                selected = submissionMode == "petronas_collector",
                                onClick = { submissionMode = "petronas_collector" },
                                label = { Text(stringResource(id = R.string.admin_email_mode_petronas)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WawasanTheme.colors.accentSoft,
                                    selectedLabelColor = WawasanTheme.colors.accentSoftContent,
                                ),
                            )
                        }
                    }

                    is InvoiceEmailPreviewUiState.LoadingPreview -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(id = R.string.admin_email_preparing),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    is InvoiceEmailPreviewUiState.ReadyToSend,
                    is InvoiceEmailPreviewUiState.Sending -> {
                        val preview = if (state is InvoiceEmailPreviewUiState.ReadyToSend) {
                            state.preview
                        } else {
                            (state as InvoiceEmailPreviewUiState.Sending).preview
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            preview.invoiceNumbers.forEach { no ->
                                WawasanStatusBadge(text = no, highlighted = true)
                            }
                            if (!preview.companyCode.isNullOrBlank()) {
                                WawasanStatusBadge(text = preview.companyCode)
                            }
                        }
                        Text(
                            text = "${stringResource(id = R.string.admin_email_recipient_label)}: ${preview.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${stringResource(id = R.string.admin_email_subject_label)}: ${preview.subject}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val kb = (preview.totalBytes / 1024L).coerceAtLeast(1L)
                        Text(
                            text = "${stringResource(id = R.string.admin_email_attachment_label)}: ${preview.filename} (${kb} KB)",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = WawasanTheme.colors.textMuted,
                        )
                        HorizontalDivider(color = WawasanTheme.colors.border)
                        Text(
                            text = preview.text.take(600),
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { onInspectPdf(order, preview, selectedLang) },
                            enabled = state !is InvoiceEmailPreviewUiState.Sending,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("email_preview_inspect_pdf_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(text = stringResource(id = R.string.admin_email_inspect_pdf))
                        }
                    }

                    InvoiceEmailPreviewUiState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            when (state) {
                is InvoiceEmailPreviewUiState.Form,
                is InvoiceEmailPreviewUiState.Error -> {
                    Button(
                        onClick = { onPreparePreview(order, recipientEmail, selectedLang, submissionMode) },
                        enabled = recipientEmail.contains("@"),
                        modifier = Modifier.testTag("email_preview_prepare_button"),
                    ) {
                        Text(text = stringResource(id = R.string.admin_email_prepare_button))
                    }
                }
                is InvoiceEmailPreviewUiState.ReadyToSend -> {
                    Button(
                        onClick = { onConfirmSend(order, state.preview) },
                        modifier = Modifier.testTag("email_preview_confirm_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = stringResource(id = R.string.admin_email_confirm_send))
                    }
                }
                is InvoiceEmailPreviewUiState.Sending -> {
                    Button(onClick = {}, enabled = false) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(text = stringResource(id = R.string.admin_email_sending))
                    }
                }
                else -> Unit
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

@Composable
fun AdminWhatsappDialog(
    order: OrderRecord,
    defaultLang: String,
    onSend: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var phone by remember(order.id) { mutableStateOf(order.contact.trim()) }
    var lang by remember(order.id) { mutableStateOf(if (defaultLang == "en") "en" else "bm") }
    // The server keeps no record of WhatsApp sends and does not drop a repeat, so the phone warns.
    val context = LocalContext.current
    val earlier = remember(order.id) { WhatsappSendLog.lastFor(context, order.id) }
    var checked by remember(order.id) { mutableStateOf(false) }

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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = order.issuedInvoiceNumber.ifBlank { order.documentReferenceLabel },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(id = R.string.admin_whatsapp_phone_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whatsapp_phone_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = lang == "bm",
                        onClick = { lang = "bm" },
                        label = { Text("BM") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WawasanTheme.colors.accentSoft,
                            selectedLabelColor = WawasanTheme.colors.accentSoftContent,
                        ),
                    )
                    FilterChip(
                        selected = lang == "en",
                        onClick = { lang = "en" },
                        label = { Text("EN") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WawasanTheme.colors.accentSoft,
                            selectedLabelColor = WawasanTheme.colors.accentSoftContent,
                        ),
                    )
                }
                Text(
                    text = stringResource(id = R.string.admin_whatsapp_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
                if (earlier != null) {
                    Text(
                        text = when (earlier.state) {
                            WhatsappSendLog.State.SENT ->
                                stringResource(R.string.whatsapp_sent_before, malaysiaTime(earlier.atMillis))
                            WhatsappSendLog.State.UNCERTAIN -> stringResource(R.string.whatsapp_uncertain_before)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("whatsapp_sent_before"),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { checked = it })
                            .testTag("whatsapp_send_again"),
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Text(
                            text = stringResource(R.string.whatsapp_send_again),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(phone.trim(), lang) },
                enabled = phone.count { it.isDigit() } >= 8 && (earlier == null || checked),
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

private fun malaysiaTime(millis: Long): String =
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT)
        .apply { timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur") }
        .format(Date(millis))
