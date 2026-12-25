package com.example.feature.documents

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.flushStart
import com.example.data.repository.CollectorSubmission
import com.example.data.repository.SupportingPdf
import com.example.data.repository.isPdf
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The limits of the server: ten papers, and 20 MB for the whole e-mail with the invoice in it. */
internal const val MAX_SUPPORTING_FILES = 10
internal const val MAX_COLLECTOR_BYTES = 20 * 1024 * 1024

/** The files that still fit after [kept], in the order they were picked. The second value is false when one was left out. */
internal fun addPdfs(kept: List<SupportingPdf>, picked: List<SupportingPdf?>): Pair<List<SupportingPdf>, Boolean> {
    val files = kept.toMutableList()
    var isComplete = true
    picked.forEach { pdf ->
        if (pdf != null && files.size < MAX_SUPPORTING_FILES && files.sumOf { it.bytes.size } + pdf.bytes.size <= MAX_COLLECTOR_BYTES) {
            files += pdf
        } else {
            isComplete = false
        }
    }
    return files to isComplete
}

/** What the PETRONAS Email Collector needs: the admin's own confirmation, and other papers if there are any. */
@Composable
internal fun CollectorForm(
    collector: CollectorSubmission,
    hasProblem: Boolean,
    onChange: (CollectorSubmission, hasProblem: Boolean) -> Unit,
    onPick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(collector.isConfirmed, role = Role.Checkbox) { onChange(collector.copy(isConfirmed = it), hasProblem) }
                .testTag("collector_confirm"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(checked = collector.isConfirmed, onCheckedChange = null)
            Text(stringResource(R.string.admin_collector_confirm), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        collector.files.forEachIndexed { index, file ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    file.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onChange(collector.copy(files = collector.files.filterIndexed { at, _ -> at != index }), false) }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.admin_collector_remove, file.name))
                }
            }
        }
        if (hasProblem) ErrorNotice(stringResource(R.string.admin_collector_file_problem))
        if (collector.files.size < MAX_SUPPORTING_FILES) {
            TextButton(onClick = onPick, modifier = Modifier.flushStart().testTag("collector_add_pdf")) {
                Text(stringResource(R.string.admin_collector_add))
            }
        }
    }
}

/** Opens the phone's own file picker. Null stands for a file that could not be read, is too large or is not a PDF. */
@Composable
internal fun rememberPdfPicker(onPicked: (List<SupportingPdf?>) -> Unit): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val latest = rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                latest.value(withContext(Dispatchers.IO) { uris.take(MAX_SUPPORTING_FILES + 1).map(resolver::readPdf) })
            }
        }
    }
    return { launcher.launch(arrayOf("application/pdf")) }
}

private fun ContentResolver.readPdf(uri: Uri): SupportingPdf? = try {
    val name = query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
        ?.takeIf { it.isNotBlank() } ?: "Lampiran.pdf"
    openInputStream(uri)?.use { it.readUpTo(MAX_COLLECTOR_BYTES) }
        ?.takeIf { it.isPdf() }
        ?.let { SupportingPdf(if (name.endsWith(".pdf", ignoreCase = true)) name else "$name.pdf", it) }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

/** Null when there is more than [limit]. */
private fun InputStream.readUpTo(limit: Int): ByteArray? {
    val bytes = ByteArrayOutputStream()
    val part = ByteArray(64 * 1024)
    while (true) {
        val count = read(part)
        if (count < 0) return bytes.toByteArray()
        if (bytes.size() + count > limit) return null
        bytes.write(part, 0, count)
    }
}
