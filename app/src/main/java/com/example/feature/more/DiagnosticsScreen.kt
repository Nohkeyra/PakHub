package com.example.feature.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.announced
import com.example.core.designsystem.failureTextRes
import com.example.data.remote.AppErrorDto
import com.example.data.remote.DiagnosticReportsDto
import com.example.data.remote.FailedJobDto
import com.example.data.remote.HealthRowDto
import com.example.data.remote.JobRetryDto
import com.example.data.repository.AdminActionResult
import com.example.di.AppContainer
import com.example.push.PushManager
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.launch

private val QUEUES = mapOf("invoice" to R.string.queue_invoice, "booking" to R.string.queue_booking)

private val STATES = mapOf(
    "pending" to R.string.queue_waiting,
    "processing" to R.string.queue_running,
    "failed" to R.string.queue_failed,
    "uncertain" to R.string.queue_uncertain,
)

/** A line of a check card: the words are already in the person's language. */
private data class Line(val name: String, val ok: Boolean, val help: String)

/** What the last test button came to. */
private data class Sent(val isGood: Boolean, val words: String)

/**
 * System health, the same checks as in Pu: the server answers for what it depends on, the phone for
 * itself. Only a fail says more than its name.
 */
@Composable
fun DiagnosticsScreen(container: AppContainer, english: Boolean, onBack: () -> Unit) {
    var server by remember { mutableStateOf<List<HealthRowDto>?>(null) }
    var serverFailure by remember { mutableStateOf<Int?>(null) }
    var phone by remember { mutableStateOf<List<PhoneRow>?>(null) }
    var queues by remember { mutableStateOf("") }
    var jobs by remember { mutableStateOf<List<FailedJobDto>>(emptyList()) }
    var errors by remember { mutableStateOf<List<AppErrorDto>>(emptyList()) }
    var reports by remember { mutableStateOf<DiagnosticReportsDto?>(null) }
    var areReportsUnread by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var isRetrying by remember { mutableStateOf(false) }
    var retried by remember { mutableStateOf<Boolean?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf<Sent?>(null) }

    val context = LocalContext.current
    val resources = context.resources
    val words = { known: Map<String, Int>, name: String -> known[name]?.let(resources::getString) ?: name }

    val retry: (FailedJobDto, String) -> Unit = { job, reason ->
        isRetrying = true
        retried = null
        scope.launch {
            val result = container.authedCaller.call { container.operationsApi.retryJob(job.id, JobRetryDto(reason), it) }
            retried = result is AdminActionResult.Success
            isRetrying = false
            round++
        }
    }

    LaunchedEffect(round) {
        server = null
        serverFailure = null
        phone = null
        launch { phone = phoneChecks(context, container) }
        launch {
            when (val result = container.authedCaller.call { container.operationsApi.health(it) }) {
                is AdminActionResult.Success -> server = result.value.checks
                is AdminActionResult.Failure -> serverFailure = failureTextRes(result)
            }
        }
        launch {
            val result = container.authedCaller.call { container.operationsApi.diagnostic("queues", it) }
            queues = (result as? AdminActionResult.Success)?.value?.queues.orEmpty().entries.joinToString("\n") { (name, states) ->
                words(QUEUES, name) + ": " + states.entries.joinToString(", ") { (state, count) ->
                    "${words(STATES, state)} ${count.count}${if (count.truncated) "+" else ""}"
                }
            }
        }
        launch {
            val failed = container.authedCaller.call { container.operationsApi.failedJobs(it) }
            jobs = (failed as? AdminActionResult.Success)?.value?.jobs.orEmpty()
        }
        launch {
            val listed = container.authedCaller.call { container.operationsApi.appErrors(it) }
            errors = (listed as? AdminActionResult.Success)?.value?.errors.orEmpty()
        }
        launch {
            val sentIn = container.authedCaller.call { container.operationsApi.reports(it) }
            reports = (sentIn as? AdminActionResult.Success)?.value
            areReportsUnread = sentIn is AdminActionResult.Failure
        }
    }

    val isRunning = phone == null || (server == null && serverFailure == null)
    val serverLines = server.orEmpty().map { row ->
        val detail = if (row.id == "queues") "\n$queues".trimEnd() else ""
        Line(row.name.pick(english), row.ok, row.help?.pick(english).orEmpty() + detail)
    }
    val phoneLines = phone.orEmpty().map { Line(stringResource(it.name), it.ok, stringResource(it.help, it.value)) }
    val problems = (serverLines + phoneLines).count { !it.ok } + if (serverFailure != null) 1 else 0

    ToolScreen(
        title = stringResource(R.string.diagnostics_title),
        onBack = onBack,
        bottomBar = {
            BusyButton(stringResource(R.string.diagnostics_run), isBusy = isRunning, onClick = { round++ })
        },
    ) {
        item {
            val summary = when {
                isRunning -> stringResource(R.string.health_checking)
                problems > 0 -> stringResource(R.string.health_to_fix, problems)
                else -> stringResource(R.string.health_all_ok)
            }
            Text(
                summary,
                style = MaterialTheme.typography.titleMedium,
                color = if (!isRunning && problems > 0) MaterialTheme.colorScheme.error else WawasanTheme.colors.textMuted,
                modifier = Modifier.announced(),
            )
        }
        serverFailure?.let { why ->
            item { ErrorNotice(stringResource(R.string.health_server_unread) + " " + stringResource(why)) }
        }
        if (serverLines.isNotEmpty()) item { CheckCard(stringResource(R.string.health_server_group), serverLines) }
        if (phoneLines.isNotEmpty()) item { CheckCard(stringResource(R.string.health_phone_group), phoneLines) }
        item {
            val emailSent = stringResource(R.string.health_email_sent)
            val pushSent = stringResource(R.string.health_push_sent)
            val pushTitle = stringResource(R.string.health_push_title)
            val pushBody = stringResource(R.string.health_push_body)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(
                    enabled = !isSending,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        isSending = true
                        sent = null
                        scope.launch {
                            sent = when (val result = container.authedCaller.call { container.operationsApi.testEmail(it) }) {
                                is AdminActionResult.Success -> Sent(true, emailSent.format(result.value.to))
                                is AdminActionResult.Failure -> Sent(false, resources.getString(failureTextRes(result)))
                            }
                            isSending = false
                        }
                    },
                ) { Text(stringResource(R.string.health_test_email)) }
                SoftButton(
                    enabled = !isSending,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        isSending = true
                        sent = null
                        scope.launch {
                            val failure = PushManager.sendTest(context.applicationContext, pushTitle, pushBody)
                            sent = if (failure == null) Sent(true, pushSent) else Sent(false, resources.getString(failureTextRes(failure)))
                            isSending = false
                        }
                    },
                ) { Text(stringResource(R.string.health_test_push)) }
                sent?.let {
                    if (it.isGood) ToolMessage(it.words, Modifier.announced()) else ErrorNotice(it.words)
                }
            }
        }
        retried?.let { isQueued ->
            item {
                if (isQueued) {
                    ToolMessage(stringResource(R.string.job_queued), Modifier.announced())
                } else {
                    ErrorNotice(stringResource(R.string.job_failed))
                }
            }
        }
        if (jobs.isNotEmpty()) item { FailedJobs(jobs, isRetrying, retry) }
        if (errors.isNotEmpty()) item { AppErrorCard(errors) }
        reports?.let { item { UserReports(it) } }
        if (areReportsUnread) item { ErrorNotice(stringResource(R.string.selftest_reports_error)) }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = WawasanTheme.colors.textMuted, modifier = Modifier.semantics { heading() })
}

@Composable
private fun CheckCard(title: String, lines: List<Line>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupTitle(title)
        WawasanSurfaceCard(contentPadding = RowCardPadding) {
            lines.forEachIndexed { index, line ->
                if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) {}) {
                    Row {
                        Text(
                            line.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (line.ok) "OK" else stringResource(R.string.diagnostics_problem),
                            color = if (line.ok) WawasanTheme.colors.statusSuccess else MaterialTheme.colorScheme.error,
                        )
                    }
                    if (!line.ok && line.help.isNotBlank()) ToolMessage(line.help)
                }
            }
        }
    }
}

/** What the apps on anyone's phone ran into, newest first. */
@Composable
private fun AppErrorCard(errors: List<AppErrorDto>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupTitle(stringResource(R.string.health_app_errors))
        WawasanSurfaceCard(contentPadding = RowCardPadding) {
            errors.forEachIndexed { index, error ->
                if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text(error.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    val app = if (error.app == "pakhub") "Wawasan✘Order" else "Wawasan Hub"
                    ToolMessage("$app ${error.version} · ${error.device} · ${error.screen} · ${error.count}× · ${error.lastSeen.take(10)}")
                }
            }
        }
    }
}
