package com.example.feature.deleted

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.StatusTone
import com.example.core.designsystem.StatusWord
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.flushEnd
import com.example.core.time.SHORT_DAY
import com.example.core.time.formatDay
import com.example.domain.model.OrderRecord
import com.example.domain.model.wasUnpaidWhenDeleted
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.theme.WawasanTheme

/** Orders the restaurant deleted. They stay in the records, so each one can come back to the list. */
@Composable
fun DeletedOrdersScreen(
    orders: List<OrderRecord>,
    english: Boolean,
    isBusy: Boolean,
    onRestore: (OrderRecord) -> Unit,
    onBack: () -> Unit,
) {
    ToolScreen(title = stringResource(R.string.deleted_title), onBack = onBack) {
        if (orders.isEmpty()) item { ToolMessage(stringResource(R.string.deleted_empty)) }
        items(orders, key = { it.id }) { order ->
            WawasanSurfaceCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(order.displayClientTitle, style = MaterialTheme.typography.titleMedium)
                        val day = order.eventDateKey.takeIf { it.isNotBlank() }?.let { formatDay(it, SHORT_DAY, english) }
                        Text(
                            listOfNotNull(day, order.documentReferenceLabel).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                        )
                        if (order.wasUnpaidWhenDeleted) StatusWord(stringResource(R.string.documents_badge_unpaid), StatusTone.WARNING)
                    }
                    TextButton(
                        modifier = Modifier.flushEnd().testTag("restore_${order.id}"),
                        enabled = !isBusy,
                        onClick = { onRestore(order) },
                    ) { Text(stringResource(R.string.deleted_restore)) }
                }
            }
        }
    }
}
