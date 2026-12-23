package com.example.feature.billing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.failureText
import com.example.core.designsystem.WawasanSwitch
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.domain.billing.OrderPricing
import com.example.domain.billing.formatCents
import com.example.domain.model.OrderRecord
import com.example.feature.booking.BookingTextField
import com.example.feature.more.BusyButton
import com.example.feature.more.ConfirmDialog
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.ConsolidatedUiState
import com.example.ui.theme.WawasanTheme
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsolidatedScreen(
    orders: List<OrderRecord>,
    state: ConsolidatedUiState,
    onPreview: (orderIds: List<String>, address: String, lang: String, includeNotes: Boolean) -> Unit,
    onIssue: () -> Unit,
    onSelectionChanged: () -> Unit,
    onBack: () -> Unit,
) {
    val groups = remember(orders) { OrderPricing.consolidationGroups(orders) }
    var groupKey by rememberSaveable { mutableStateOf<String?>(null) }
    var excluded by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var address by rememberSaveable { mutableStateOf("") }
    var english by rememberSaveable { mutableStateOf(false) }
    var includeNotes by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }

    val group = groups.firstOrNull { it.first().id == groupKey }.orEmpty()
    val selected = group.filter { it.id !in excluded }
    val needsAddress = group.isNotEmpty() && OrderPricing.billingAddress(group.first()).isBlank()
    val totalCents = selected.sumOf { ((it.totalAmount ?: 0.0) * 100).roundToLong() }

    ToolScreen(
        title = stringResource(R.string.consolidated_title),
        subtitle = stringResource(R.string.consolidated_subtitle),
        onBack = onBack,
        bottomBar = if (group.isEmpty()) {
            null
        } else {
            {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.error?.let { ToolMessage(failureText(it), isError = true) }
                    if (state.previewed == null) {
                        BusyButton(
                            text = stringResource(R.string.consolidated_preview, formatCents(totalCents)),
                            enabled = selected.isNotEmpty() && (!needsAddress || address.isNotBlank()),
                            isBusy = state.isBusy,
                            onClick = {
                                onPreview(selected.map { it.id }, address, if (english) "en" else "bm", includeNotes)
                            },
                        )
                    } else {
                        BusyButton(
                            text = stringResource(R.string.consolidated_issue),
                            isBusy = state.isBusy,
                            onClick = { confirming = true },
                        )
                    }
                }
            }
        },
    ) {
        if (state.issuedNumbers.isNotEmpty()) {
            item {
                WawasanSurfaceCard {
                    Text(
                        stringResource(R.string.consolidated_done, state.issuedNumbers.joinToString(", ")),
                        style = MaterialTheme.typography.titleMedium,
                        color = WawasanTheme.colors.statusSuccess,
                    )
                }
            }
        }
        if (groups.isEmpty()) item { ToolMessage(stringResource(R.string.consolidated_empty)) }
        groups.forEach { members ->
            val first = members.first()
            val isOpen = first.id == groupKey
            item(key = "group_${first.id}") {
                WawasanSurfaceCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(isOpen, role = Role.RadioButton) {
                                if (!isOpen) address = ""
                                groupKey = first.id
                                excluded = emptyList()
                                onSelectionChanged()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = isOpen, onClick = null)
                        Column {
                            Text(
                                first.displayClientTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                stringResource(R.string.consolidated_group, members.size, first.name),
                                style = MaterialTheme.typography.bodySmall,
                                color = WawasanTheme.colors.textMuted,
                            )
                        }
                    }
                    if (isOpen) {
                        members.forEach { order ->
                            CheckRow(
                                label = "${order.displayEventDate} · ${order.documentReferenceLabel}",
                                value = order.displayTotalMyr,
                                checked = order.id !in excluded,
                                onChange = { on ->
                                    excluded = if (on) excluded - order.id else excluded + order.id
                                    onSelectionChanged()
                                },
                            )
                        }
                    }
                }
            }
        }
        if (group.isNotEmpty()) {
            item(key = "options") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (needsAddress) {
                        BookingTextField(
                            value = address,
                            onValueChange = { address = it; onSelectionChanged() },
                            label = stringResource(R.string.consolidated_address),
                            maxLength = 1000,
                            minLines = 2,
                        )
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(false to "Bahasa Melayu", true to "English").forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = english == mode,
                                onClick = { english = mode; onSelectionChanged() },
                                shape = SegmentedButtonDefaults.itemShape(index, 2),
                            ) { Text(label) }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(includeNotes, role = Role.Switch) { includeNotes = it; onSelectionChanged() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.consolidated_notes),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        WawasanSwitch(checked = includeNotes, onCheckedChange = null)
                    }
                }
            }
        }
    }

    if (confirming) {
        ConfirmDialog(
            title = stringResource(R.string.consolidated_confirm_title),
            body = stringResource(R.string.consolidated_confirm_body, selected.size, formatCents(totalCents)),
            confirm = stringResource(R.string.consolidated_issue),
            onConfirm = onIssue,
            onDismiss = { confirming = false },
        )
    }
}

@Composable
private fun CheckRow(label: String, value: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(value, color = MaterialTheme.colorScheme.onSurface)
    }
}
