package com.example.feature.documents

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.core.designsystem.StatusTone
import com.example.core.designsystem.StatusWord
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.isRemovedByRestaurant

@StringRes
fun OrderStatus.labelResId(): Int = when (this) {
    OrderStatus.PENDING -> R.string.status_order_pending
    OrderStatus.APPROVED -> R.string.status_order_approved
    OrderStatus.BILLED -> R.string.status_order_billed
    OrderStatus.IN_TRANSIT -> R.string.status_order_in_transit
    OrderStatus.DELIVERED -> R.string.status_order_delivered
    OrderStatus.COMPLETED -> R.string.status_order_completed
    OrderStatus.CANCEL_REQUESTED -> R.string.status_order_cancel_requested
    OrderStatus.CANCELLED -> R.string.status_order_cancelled
    OrderStatus.REJECTED -> R.string.status_order_rejected
    OrderStatus.UNKNOWN -> R.string.status_order_unknown
}

fun OrderStatus.tone(): StatusTone = when (this) {
    OrderStatus.APPROVED, OrderStatus.DELIVERED, OrderStatus.COMPLETED -> StatusTone.GOOD
    OrderStatus.BILLED, OrderStatus.IN_TRANSIT -> StatusTone.ACTIVE
    OrderStatus.PENDING -> StatusTone.WARNING
    OrderStatus.CANCEL_REQUESTED -> StatusTone.URGENT
    OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.UNKNOWN -> StatusTone.QUIET
}

@Composable
fun OrderStatusWord(order: OrderRecord, modifier: Modifier = Modifier) =
    if (order.isRemovedByRestaurant) {
        StatusWord(stringResource(R.string.status_order_removed), StatusTone.URGENT, modifier)
    } else {
        StatusWord(stringResource(order.status.labelResId()), order.status.tone(), modifier)
    }
