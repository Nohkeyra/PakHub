package com.example.feature.documents

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.domain.model.OrderStatus
import com.example.ui.theme.WawasanTheme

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

@Composable
fun OrderStatus.isPositiveHighlight(): Boolean = when (this) {
    OrderStatus.BILLED,
    OrderStatus.DELIVERED,
    OrderStatus.COMPLETED,
    OrderStatus.APPROVED,
    OrderStatus.IN_TRANSIT -> true
    else -> false
}

@Composable
fun OrderStatus.tintColor(): Color = when (this) {
    OrderStatus.COMPLETED, OrderStatus.DELIVERED -> WawasanTheme.colors.statusSuccess
    OrderStatus.BILLED, OrderStatus.APPROVED, OrderStatus.IN_TRANSIT -> WawasanTheme.colors.accentSoftContent
    else -> WawasanTheme.colors.textMuted
}
