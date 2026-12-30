package com.example.feature.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.background.WawasanWork
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.announced
import com.example.core.diagnostics.Delivery
import com.example.core.diagnostics.SelfTest
import com.example.data.remote.CheckResultDto
import com.example.data.remote.DiagnosticReportDto
import com.example.di.AppContainer
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.launch

/** Where a finished report stands. */
enum class ReportState { SENDING, DELIVERED, PENDING, REJECTED }

private val WAITS = listOf(2_000L, 6_000L)

/** The self-test anyone can run, the same as "App diagnostics" in Pu. [uid] is null for a guest, who copies the result. */
@Composable
fun SelfTestScreen(container: AppContainer, uid: String?, onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var results by remember { mutableStateOf<List<CheckResultDto>>(emptyList()) }
    var isRunning by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<ReportState?>(null) }
    var toCopy by remember { mutableStateOf<DiagnosticReportDto?>(null) }

    suspend fun send() {
        report = ReportState.SENDING
        report = when (container.reportOutbox.flush(WAITS)) {
            Delivery.PENDING -> ReportState.PENDING.also { WawasanWork.sendReports(context) }
            Delivery.REJECTED -> ReportState.REJECTED
            // Null: the background worker had already sent it.
            else -> ReportState.DELIVERED
        }
    }

    val ids = if (uid == null) SelfTest.GUEST_IDS else SelfTest.IDS
    SelfTestContent(
        results = results,
        isRunning = isRunning,
        report = report,
        onRun = {
            isRunning = true
            report = null
            toCopy = null
            results = emptyList()
            scope.launch {
                val done = SelfTest.run(container.selfTestChecks(isGuest = uid == null), ids) { results = results + it }
                isRunning = false
                if (uid == null) {
                    toCopy = buildReport(done)
                    return@launch
                }
                container.reportOutbox.add(uid, buildReport(done))
                // Should the app be closed while it sends, the report still goes out.
                WawasanWork.sendReports(context, afterSeconds = 60)
                send()
            }
        },
        onResend = { scope.launch { send() } },
        onBack = onBack,
        isGuest = uid == null,
        toCopy = toCopy,
    )
}

@Composable
fun SelfTestContent(
    results: List<CheckResultDto>,
    isRunning: Boolean,
    report: ReportState?,
    onRun: () -> Unit,
    onResend: () -> Unit,
    onBack: () -> Unit,
    isGuest: Boolean = false,
    /** A guest's finished result: it goes nowhere by itself. */
    toCopy: DiagnosticReportDto? = null,
) {
    val ids = if (isGuest) SelfTest.GUEST_IDS else SelfTest.IDS
    val listed = ids.mapNotNull { id -> results.firstOrNull { it.id == id } }
    val rows = SelfTest.rows(listed)
    ToolScreen(
        title = stringResource(R.string.selftest_title),
        onBack = onBack,
        modifier = Modifier.testTag("self_test_screen"),
        bottomBar = {
            BusyButton(
                stringResource(R.string.selftest_run),
                isBusy = isRunning,
                enabled = report != ReportState.SENDING,
                onClick = onRun,
            )
        },
    ) {
        item { ToolMessage(stringResource(if (isGuest) R.string.selftest_disclosure_guest else R.string.selftest_disclosure)) }
        if (!isRunning && listed.size == ids.size) item { Summary(rows) }
        toCopy?.let { item { CopyResult(it) } }
        report?.let { state ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (state) {
                        ReportState.SENDING -> ToolMessage(stringResource(R.string.selftest_sending), Modifier.announced())
                        ReportState.DELIVERED -> ToolMessage(stringResource(R.string.selftest_delivered), Modifier.announced())
                        ReportState.PENDING -> {
                            ErrorNotice(stringResource(R.string.selftest_pending))
                            SoftButton(onClick = onResend, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.selftest_resend))
                            }
                        }
                        ReportState.REJECTED -> ErrorNotice(stringResource(R.string.selftest_rejected))
                    }
                }
            }
        }
        if (listed.isNotEmpty()) {
            item {
                WawasanSurfaceCard(contentPadding = RowCardPadding) {
                    rows.forEachIndexed { index, row ->
                        if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
                        ResultRow(rowName(row), row.status, row.error)
                    }
                }
            }
        }
    }
}

/** How many of each, the failures first. */
@Composable
private fun Summary(results: List<SelfTest.Row>) {
    val words = listOf(SelfTest.FAIL, SelfTest.WARNING, SelfTest.PASS, SelfTest.NOT_TESTED).mapNotNull { status ->
        val count = results.count { it.status == status }
        if (count == 0) null else "$count ${stringResource(statusWord(status))}"
    }
    Text(words.joinToString(" · "), style = MaterialTheme.typography.titleMedium, modifier = Modifier.announced())
}

@Composable
private fun CopyResult(report: DiagnosticReportDto) {
    val context = LocalContext.current
    val title = stringResource(R.string.selftest_title)
    val text = resultText(report)
    var isCopied by remember(report) { mutableStateOf(false) }
    SoftButton(
        onClick = {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(title, text))
            isCopied = true
        },
        modifier = Modifier.fillMaxWidth().testTag("self_test_copy"),
    ) {
        Text(stringResource(if (isCopied) R.string.selftest_copied else R.string.selftest_copy), Modifier.announced())
    }
}

@Composable
internal fun ResultRow(result: CheckResultDto) = ResultRow(checkName(result.id), result.status, result.error)

@Composable
private fun ResultRow(name: String, status: String, error: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) {}) {
        Row {
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(stringResource(statusWord(status)), color = statusColor(status))
        }
        if (status != SelfTest.PASS && error.isNotBlank()) ToolMessage(codeWords(error))
    }
}
