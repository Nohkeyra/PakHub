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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.example.ui.theme.WawasanTheme
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The limits of the server: ten papers, and 20 MB for the whole e-mail with the invoice in it. */
internal const val MAX_SUPPORTING_FILES = 10
internal const val MAX_COLLECTOR_BYTES = 20 * 1024 * 1024
private const val MOST_NAMES = 3

/** A file as it was picked. [pdf] is null for one that could not be read, is too large or is not a PDF. */
internal class PickedPdf(val name: String, val pdf: SupportingPdf?)

/** The files that still fit after [kept], in the order they were picked, and the names of those left out. */
internal fun addPdfs(kept: List<SupportingPdf>, picked: List<PickedPdf>): Pair<List<SupportingPdf>, List<String>> {
    val files = kept.toMutableList()
    val leftOut = mutableListOf<String>()
    picked.forEach { file ->
        val pdf = file.pdf
        if (pdf != null && files.size < MAX_SUPPORTING_FILES && files.sumOf { it.bytes.size } + pdf.bytes.size <= MAX_COLLECTOR_BYTES) {
            files += pdf
        } else {
            leftOut += file.name
        }
    }
    return files to leftOut
}

/** What the PETRONAS Email Collector needs: the admin's own confirmation, and other papers if there are any. */
@Composable
internal fun CollectorForm(
    collector: CollectorSubmission,
    /** The names of the files that were picked but not taken. */
    leftOut: List<String>,
    onChange: (CollectorSubmission, leftOut: List<String>) -> Unit,
    onPick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(collector.isConfirmed, role = Role.Checkbox) { onChange(collector.copy(isConfirmed = it), leftOut) }
                .testTag("collector_confirm"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(checked = collector.isConfirmed, onCheckedChange = null)
            Column {
                Text(stringResource(R.string.admin_collector_confirm), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                // What is being confirmed; the server asks for it too.
                Text(stringResource(R.string.admin_collector_confirm_note), style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
            }
        }
        collector.files.forEachIndexed { index, file ->
            Surface(shape = MaterialTheme.shapes.medium, color = WawasanTheme.colors.surfaceElevated) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    // The start says what it is and the end which one, so the middle is what may go.
                    Text(
                        file.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onChange(collector.copy(files = collector.files.filterIndexed { at, _ -> at != index }), emptyList()) }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.admin_collector_remove, file.name))
                    }
                }
            }
        }
        if (leftOut.isNotEmpty()) {
            val names = leftOut.joinToString(", ", limit = MOST_NAMES)
            ErrorNotice(stringResource(R.string.admin_collector_file_problem, names), Modifier.padding(vertical = 8.dp))
        }
        if (collector.files.size < MAX_SUPPORTING_FILES) {
            TextButton(onClick = onPick, modifier = Modifier.flushStart().testTag("collector_add_pdf")) {
                Text(stringResource(R.string.admin_collector_add))
            }
        }
    }
}

/** Opens the phone's own file picker. */
@Composable
internal fun rememberPdfPicker(onPicked: (List<PickedPdf>) -> Unit): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val latest = rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                latest.value(withContext(Dispatchers.IO) { uris.mapIndexed { index, uri -> resolver.readPdf(uri, isWanted = index < MAX_SUPPORTING_FILES) } })
            }
        }
    }
    return { launcher.launch(arrayOf("application/pdf")) }
}

/** A file past the limit is named, never read. */
private fun ContentResolver.readPdf(uri: Uri, isWanted: Boolean): PickedPdf {
    val given = quietly {
        query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }
    val name = given?.takeIf { it.isNotBlank() } ?: "Lampiran.pdf"
    val bytes = if (isWanted) quietly { openInputStream(uri)?.use { it.readUpTo(MAX_COLLECTOR_BYTES) } } else null
    val pdf = bytes?.takeIf { it.isPdf() }?.let { SupportingPdf(if (name.endsWith(".pdf", ignoreCase = true)) name else "$name.pdf", it) }
    return PickedPdf(name, pdf)
}

private fun <T> quietly(read: () -> T?): T? = try {
    read()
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
