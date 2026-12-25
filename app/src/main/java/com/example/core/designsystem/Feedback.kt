package com.example.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R

/** TalkBack reads the text aloud when it appears or changes. For errors and outcomes only. */
fun Modifier.announced(): Modifier = semantics { liveRegion = LiveRegionMode.Polite }

/** What went wrong. With [onRetry], the way out stands right under it. */
@Composable
fun ErrorNotice(text: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).announced(),
            )
        }
        if (onRetry != null) {
            TextButton(onRetry, Modifier.flushStart().testTag("retry")) { Text(stringResource(R.string.action_retry)) }
        }
    }
}

/** Asks before something that cannot simply be taken back. [isDanger] is for what deletes or ends something. */
@Composable
fun ConfirmDialog(
    title: String,
    /** Null where the title says it all. */
    body: String?,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDanger: Boolean = false,
    dismiss: String = stringResource(R.string.action_cancel),
    /** The second answer, where that is more than leaving things as they are. */
    onDecline: () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = body?.let { { Text(it, Modifier.verticalScroll(rememberScrollState())) } },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }, modifier = Modifier.testTag("confirm")) {
                Text(confirm, color = if (isDanger) MaterialTheme.colorScheme.error else Color.Unspecified)
            }
        },
        dismissButton = { TextButton({ onDismiss(); onDecline() }) { Text(dismiss) } },
    )
}
