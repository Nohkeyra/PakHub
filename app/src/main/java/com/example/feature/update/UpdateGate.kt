package com.example.feature.update

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.data.repository.AppUpdates
import com.example.data.repository.UpdateState
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import java.io.File

/** Offers a new version above [content]. A version that must be installed takes the place of it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateGate(updates: AppUpdates, language: AppLanguage, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val state by updates.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { updates.checkQuietly(SystemClock.elapsedRealtime()) }

    fun install() {
        state.file?.let { updates.installerOpened(openInstaller(context, it)) }
    }
    LaunchedEffect(state.opensInstaller) { if (state.opensInstaller) install() }
    val onUpdate = { if (state.file?.exists() == true) install() else updates.download() }

    if (state.isForced) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
                UpdateOffer(state, language, onUpdate, onLater = null)
            }
        }
        return
    }
    content()
    if (state.isOpen) {
        ModalBottomSheet(
            onDismissRequest = updates::later,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) { UpdateOffer(state, language, onUpdate, updates::later) }
    }
}

@Composable
internal fun UpdateOffer(state: UpdateState, language: AppLanguage, onUpdate: () -> Unit, onLater: (() -> Unit)?) {
    val release = state.release ?: return
    val notes = if (language == AppLanguage.BAHASA_MELAYU) release.notes.ms else release.notes.en
    Column(
        modifier = Modifier
            .testTag("update_offer")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.update_title, release.versionName),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        if (notes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                notes.forEach {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        if (state.hasFailed) ToolMessage(stringResource(R.string.update_failed), isError = true)
        val progress = state.progress
        if (progress != null) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().testTag("update_progress"))
        } else {
            BusyButton(
                if (state.file != null) {
                    stringResource(R.string.update_install)
                } else {
                    stringResource(R.string.update_get, Formatter.formatShortFileSize(LocalContext.current, release.size))
                },
                onClick = onUpdate,
            )
        }
        if (onLater != null) {
            TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(if (progress != null) R.string.update_cancel else R.string.update_later))
            }
        }
    }
}

/** Android asks by itself for the permission to install from this app, and goes on afterwards. */
private fun openInstaller(context: Context, file: File): Boolean = try {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    context.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    true
} catch (_: Exception) {
    false
}
