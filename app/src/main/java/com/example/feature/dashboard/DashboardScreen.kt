package com.example.feature.dashboard

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.WawasanBrandEmblem
import com.example.core.designsystem.WawasanSectionHeader
import com.example.core.designsystem.WawasanStatusBadge
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.WawasanWordmark
import com.example.core.localization.AppLanguage
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.AuthenticatedSession
import com.example.domain.model.BackendHealthState
import com.example.domain.model.DashboardSummary
import com.example.domain.model.LiveDataState
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.OrderRecord
import com.example.domain.model.formatMyr
import com.example.feature.documents.OrderDocumentCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WawasanTheme
import androidx.compose.ui.text.font.FontWeight

@Composable
fun DashboardScreen(
    session: AuthenticatedSession,
    backendHealth: BackendHealthState,
    ordersState: LiveDataState<List<OrderRecord>>,
    summary: DashboardSummary,
    unreviewedAdviceCount: Int,
    themeMode: AppThemeMode,
    language: AppLanguage,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onRetryVerifyRole: () -> Unit,
    onCheckBackendHealth: () -> Unit,
    onOpenOfficialPdf: (OrderRecord, OfficialPdfType, String) -> Unit,
    onNavigateDocuments: () -> Unit,
    onNavigateClients: () -> Unit,
    onNavigatePaymentAdvice: () -> Unit,
    onNavigateSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                DashboardHeader(
                    themeMode = themeMode,
                    language = language,
                    onToggleTheme = onToggleTheme,
                    onToggleLanguage = onToggleLanguage,
                )
            }

            // Authenticated Session & Live Role Verification Card
            item {
                WawasanSectionHeader(
                    title = stringResource(id = R.string.dashboard_section_session),
                )
            }

            item {
                SessionStatusCard(
                    session = session,
                    onRetryVerifyRole = onRetryVerifyRole,
                )
            }

            // Live Render Health Card
            item {
                BackendHealthCard(
                    health = backendHealth,
                    onCheckHealth = onCheckBackendHealth,
                )
            }

            // Phase 2 Live Summary KPIs
            item {
                WawasanSectionHeader(
                    title = stringResource(id = R.string.dashboard_section_kpis),
                )
            }

            item {
                LiveKpiGrid(
                    ordersState = ordersState,
                    summary = summary,
                )
            }

            // Recent Orders (live from Firestore)
            item {
                WawasanSectionHeader(
                    title = stringResource(id = R.string.dashboard_section_recent),
                    trailing = {
                        TextButton(onClick = onNavigateDocuments) {
                            Text(text = stringResource(id = R.string.dashboard_see_all))
                        }
                    },
                )
            }

            item {
                val defaultPdfLang = if (language == AppLanguage.ENGLISH) "en" else "bm"
                when (ordersState) {
                    LiveDataState.Loading -> {
                        WawasanSurfaceCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(id = R.string.documents_loading),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WawasanTheme.colors.textMuted,
                                )
                            }
                        }
                    }
                    is LiveDataState.Error -> {
                        WawasanSurfaceCard {
                            Text(
                                text = stringResource(
                                    id = if (ordersState.permissionDenied) {
                                        R.string.documents_error_permission
                                    } else {
                                        R.string.documents_error_generic
                                    },
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    is LiveDataState.Ready -> {
                        if (summary.recentOrders.isEmpty()) {
                            WawasanSurfaceCard {
                                Text(
                                    text = stringResource(id = R.string.dashboard_recent_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WawasanTheme.colors.textMuted,
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                summary.recentOrders.take(4).forEach { order ->
                                    OrderDocumentCard(
                                        order = order,
                                        onClick = onNavigateDocuments,
                                        onQuickPdf = { docType ->
                                            onOpenOfficialPdf(order, docType, defaultPdfLang)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Phase 2 Banner Text
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(id = R.string.dashboard_greeting),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(id = R.string.dashboard_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WawasanTheme.colors.textMuted,
                    )
                }
            }

            // Planned Feature Modules
            item {
                WawasanSectionHeader(
                    title = stringResource(id = R.string.dashboard_section_modules),
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ModulePreviewCard(
                        icon = Icons.Outlined.ReceiptLong,
                        title = stringResource(id = R.string.module_invoices_title),
                        subtitle = stringResource(id = R.string.module_invoices_subtitle),
                        statusLabel = stringResource(id = R.string.status_server_controlled),
                        onClick = onNavigateDocuments,
                        testTag = "module_invoices_card",
                    )
                    ModulePreviewCard(
                        icon = Icons.Outlined.RequestQuote,
                        title = stringResource(id = R.string.module_quotations_title),
                        subtitle = stringResource(id = R.string.module_quotations_subtitle),
                        statusLabel = stringResource(id = R.string.status_connected),
                        onClick = onNavigateDocuments,
                        testTag = "module_quotations_card",
                    )
                    ModulePreviewCard(
                        icon = Icons.Outlined.Business,
                        title = stringResource(id = R.string.module_petronas_title),
                        subtitle = stringResource(id = R.string.module_petronas_subtitle),
                        statusLabel = stringResource(id = R.string.status_server_controlled),
                        onClick = onNavigateClients,
                        testTag = "module_petronas_card",
                    )
                    if (session.adminState is AdminVerificationState.AdminVerified) {
                        ModulePreviewCard(
                            icon = Icons.Outlined.MarkEmailRead,
                            title = stringResource(id = R.string.advice_module_title),
                            subtitle = stringResource(id = R.string.advice_module_subtitle),
                            statusLabel = if (unreviewedAdviceCount > 0) {
                                stringResource(id = R.string.advice_unreviewed_count_format, unreviewedAdviceCount)
                            } else {
                                stringResource(id = R.string.status_connected)
                            },
                            onClick = onNavigatePaymentAdvice,
                            testTag = "module_payment_advice_card",
                        )
                    }
                    ModulePreviewCard(
                        icon = Icons.Outlined.AdminPanelSettings,
                        title = stringResource(id = R.string.module_admin_title),
                        subtitle = stringResource(id = R.string.module_admin_subtitle),
                        statusLabel = stringResource(id = R.string.status_connected),
                        onClick = onNavigateSettings,
                        testTag = "module_admin_card",
                    )
                }
            }

            // Production Guardrails
            item {
                WawasanSurfaceCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(id = R.string.scope_notice_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    GuardrailBullet(text = stringResource(id = R.string.scope_rule_no_receipts))
                    Spacer(modifier = Modifier.height(8.dp))
                    GuardrailBullet(text = stringResource(id = R.string.scope_rule_no_local_logic))
                    Spacer(modifier = Modifier.height(8.dp))
                    GuardrailBullet(text = stringResource(id = R.string.scope_rule_existing_system))
                }
            }

            // Readiness Checklist
            item {
                WawasanSectionHeader(
                    title = stringResource(id = R.string.dashboard_section_readiness),
                )
            }

            item {
                WawasanSurfaceCard {
                    ReadinessRow(
                        icon = Icons.Outlined.VerifiedUser,
                        title = stringResource(id = R.string.readiness_firebase_title),
                        description = stringResource(id = R.string.readiness_firebase_desc),
                        badgeText = stringResource(id = R.string.status_connected),
                        highlighted = true,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = WawasanTheme.colors.border,
                    )
                    ReadinessRow(
                        icon = Icons.Outlined.CloudDone,
                        title = stringResource(id = R.string.readiness_api_title),
                        description = stringResource(id = R.string.readiness_api_desc),
                        badgeText = stringResource(id = R.string.status_connected),
                        highlighted = true,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = WawasanTheme.colors.border,
                    )
                    ReadinessRow(
                        icon = Icons.Outlined.CheckCircle,
                        title = stringResource(id = R.string.readiness_auth_title),
                        description = stringResource(id = R.string.readiness_auth_desc),
                        badgeText = stringResource(id = R.string.status_phase_1),
                        highlighted = true,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = WawasanTheme.colors.border,
                    )
                    ReadinessRow(
                        icon = Icons.Outlined.CheckCircle,
                        title = stringResource(id = R.string.readiness_firestore_title),
                        description = stringResource(id = R.string.readiness_firestore_desc),
                        badgeText = stringResource(id = R.string.status_phase_2),
                        highlighted = true,
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun LiveKpiGrid(
    ordersState: LiveDataState<List<OrderRecord>>,
    summary: DashboardSummary,
) {
    val isReady = ordersState is LiveDataState.Ready
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KpiCard(
                label = stringResource(id = R.string.dashboard_kpi_orders),
                value = if (isReady) summary.totalOrders.toString() else "—",
                sublabel = null,
                modifier = Modifier.weight(1f),
            )
            KpiCard(
                label = stringResource(id = R.string.dashboard_kpi_active),
                value = if (isReady) summary.activeOrders.toString() else "—",
                sublabel = null,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KpiCard(
                label = stringResource(id = R.string.dashboard_kpi_invoices),
                value = if (isReady) summary.issuedInvoicesCount.toString() else "—",
                sublabel = if (isReady && summary.unpaidInvoicesCount > 0) {
                    stringResource(id = R.string.dashboard_kpi_unpaid_format, summary.unpaidInvoicesCount)
                } else {
                    null
                },
                modifier = Modifier.weight(1f),
            )
            KpiCard(
                label = stringResource(id = R.string.dashboard_kpi_billed),
                value = if (isReady) formatMyr(summary.totalBilledMyr) else "—",
                sublabel = null,
                highlight = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    sublabel: String?,
    highlight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    WawasanSurfaceCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = WawasanTheme.colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (sublabel != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = WawasanTheme.colors.accentSoftContent,
            )
        }
    }
}

@Composable
private fun SessionStatusCard(
    session: AuthenticatedSession,
    onRetryVerifyRole: () -> Unit,
) {
    WawasanSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = WawasanTheme.colors.accentSoft,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(
                        id = R.string.dashboard_welcome_format,
                        session.displayName.ifBlank { session.email },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = session.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (val state = session.adminState) {
                is AdminVerificationState.Idle,
                is AdminVerificationState.Verifying -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(id = R.string.auth_role_verifying),
                        style = MaterialTheme.typography.bodySmall,
                        color = WawasanTheme.colors.textMuted,
                    )
                }
                is AdminVerificationState.AdminVerified -> {
                    WawasanStatusBadge(
                        text = stringResource(
                            id = if (state.claimsRefreshed) {
                                R.string.auth_role_admin_claims_refreshed
                            } else {
                                R.string.auth_role_admin
                            },
                        ),
                        highlighted = true,
                    )
                }
                is AdminVerificationState.NotAdmin -> {
                    WawasanStatusBadge(text = stringResource(id = R.string.auth_role_member))
                }
                is AdminVerificationState.BackendUnreachable -> {
                    WawasanStatusBadge(text = stringResource(id = R.string.auth_role_unreachable))
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (session.adminState is AdminVerificationState.BackendUnreachable ||
                session.adminState is AdminVerificationState.NotAdmin
            ) {
                TextButton(
                    onClick = onRetryVerifyRole,
                    modifier = Modifier.testTag("retry_verify_role_button"),
                ) {
                    Text(text = stringResource(id = R.string.action_retry))
                }
            }
        }
        when (session.adminState) {
            is AdminVerificationState.NotAdmin -> {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(id = R.string.auth_role_member_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
            }
            is AdminVerificationState.BackendUnreachable -> {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(id = R.string.auth_role_unreachable_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
            }
            else -> Unit
        }
    }
}

@Composable
private fun BackendHealthCard(
    health: BackendHealthState,
    onCheckHealth: () -> Unit,
) {
    val (icon, textRes, highlighted) = when (health) {
        BackendHealthState.Unknown -> Triple(Icons.Outlined.Refresh, R.string.health_unknown, false)
        BackendHealthState.Checking -> Triple(Icons.Outlined.Refresh, R.string.health_checking, false)
        is BackendHealthState.Healthy -> if (health.databaseConnected) {
            Triple(Icons.Outlined.CloudDone, R.string.health_ok, true)
        } else {
            Triple(Icons.Outlined.CloudOff, R.string.health_ok_db_issue, false)
        }
        BackendHealthState.Unavailable -> Triple(Icons.Outlined.CloudOff, R.string.health_unavailable, false)
    }

    WawasanSurfaceCard(
        onClick = onCheckHealth,
        modifier = Modifier.testTag("check_backend_health_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (health is BackendHealthState.Checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) {
                        WawasanTheme.colors.statusSuccess
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.health_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(id = textRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
            }
            WawasanStatusBadge(
                text = stringResource(id = R.string.action_check_backend),
                highlighted = highlighted,
            )
        }
    }
}

@Composable
private fun DashboardHeader(
    themeMode: AppThemeMode,
    language: AppLanguage,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WawasanBrandEmblem(size = 54.dp)
        WawasanWordmark(
            subtitle = stringResource(id = R.string.brand_tagline),
            modifier = Modifier.weight(1f),
        )
        Surface(
            onClick = onToggleLanguage,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, WawasanTheme.colors.border),
            modifier = Modifier.testTag("header_language_toggle"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Language,
                    contentDescription = stringResource(id = R.string.action_toggle_language),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (language == AppLanguage.ENGLISH) {
                        stringResource(id = R.string.language_short_en)
                    } else {
                        stringResource(id = R.string.language_short_ms)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, WawasanTheme.colors.border),
        ) {
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("header_theme_toggle"),
            ) {
                Icon(
                    imageVector = if (themeMode == AppThemeMode.DARK) {
                        Icons.Outlined.LightMode
                    } else {
                        Icons.Outlined.DarkMode
                    },
                    contentDescription = stringResource(id = R.string.action_toggle_theme),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ModulePreviewCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    statusLabel: String,
    onClick: () -> Unit,
    testTag: String,
) {
    WawasanSurfaceCard(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = WawasanTheme.colors.accentSoft,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = WawasanTheme.colors.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        WawasanStatusBadge(text = statusLabel)
    }
}

@Composable
private fun GuardrailBullet(text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = WawasanTheme.colors.textMuted,
        )
    }
}

@Composable
private fun ReadinessRow(
    icon: ImageVector,
    title: String,
    description: String,
    badgeText: String,
    highlighted: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) WawasanTheme.colors.statusSuccess else MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = WawasanTheme.colors.textMuted,
            )
        }
        WawasanStatusBadge(text = badgeText, highlighted = highlighted)
    }
}
