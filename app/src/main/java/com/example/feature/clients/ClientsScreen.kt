package com.example.feature.clients

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.WawasanSectionHeader
import com.example.core.designsystem.WawasanStatusBadge
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.domain.model.CompanyPresetRecord
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.domain.model.UserProfileRecord
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WawasanTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientsScreen(
    isAdmin: Boolean,
    presetsState: LiveDataState<List<CompanyPresetRecord>>,
    profileState: LiveDataState<UserProfileRecord?>,
    ordersState: LiveDataState<List<OrderRecord>>,
    onRetrySync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf<CompanyPresetRecord?>(null) }

    val orderCountsByCompany = remember(ordersState) {
        val orders = (ordersState as? LiveDataState.Ready)?.data.orEmpty()
        orders.groupingBy { it.to.trim().lowercase() }.eachCount()
    }

    val filteredPresets = remember(presetsState, searchQuery) {
        val all = (presetsState as? LiveDataState.Ready)?.data.orEmpty()
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) {
            all
        } else {
            all.filter { preset ->
                preset.displayTitle.lowercase().contains(q) ||
                    preset.companyName.lowercase().contains(q) ||
                    preset.companyCode.lowercase().contains(q) ||
                    preset.contactName.lowercase().contains(q) ||
                    preset.department.lowercase().contains(q)
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("clients_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(id = R.string.clients_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(id = R.string.clients_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WawasanTheme.colors.textMuted,
                    )
                }
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(
                            id = if (isAdmin) {
                                R.string.clients_admin_scope_note
                            } else {
                                R.string.clients_member_scope_note
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = WawasanTheme.colors.textMuted,
                    )
                }
            }

            val profile = (profileState as? LiveDataState.Ready)?.data
            if (profile != null && (profile.company.isNotBlank() || profile.companyCode.isNotBlank())) {
                item {
                    WawasanSectionHeader(title = stringResource(id = R.string.clients_section_my_profile))
                }
                item {
                    WawasanSurfaceCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = WawasanTheme.colors.accentSoft,
                                modifier = Modifier.size(42.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.PersonOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = profile.company.ifBlank { profile.name },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (profile.billingAddress.isNotBlank()) {
                                    Text(
                                        text = profile.billingAddress,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WawasanTheme.colors.textMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (profile.companyCode.isNotBlank()) {
                                WawasanStatusBadge(
                                    text = profile.companyCode,
                                    highlighted = true,
                                )
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clients_search_input"),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = WawasanTheme.colors.textMuted,
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(id = R.string.documents_detail_close),
                                )
                            }
                        }
                    },
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.clients_search_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = WawasanTheme.colors.border,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            }

            item {
                WawasanSectionHeader(title = stringResource(id = R.string.clients_section_directory))
            }

            when (presetsState) {
                LiveDataState.Loading -> {
                    item {
                        WawasanSurfaceCard {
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
                                    text = stringResource(id = R.string.clients_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WawasanTheme.colors.textMuted,
                                )
                            }
                        }
                    }
                }

                is LiveDataState.Error -> {
                    item {
                        WawasanSurfaceCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                    Text(
                                        text = stringResource(
                                            id = if (presetsState.permissionDenied) {
                                                R.string.clients_error_permission
                                            } else {
                                                R.string.clients_error_generic
                                            },
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                TextButton(onClick = onRetrySync) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(text = stringResource(id = R.string.action_retry))
                                }
                            }
                        }
                    }
                }

                is LiveDataState.Ready -> {
                    if (filteredPresets.isEmpty()) {
                        item {
                            WawasanSurfaceCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Business,
                                        contentDescription = null,
                                        tint = WawasanTheme.colors.textMuted,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Text(
                                        text = stringResource(id = R.string.clients_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(id = R.string.clients_empty_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WawasanTheme.colors.textMuted,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredPresets, key = { it.id }) { preset ->
                            val linkedOrders = orderCountsByCompany[preset.companyName.trim().lowercase()] ?: 0
                            WawasanSurfaceCard(
                                onClick = { selectedPreset = preset },
                                modifier = Modifier.testTag("client_preset_card_${preset.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = WawasanTheme.colors.accentSoft,
                                        modifier = Modifier.size(42.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Business,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = preset.displayTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (preset.companyName.isNotBlank() && preset.companyName != preset.displayTitle) {
                                            Text(
                                                text = preset.companyName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WawasanTheme.colors.textMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (preset.contactName.isNotBlank()) {
                                            Text(
                                                text = preset.contactName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WawasanTheme.colors.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (preset.hasFourDigitCode) {
                                                WawasanStatusBadge(
                                                    text = preset.companyCode,
                                                    highlighted = true,
                                                )
                                            }
                                            if (linkedOrders > 0) {
                                                WawasanStatusBadge(
                                                    text = stringResource(
                                                        id = R.string.clients_orders_count_format,
                                                        linkedOrders,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(id = R.string.clients_spec_code),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                )
            }
        }
    }

    val presetForSheet = selectedPreset
    if (presetForSheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedPreset = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = presetForSheet.displayTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (presetForSheet.companyName.isNotBlank()) {
                    Text(
                        text = presetForSheet.companyName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WawasanTheme.colors.textMuted,
                    )
                }
                HorizontalDivider(color = WawasanTheme.colors.border)
                if (presetForSheet.hasFourDigitCode) {
                    PresetDetailRow(
                        label = stringResource(id = R.string.clients_code_label),
                        value = presetForSheet.companyCode,
                        mono = true,
                    )
                }
                val dept = listOf(presetForSheet.department, presetForSheet.division)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (dept.isNotBlank()) {
                    PresetDetailRow(
                        label = stringResource(id = R.string.clients_detail_department),
                        value = dept,
                    )
                }
                if (presetForSheet.billingAddress.isNotBlank()) {
                    PresetDetailRow(
                        label = stringResource(id = R.string.clients_detail_billing),
                        value = presetForSheet.billingAddress,
                    )
                }
                if (presetForSheet.deliveryAddress.isNotBlank()) {
                    PresetDetailRow(
                        label = stringResource(id = R.string.clients_detail_delivery),
                        value = presetForSheet.deliveryAddress,
                    )
                }
                val contactLine = listOf(
                    presetForSheet.contactName,
                    presetForSheet.contactPhone,
                    presetForSheet.contactEmail,
                ).filter { it.isNotBlank() }.joinToString("\n")
                if (contactLine.isNotBlank()) {
                    PresetDetailRow(
                        label = stringResource(id = R.string.clients_detail_contact),
                        value = contactLine,
                    )
                }
                TextButton(
                    onClick = { selectedPreset = null },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(text = stringResource(id = R.string.documents_detail_close))
                }
            }
        }
    }
}

@Composable
private fun PresetDetailRow(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = WawasanTheme.colors.textMuted,
        )
        Text(
            text = value,
            style = if (mono) {
                MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
