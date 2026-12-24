package com.example.feature.more

import com.example.core.designsystem.cornerFlower
import com.example.core.designsystem.FlowerAtFoot
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ActionLabel
import com.example.core.designsystem.ActionStep
import com.example.core.designsystem.BottomBar
import com.example.core.designsystem.Button
import com.example.core.designsystem.PageHeader
import com.example.core.designsystem.doneButtonColors
import com.example.ui.theme.WawasanTheme

/** Shared frame of every screen that opens above a tab: back button, title, scrolling body. */
@Composable
fun ToolScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            PageHeader(title, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp), subtitle, onBack)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = if (bottomBar == null) FlowerAtFoot(12.dp) else Arrangement.spacedBy(12.dp),
            ) {
                content()
                if (bottomBar == null) cornerFlower(12.dp)
            }
            if (bottomBar != null) {
                BottomBar { bottomBar() }
            }
        }
    }
}

@Composable
fun ToolMessage(text: String, isError: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else WawasanTheme.colors.textMuted,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun BusyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isBusy: Boolean = false,
    /** Set once the server has confirmed the work. */
    doneText: String? = null,
) {
    val step = if (doneText != null) ActionStep.DONE else if (isBusy) ActionStep.BUSY else ActionStep.READY
    Button(
        onClick = onClick,
        enabled = enabled && step == ActionStep.READY,
        colors = doneButtonColors(step),
        modifier = modifier.fillMaxWidth().heightIn(min = 54.dp),
    ) {
        ActionLabel(step, text, doneText.orEmpty())
    }
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) { Text(confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.booking_picker_cancel)) }
        },
    )
}
