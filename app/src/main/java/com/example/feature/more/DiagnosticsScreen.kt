package com.example.feature.more

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.announced
import com.example.core.designsystem.failureTextRes
import com.example.data.remote.FailedJobDto
import com.example.data.remote.JobRetryDto
import com.example.data.repository.AdminActionResult
import com.example.di.AppContainer
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.launch

/** What the server calls each check, and what a person calls it. */
private val CHECKS = mapOf(
    "firebase" to R.string.check_database,
    "email" to R.string.check_email,
    "pdf" to R.string.check_pdf,
    "fcm" to R.string.check_notifications,
    "queues" to R.string.check_queues,
)

private val QUEUES = mapOf("invoice" to R.string.queue_invoice, "booking" to R.string.queue_booking)

private val STATES = mapOf(
    "pending" to R.string.queue_waiting,
    "processing" to R.string.queue_running,
    "failed" to R.string.queue_failed,
    "uncertain" to R.string.queue_uncertain,
)

@Composable
fun DiagnosticsScreen(container: AppContainer, onBack: () -> Unit) {
    val results = remember { mutableStateMapOf<String, Pair<Boolean, String>>() }
    var jobs by remember { mutableStateOf<List<FailedJobDto>>(emptyList()) }
    var round by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var isRetrying by remember { mutableStateOf(false) }
    var retried by remember { mutableStateOf<Boolean?>(null) }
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

    val resources = LocalContext.current.resources
    val words = { known: Map<String, Int>, name: String -> known[name]?.let(resources::getString) ?: name }

    LaunchedEffect(round) {
        results.clear()
        CHECKS.keys.forEach { type ->
            launch {
                results[type] = when (
                    val result = container.authedCaller.call { container.operationsApi.diagnostic(type, it) }
                ) {
                    is AdminActionResult.Failure -> false to resources.getString(failureTextRes(result))
                    is AdminActionResult.Success -> {
                        val queues = result.value.queues.orEmpty().entries.joinToString("\n") { (name, states) ->
                            words(QUEUES, name) + ": " + states.entries.joinToString(", ") { (state, count) ->
                                "${words(STATES, state)} ${count.count}${if (count.truncated) "+" else ""}"
                            }
                        }
                        val isGood = result.value.status in setOf("healthy", "available")
                        isGood to listOf(result.value.message.orEmpty().takeUnless { isGood }.orEmpty(), queues)
                            .filter { it.isNotBlank() }.joinToString("\n")
                    }
                }
            }
        }
        launch {
            val failed = container.authedCaller.call { container.operationsApi.failedJobs(it) }
            jobs = (failed as? AdminActionResult.Success)?.value?.jobs.orEmpty()
        }
    }

    ToolScreen(
        title = stringResource(R.string.diagnostics_title),
        onBack = onBack,
        bottomBar = {
            BusyButton(
                stringResource(R.string.diagnostics_run),
                isBusy = results.size < CHECKS.size,
                onClick = { round++ },
            )
        },
    ) {
        items(CHECKS.toList()) { (type, name) ->
            val result = results[type]
            WawasanSurfaceCard {
                Row {
                    Text(
                        stringResource(name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = when (result?.first) {
                            null -> "…"
                            true -> "OK"
                            false -> stringResource(R.string.diagnostics_problem)
                        },
                        color = if (result?.first == false) MaterialTheme.colorScheme.error else WawasanTheme.colors.statusSuccess,
                    )
                }
                result?.second?.takeIf { it.isNotBlank() }?.let { ToolMessage(it) }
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
    }
}
