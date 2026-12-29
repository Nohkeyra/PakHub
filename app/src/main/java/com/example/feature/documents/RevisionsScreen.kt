package com.example.feature.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.isEnglish
import com.example.core.time.formatMoment
import com.example.data.remote.InvoiceRevisionDto
import com.example.domain.billing.formatCents
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.RevisionsUiState
import com.example.ui.theme.WawasanTheme

@Composable
fun RevisionsScreen(
    invoiceNo: String,
    state: RevisionsUiState,
    onOpen: (InvoiceRevisionDto) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    ToolScreen(title = stringResource(R.string.revisions_title), subtitle = invoiceNo, onBack = onBack) {
        val revisions = state.revisions
        when {
            state.isLoading -> item { ToolMessage(stringResource(R.string.revisions_loading)) }
            revisions == null -> item { ErrorNotice(stringResource(R.string.revisions_error), onRetry = onRetry) }
            revisions.isEmpty() -> item { ToolMessage(stringResource(R.string.revisions_empty)) }
            else -> itemsIndexed(revisions, key = { _, revision -> revision.id }) { index, revision ->
                RevisionRow(number = revisions.size - index, isLatest = index == 0, revision = revision) { onOpen(revision) }
            }
        }
    }
}

@Composable
private fun RevisionRow(number: Int, isLatest: Boolean, revision: InvoiceRevisionDto, onOpen: () -> Unit) {
    WawasanSurfaceCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(if (isLatest) R.string.revisions_latest else R.string.revisions_older, number),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    formatMoment(revision.issuedAt, isEnglish()),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
            }
            Text(formatCents(revision.totalCents), style = MaterialTheme.typography.titleMedium)
        }
    }
}
