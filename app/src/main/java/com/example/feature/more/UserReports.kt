package com.example.feature.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.diagnostics.SelfTest
import com.example.data.remote.DiagnosticReportsDto
import com.example.data.remote.StoredReportDto
import com.example.feature.diagnostics.ResultRow
import com.example.feature.diagnostics.checkName
import com.example.feature.diagnostics.codeWords
import com.example.feature.diagnostics.statusColor
import com.example.feature.diagnostics.statusWord
import com.example.ui.theme.WawasanTheme
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private fun appName(app: String) = if (app == "pakhub") "Wawasan✘Order" else "Wawasan Hub"

/** The server's UTC time in the phone's own time zone. */
private fun whenTaken(iso: String): String = runCatching {
    val read = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }
    SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(requireNotNull(read.parse(iso)))
}.getOrDefault(iso)

/** The self-tests people sent: what keeps failing, then each report, opened by a tap. */
@Composable
fun UserReports(answer: DiagnosticReportsDto) {
    var opened by rememberSaveable { mutableStateOf("") }
    val summary = answer.summary
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.selftest_reports),
            style = MaterialTheme.typography.labelLarge,
            color = WawasanTheme.colors.textMuted,
            modifier = Modifier.semantics { heading() },
        )
        if (answer.reports.isEmpty()) {
            ToolMessage(stringResource(R.string.selftest_reports_none))
        } else WawasanSurfaceCard(contentPadding = RowCardPadding) {
            Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.selftest_reports_count, summary.total, summary.withFailures),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (summary.failures.isNotEmpty()) {
                    Group(R.string.selftest_reports_recurring)
                    summary.failures.forEach { Count(checkName(it.id), "${it.count}×") }
                }
                Group(R.string.selftest_reports_versions)
                summary.versions.forEach {
                    Count(
                        "${appName(it.app)} ${it.version}",
                        "${it.withFailures}/${it.reports} ${stringResource(R.string.selftest_fail)}",
                    )
                }
                if (summary.errors.isNotEmpty()) {
                    Group(R.string.selftest_reports_errors)
                    summary.errors.forEach { Count("${checkName(it.id)}: ${codeWords(it.error)}", "${it.count}×") }
                }
            }
            answer.reports.forEach { report ->
                HorizontalDivider(color = WawasanTheme.colors.border)
                ReportRow(report, report.id == opened) { opened = if (opened == report.id) "" else report.id }
            }
        }
    }
}

@Composable
private fun Group(title: Int) = ToolMessage(stringResource(title))

@Composable
private fun Count(name: String, value: String) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ReportRow(report: StoredReportDto, isOpen: Boolean, onToggle: () -> Unit) {
    val failures = report.checks.count { it.status == SelfTest.FAIL }
    val warnings = report.checks.count { it.status == SelfTest.WARNING }
    val worst = when {
        failures > 0 -> SelfTest.FAIL
        warnings > 0 -> SelfTest.WARNING
        else -> SelfTest.PASS
    }
    val who = stringResource(if (report.role == "admin") R.string.selftest_reports_admin else R.string.selftest_reports_customer)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).heightIn(min = 48.dp).padding(vertical = 8.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(whenTaken(report.takenAt), style = MaterialTheme.typography.titleMedium)
                ToolMessage("$who · ${appName(report.app)} ${report.version} · ${report.model} · ${report.os}")
            }
            val count = if (failures > 0) failures else warnings
            Text(
                if (worst == SelfTest.PASS) stringResource(R.string.selftest_pass) else "$count ${stringResource(statusWord(worst))}",
                color = statusColor(worst),
            )
        }
        if (isOpen) report.checks.forEach { ResultRow(it) }
    }
}
