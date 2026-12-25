package com.example.feature.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.data.remote.FailedJobDto
import com.example.feature.booking.BookingTextField
import com.example.ui.theme.WawasanTheme

private const val MAX_REASON = 500

/** Work that the server gave up on after a booking. */
@Composable
fun FailedJobs(jobs: List<FailedJobDto>, isBusy: Boolean, onRetry: (FailedJobDto, reason: String) -> Unit) {
    var asking by remember { mutableStateOf<FailedJobDto?>(null) }
    WawasanSurfaceCard {
        ErrorNotice(pluralStringResource(R.plurals.diagnostics_failed_jobs, jobs.size, jobs.size))
        jobs.forEachIndexed { index, job ->
            if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(jobLabel(job.kind), style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${job.orderId} · ${job.attempts}×",
                        style = MaterialTheme.typography.bodySmall,
                        color = WawasanTheme.colors.textMuted,
                    )
                }
                TextButton(enabled = !isBusy, onClick = { asking = job }) { Text(stringResource(R.string.action_retry)) }
            }
        }
    }
    asking?.let { job ->
        RetryDialog(jobLabel(job.kind), onRetry = { asking = null; onRetry(job, it) }, onDismiss = { asking = null })
    }
}

@Composable
private fun jobLabel(kind: String): String = when (kind) {
    "calendar" -> stringResource(R.string.job_calendar)
    "admin_push" -> stringResource(R.string.job_admin_push)
    "customer_push" -> stringResource(R.string.job_customer_push)
    else -> kind
}

/** The server asks for both: a reason, and that somebody looked, because the job may already have been done once. */
internal class JobRetry {
    var reason by mutableStateOf("")
    var isChecked by mutableStateOf(false)
    val isComplete get() = isChecked && reason.isNotBlank()
}

@Composable
internal fun RetryFields(retry: JobRetry) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BookingTextField(retry.reason, { retry.reason = it.take(MAX_REASON) }, stringResource(R.string.job_reason))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(retry.isChecked, role = Role.Checkbox) { retry.isChecked = it },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(retry.isChecked, onCheckedChange = null)
            Text(stringResource(R.string.job_checked), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun RetryDialog(title: String, onRetry: (String) -> Unit, onDismiss: () -> Unit) {
    val retry = remember { JobRetry() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { RetryFields(retry) },
        confirmButton = {
            TextButton(enabled = retry.isComplete, onClick = { onRetry(retry.reason.trim()) }) {
                Text(stringResource(R.string.action_retry))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.booking_picker_cancel)) } },
    )
}
