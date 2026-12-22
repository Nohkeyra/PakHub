package com.example.feature.settings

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.designsystem.WawasanMonoValueRow
import com.example.core.designsystem.WawasanSectionHeader
import com.example.core.designsystem.WawasanStatusBadge
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.localization.AppLanguage
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.AuthenticatedSession
import com.example.ui.EnvironmentSnapshot
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.UncialAntiquaFontFamily
import com.example.ui.theme.WawasanTheme

@Composable
fun SettingsScreen(
    session: AuthenticatedSession,
    isSigningOut: Boolean,
    signOutAllError: Boolean,
    themeMode: AppThemeMode,
    language: AppLanguage,
    environment: EnvironmentSnapshot,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onReverifyRole: () -> Unit,
    onSignOutCurrentDevice: () -> Unit,
    onSignOutAllDevices: () -> Unit,
    onDismissSignOutAllError: () -> Unit,
    showEnvironment: Boolean,
    topContent: LazyListScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    var showLogoutAllDialog by remember { mutableStateOf(false) }

    if (showLogoutAllDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutAllDialog = false },
            title = { Text(text = stringResource(id = R.string.auth_sign_out_all_title)) },
            text = { Text(text = stringResource(id = R.string.auth_sign_out_all_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutAllDialog = false
                        onSignOutAllDevices()
                    },
                    modifier = Modifier.testTag("confirm_logout_all_button"),
                ) {
                    Text(
                        text = stringResource(id = R.string.action_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutAllDialog = false }) {
                    Text(text = stringResource(id = R.string.action_cancel))
                }
            },
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("settings_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(id = R.string.settings_title),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = UncialAntiquaFontFamily,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(id = R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WawasanTheme.colors.textMuted,
                    )
                }
            }

            topContent()

            // Account & Sign-Out Controls
            item {
                WawasanSectionHeader(
                    title = stringResource(id = R.string.settings_section_account),
                )
            }

            item {
                WawasanSurfaceCard {
                    Text(
                        text = session.displayName.ifBlank { session.email },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = session.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = WawasanTheme.colors.textMuted,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val roleTextRes = when (session.adminState) {
                            is AdminVerificationState.AdminVerified -> R.string.auth_role_admin
                            is AdminVerificationState.NotAdmin -> R.string.auth_role_member
                            is AdminVerificationState.BackendUnreachable -> R.string.auth_role_unreachable
                            else -> R.string.auth_role_verifying
                        }
                        WawasanStatusBadge(
                            text = stringResource(id = roleTextRes),
                            highlighted = session.adminState is AdminVerificationState.AdminVerified,
                        )
                        WawasanStatusBadge(
                            text = stringResource(
                                id = if (session.emailVerified) {
                                    R.string.auth_email_verified
                                } else {
                                    R.string.auth_email_unverified
                                },
                            ),
                        )
                    }

                    if (signOutAllError) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(id = R.string.auth_sign_out_all_failed),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onDismissSignOutAllError) {
                                    Text(text = stringResource(id = R.string.action_cancel))
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = WawasanTheme.colors.border,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onReverifyRole,
                            enabled = session.adminState !is AdminVerificationState.Verifying && !isSigningOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_reverify_role_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(text = stringResource(id = R.string.settings_verify_role_button))
                        }

                        Button(
                            onClick = onSignOutCurrentDevice,
                            enabled = !isSigningOut,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_sign_out_button"),
                        ) {
                            if (isSigningOut) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(text = stringResource(id = R.string.auth_sign_out))
                        }

                        if (session.adminState is AdminVerificationState.AdminVerified) {
                            OutlinedButton(
                                onClick = { showLogoutAllDialog = true },
                                enabled = !isSigningOut,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_sign_out_all_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Devices,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(text = stringResource(id = R.string.auth_sign_out_all))
                            }
                        }
                    }
                }
            }

            // Theme Mode Switcher
            item {
                WawasanSectionHeader(
                    title = stringResource(id = R.string.settings_section_appearance),
                )
            }

            item {
                WawasanSurfaceCard {
                    Text(
                        text = stringResource(id = R.string.settings_theme_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(id = R.string.settings_theme_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = WawasanTheme.colors.textMuted,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val modes = listOf(AppThemeMode.DARK, AppThemeMode.LIGHT)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { onSelectTheme(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = modes.size,
                                ),
                                modifier = Modifier.testTag(
                                    if (mode == AppThemeMode.DARK) "theme_dark_button" else "theme_light_button",
                                ),
                            ) {
                                Text(
                                    text = stringResource(
                                        id = if (mode == AppThemeMode.DARK) R.string.theme_dark else R.string.theme_light,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Language Switcher
            item {
                WawasanSectionHeader(
                    title = stringResource(id = R.string.settings_section_language),
                )
            }

            item {
                WawasanSurfaceCard {
                    Text(
                        text = stringResource(id = R.string.settings_language_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(id = R.string.settings_language_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = WawasanTheme.colors.textMuted,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val languages = listOf(AppLanguage.ENGLISH, AppLanguage.BAHASA_MELAYU)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        languages.forEachIndexed { index, lang ->
                            SegmentedButton(
                                selected = language == lang,
                                onClick = { onSelectLanguage(lang) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = languages.size,
                                ),
                                modifier = Modifier.testTag(
                                    if (lang == AppLanguage.ENGLISH) "language_en_button" else "language_ms_button",
                                ),
                            ) {
                                Text(
                                    text = stringResource(
                                        id = if (lang == AppLanguage.ENGLISH) R.string.language_en else R.string.language_ms,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            if (showEnvironment) {
            // Read-Only Production Targets
            item {
                WawasanSectionHeader(
                    title = stringResource(id = R.string.settings_section_environment),
                    trailing = {
                        WawasanStatusBadge(text = stringResource(id = R.string.status_read_only))
                    },
                )
            }

            item {
                WawasanSurfaceCard {
                    WawasanMonoValueRow(
                        label = stringResource(id = R.string.settings_package_label),
                        value = BuildConfig.APPLICATION_ID,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = WawasanTheme.colors.border,
                    )
                    WawasanMonoValueRow(
                        label = stringResource(id = R.string.settings_backend_label),
                        value = environment.backendBaseUrl,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = WawasanTheme.colors.border,
                    )
                    WawasanMonoValueRow(
                        label = stringResource(id = R.string.settings_firebase_label),
                        value = environment.firebaseProjectId,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = WawasanTheme.colors.border,
                    )
                    WawasanMonoValueRow(
                        label = stringResource(id = R.string.settings_database_label),
                        value = environment.firestoreDatabaseId,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = WawasanTheme.colors.border,
                    )
                    WawasanMonoValueRow(
                        label = stringResource(id = R.string.settings_version_label),
                        value = environment.buildStage,
                    )
                }
            }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}
