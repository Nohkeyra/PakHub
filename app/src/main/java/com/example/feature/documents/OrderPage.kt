package com.example.feature.documents

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.core.designsystem.SkeletonCards
import com.example.core.designsystem.flushStart
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen

/** A page about one order. It says so when the order is not there, for example because it was deleted meanwhile. */
@Composable
fun OrderPage(
    id: String?,
    orders: LiveDataState<List<OrderRecord>>,
    title: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    content: @Composable (OrderRecord) -> Unit,
) {
    val order = (orders as? LiveDataState.Ready)?.data?.firstOrNull { it.id == id }
    if (order != null) return content(order)
    ToolScreen(title, onBack, Modifier.testTag("order_page_empty")) {
        item {
            when (orders) {
                LiveDataState.Loading -> SkeletonCards(2)
                is LiveDataState.Ready -> ToolMessage(stringResource(R.string.error_not_found))
                is LiveDataState.Error -> Column {
                    ToolMessage(
                        stringResource(
                            if (orders.permissionDenied) R.string.documents_error_permission else R.string.documents_error_generic,
                        ),
                        isError = true,
                    )
                    TextButton(onRetry, Modifier.flushStart()) { Text(stringResource(R.string.action_retry)) }
                }
            }
        }
    }
}
