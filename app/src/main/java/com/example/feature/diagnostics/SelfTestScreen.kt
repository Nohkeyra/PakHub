package com.example.feature.diagnostics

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
import com.example.di.AppContainer
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.launch

/** Where a finished report stands. */
enum class ReportState { SENDING, DELIVERED, PENDING, REJECTED }

private val WAITS = listOf(2_000L, 6_000L)

/** The self-test anyone signed in can run, the same as "App diagnostics" in Pu. */
@Composable
fun SelfTestScreen(container: AppContainer, uid: String, onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var results by remember { mutableStateOf<List<CheckResultDto>>(emptyList()) }
    var isRunning by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<ReportState?>(null) }

    suspend fun send() {
        report = ReportState.SENDING
        report = when (container.reportOutbox.flush(WAITS)) {
            Delivery.PENDING -> ReportState.PENDING.also { WawasanWork.sendReports(context) }
            Delivery.REJECTED -> ReportState.REJECTED
            // Null: the background worker had already sent it.
            else -> ReportState.DELIVERED
        }
    }

    SelfTestContent(
        results = results,
        isRunning = isRunning,
        report = report,
        onRun = {
            isRunning = true
            report = null
            results = emptyList()
            scope.launch {
                val done = SelfTest.run(container.selfTestChecks()) { results = results + it }
                isRunning = false
                container.reportOutbox.add(uid, buildReport(done))
                // Should the app be closed while it sends, the report still goes out.
                WawasanWork.sendReports(context, afterSeconds = 60)
                send()
            }
        },
        onResend = { scope.launch { send() } },
        onBack = onBack,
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
) {
    val listed = SelfTest.IDS.mapNotNull { id -> results.firstOrNull { it.id == id } }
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
        item { ToolMessage(stringResource(R.string.selftest_disclosure)) }
        if (!isRunning && listed.size == SelfTest.IDS.size) item { Summary(listed) }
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
                    listed.forEachIndexed { index, result ->
                        if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
                        ResultRow(result)
                    }
                }
            }
        }
    }
}

/** How many of each, the failures first. */
@Composable
private fun Summary(results: List<CheckResultDto>) {
    val words = listOf(SelfTest.FAIL, SelfTest.WARNING, SelfTest.PASS, SelfTest.NOT_TESTED).mapNotNull { status ->
        val count = results.count { it.status == status }
        if (count == 0) null else "$count ${stringResource(statusWord(status))}"
    }
    Text(words.joinToString(" · "), style = MaterialTheme.typography.titleMedium, modifier = Modifier.announced())
}

@Composable
internal fun ResultRow(result: CheckResultDto) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) {}) {
        Row {
            Text(
                checkName(result.id),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(stringResource(statusWord(result.status)), color = statusColor(result.status))
        }
        if (result.status != SelfTest.PASS && result.error.isNotBlank()) ToolMessage(codeWords(result.error))
    }
}
