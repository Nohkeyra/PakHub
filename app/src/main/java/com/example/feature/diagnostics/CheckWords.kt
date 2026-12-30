package com.example.feature.diagnostics

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.core.designsystem.isEnglish
import com.example.core.diagnostics.SelfTest
import com.example.core.time.formatMoment
import com.example.data.remote.DiagnosticReportDto
import com.example.ui.theme.WawasanTheme

/** The words of a self-test, the same in a person's own test and in the admin's reports. */
private val NAMES = mapOf(
    "network" to R.string.selftest_network,
    "backend" to R.string.selftest_backend,
    "authentication" to R.string.selftest_authentication,
    "signin_service" to R.string.selftest_signin_service,
    "session" to R.string.selftest_session,
    "firebase" to R.string.selftest_cloud,
    "firestore" to R.string.selftest_data,
    "notifications" to R.string.selftest_notifications,
    "location" to R.string.selftest_location,
    "menu" to R.string.selftest_menu,
    "storage" to R.string.selftest_storage,
    "version" to R.string.selftest_version,
)

private val CODES = mapOf(
    "offline" to R.string.selftest_code_offline,
    "slow" to R.string.selftest_code_slow,
    "timeout" to R.string.selftest_code_timeout,
    SelfTest.NEEDS_SIGN_IN to R.string.selftest_code_needs_sign_in,
    "no-token" to R.string.selftest_code_sign_in,
    "admin-session-missing" to R.string.selftest_code_admin_session,
    "no-permission" to R.string.selftest_code_no_permission,
    "no-position" to R.string.selftest_code_no_position,
    "web" to R.string.selftest_code_web,
    "not-allowed" to R.string.selftest_code_not_allowed,
    "turned-off" to R.string.selftest_code_turned_off,
    "no-device-address" to R.string.selftest_code_reconnect,
    "server-none" to R.string.selftest_code_reconnect,
    "server-invalid" to R.string.selftest_code_reconnect,
    "not-confirmed" to R.string.selftest_code_not_confirmed,
    "other-device" to R.string.selftest_code_other_device,
    "empty" to R.string.selftest_code_empty_menu,
    "built-in-list" to R.string.selftest_code_backup_menu,
    "not-kept" to R.string.selftest_code_not_kept,
    "unknown" to R.string.selftest_code_unknown,
    "server-database" to R.string.selftest_code_server_data,
)

@Composable
fun checkName(id: String): String = NAMES[id]?.let { stringResource(it) } ?: id

@StringRes
fun statusWord(status: String): Int = when (status) {
    SelfTest.PASS -> R.string.selftest_pass
    SelfTest.FAIL -> R.string.selftest_fail
    SelfTest.WARNING -> R.string.selftest_warning
    else -> R.string.selftest_not_tested
}

@Composable
fun statusColor(status: String): Color = when (status) {
    SelfTest.PASS -> WawasanTheme.colors.statusSuccess
    SelfTest.FAIL -> MaterialTheme.colorScheme.error
    SelfTest.WARNING -> WawasanTheme.colors.statusWarning
    else -> WawasanTheme.colors.textMuted
}

@Composable
fun rowName(row: SelfTest.Row): String = row.ids.map { checkName(it) }.joinToString()

/** What a guest copies: the fields the admin's report has, in words, and nothing about the person. */
@Composable
fun resultText(report: DiagnosticReportDto): String {
    val rows = SelfTest.rows(report.checks).map { row ->
        val why = if (row.status != SelfTest.PASS && row.error.isNotBlank()) " (${codeWords(row.error)})" else ""
        "${rowName(row)}: ${stringResource(statusWord(row.status))}$why"
    }
    val head = listOf(
        "${stringResource(R.string.selftest_title)}: Wawasan✘Order ${report.version} (${report.platform})",
        "${report.model}, ${report.os}",
        formatMoment(report.takenAt, isEnglish()),
    )
    return (head + rows).joinToString("\n")
}

/** A code in plain words; one without words (such as "HTTP 503") stays as it is. */
@Composable
fun codeWords(code: String): String = when {
    code.startsWith("latest ") -> stringResource(R.string.selftest_code_latest, code.removePrefix("latest "))
    else -> CODES[code]?.let { stringResource(it) } ?: code
}
