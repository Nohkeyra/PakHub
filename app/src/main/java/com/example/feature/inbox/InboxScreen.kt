package com.example.feature.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.EndsRow
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.RoundIconButton
import com.example.core.designsystem.SkeletonCards
import com.example.core.designsystem.StatusTone
import com.example.core.designsystem.StatusWord
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.failureText
import com.example.core.designsystem.flushStart
import com.example.domain.model.OrderRecord
import com.example.feature.documents.malaysiaTime
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.InboxUiState
import com.example.ui.theme.WawasanTheme

/** The bell of the customer's first page, with the number of new messages. */
@Composable
fun InboxBell(unread: Int, onClick: () -> Unit) {
    val title = stringResource(R.string.inbox_title)
    val label = if (unread > 0) pluralStringResource(R.plurals.inbox_unread, unread, unread) else title
    BadgedBox(badge = { if (unread > 0) Badge { Text(if (unread > 9) "9+" else "$unread") } }) {
        RoundIconButton(Icons.Outlined.Notifications, label, onClick, Modifier.testTag("home_inbox"))
    }
}

@Composable
fun InboxScreen(
    state: InboxUiState,
    orders: List<OrderRecord>,
    onOpenOrder: (OrderRecord) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    val messages = state.messages
    ToolScreen(title = stringResource(R.string.inbox_title), onBack = onBack) {
        if (state.failure != null) {
            item { ErrorNotice(failureText(state.failure), onRetry = onRetry) }
        } else if (messages == null) {
            item { SkeletonCards(2) }
        }
        if (messages != null && messages.isEmpty()) item { ToolMessage(stringResource(R.string.inbox_empty)) }
        items(messages.orEmpty(), key = { it.id }) { message ->
            // An order that the customer took off the list has nothing to open.
            val order = orders.firstOrNull { it.id == message.orderId }
            // The button brings its own space below its words.
            WawasanSurfaceCard(contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = if (order == null) 16.dp else 4.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EndsRow {
                        Text(
                            message.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (message.unread) StatusWord(stringResource(R.string.inbox_new), StatusTone.ACTIVE)
                    }
                    Text(malaysiaTime(message.at), style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
                    Text(message.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                order?.let {
                    TextButton(modifier = Modifier.flushStart(), onClick = { onOpenOrder(it) }) {
                        Text(stringResource(R.string.inbox_open_order))
                    }
                }
            }
        }
    }
}
