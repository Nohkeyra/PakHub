package com.example.feature.conflicts

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.flushStart
import com.example.data.remote.PriceConflictDto
import com.example.domain.billing.formatCents
import com.example.domain.model.OrderRecord
import com.example.feature.billing.mealLabel
import com.example.feature.documents.malaysiaTime
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.ConflictsUiState
import com.example.ui.theme.WawasanTheme
import kotlin.math.roundToLong

@Composable
fun ConflictsScreen(
    state: ConflictsUiState,
    orders: List<OrderRecord>,
    onOpenOrder: (OrderRecord) -> Unit,
    onDismiss: (PriceConflictDto) -> Unit,
    onBack: () -> Unit,
) {
    ToolScreen(
        title = stringResource(R.string.conflicts_title),
        subtitle = stringResource(R.string.conflicts_subtitle),
        onBack = onBack,
    ) {
        if (state.hasFailed) item { ToolMessage(stringResource(R.string.notice_failed), isError = true) }
        if (state.conflicts.isEmpty()) item { ToolMessage(stringResource(R.string.conflicts_empty)) }
        items(state.conflicts, key = { it.id }) { conflict ->
            val order = orders.firstOrNull { it.id == conflict.orderId }
            WawasanSurfaceCard {
                Text(conflict.customerName?.ifBlank { null } ?: conflict.orderId, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOfNotNull(conflict.invoiceNo, conflict.createdAt?.let(::malaysiaTime)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
                conflict.submittedPrices.orEmpty().forEach { (meal, price) ->
                    Row {
                        Text(stringResource(mealLabel(meal)), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Text(formatCents((price * 100).roundToLong()), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Row {
                    if (order != null) {
                        TextButton(modifier = Modifier.flushStart(), onClick = { onOpenOrder(order) }) {
                            Text(stringResource(R.string.conflicts_review))
                        }
                    }
                    TextButton(
                        modifier = if (order == null) Modifier.flushStart() else Modifier,
                        enabled = state.busyId == null,
                        onClick = { onDismiss(conflict) },
                    ) { Text(stringResource(R.string.conflicts_dismiss)) }
                }
            }
        }
    }
}
