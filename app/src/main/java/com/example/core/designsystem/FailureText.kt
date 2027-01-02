package com.example.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.repository.AdminActionResult
import com.example.data.repository.FailureKind

/** A failure in plain words, in the app's language. Never the server's or the system's own text. */
@Composable
fun failureText(failure: AdminActionResult.Failure): String = stringResource(failureTextRes(failure))

@StringRes
fun failureTextRes(failure: AdminActionResult.Failure): Int {
    if (failure.kind != FailureKind.OFFLINE && failure.kind != FailureKind.UNCERTAIN) {
        (knownCode(failure.code) ?: knownReason(failure.message))?.let { return it }
    }
    return when (failure.kind) {
        FailureKind.OFFLINE -> R.string.error_offline
        FailureKind.NO_ANSWER -> R.string.error_no_answer
        FailureKind.UNCERTAIN -> R.string.error_uncertain
        FailureKind.SIGNED_OUT -> R.string.error_signed_out
        FailureKind.CONFLICT -> R.string.error_conflict
        FailureKind.NOT_FOUND -> R.string.error_not_found
        FailureKind.REJECTED -> R.string.error_rejected
        FailureKind.SERVER -> R.string.error_server
    }
}

/** Refusals that the server names itself. */
@StringRes
private fun knownCode(code: String?): Int? = when (code) {
    "CANCEL_TOO_LATE" -> R.string.customer_cancel_too_late
    "CANCEL_ON_THE_WAY" -> R.string.error_cancel_on_the_way
    "REMINDED_ALREADY" -> R.string.error_reminded_already
    "INVOICE_UNPAID" -> R.string.error_invoice_unpaid
    "PRICE_CHANGED" -> R.string.error_price_changed
    "NO_APP_ACCOUNT" -> R.string.message_no_account
    "TOO_MANY_MESSAGES" -> R.string.message_too_many
    "not_blue" -> R.string.menu_admin_picture_not_blue
    "empty" -> R.string.menu_admin_picture_empty
    "unreadable" -> R.string.menu_admin_picture_unreadable
    else -> null
}

/** Server refusals worth naming, matched on the server's own wording (Pu's routes). */
@StringRes
private fun knownReason(message: String): Int? = when {
    message.contains("already paid and cannot be repriced", ignoreCase = true) -> R.string.error_paid_invoice_locked
    message.contains("Only invoiced orders can be marked", ignoreCase = true) -> R.string.error_payment_needs_invoice
    message.contains("no issued invoice number", ignoreCase = true) -> R.string.error_needs_invoice_number
    message.startsWith("Invalid status transition", ignoreCase = true) ||
        message == "ORDER_NOT_ELIGIBLE" ||
        message.contains("no longer eligible", ignoreCase = true) -> R.string.error_step_not_allowed
    message.contains("total does not match", ignoreCase = true) -> R.string.error_total_mismatch
    message.contains("Preview expired", ignoreCase = true) -> R.string.error_preview_expired
    message.contains("Order changed", ignoreCase = true) -> R.string.error_conflict
    else -> null
}
