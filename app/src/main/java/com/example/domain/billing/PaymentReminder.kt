package com.example.domain.billing

import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * When the admin may remind a client of an unpaid invoice: the same rule as `src/lib/paymentReminder.ts` in Pu.
 * The admin sends it; nothing goes out by itself, and the server checks again before it does.
 */
object PaymentReminder {
    const val MODE = "payment_reminder"
    private const val DUE_DAYS = 30
    private const val QUIET_DAYS = 7
    private const val DAY_MS = 86_400_000L

    /** Days an unpaid invoice has waited, or 0 while no reminder is due. An unknown date is never due. */
    fun dueDays(order: OrderRecord, now: Long = System.currentTimeMillis()): Int {
        if (order.deletedByAdmin || !order.isUnpaidInvoice || order.status == OrderStatus.CANCEL_REQUESTED) return 0
        if ((order.totalAmount ?: 0.0) <= 0.0) return 0
        val days = ageDays(order, now) ?: return 0
        return if (days >= DUE_DAYS) days else 0
    }

    /** Days since the invoice was issued; null when its date is unknown. */
    fun ageDays(order: OrderRecord, now: Long = System.currentTimeMillis()): Int? =
        // A consolidated invoice has its own date: its orders were priced earlier.
        listOf(order.invoiceIssuedAt, order.billedAtRaw, order.approvedAt).firstNotNullOfOrNull(::millisOf)
            ?.let { ((now - it) / DAY_MS).toInt().coerceAtLeast(0) }

    /** When the last reminder went out. One that failed never reached anyone. */
    fun lastSent(order: OrderRecord): Long? =
        if (order.paymentReminderStatus == "failed") null else millisOf(order.paymentReminderAt)

    /** The server refuses a second reminder on the same day. */
    fun canSend(order: OrderRecord, now: Long = System.currentTimeMillis()): Boolean = dueDays(order, now) > 0 && !sentWithin(order, 1, now)

    /** Listed as waiting for the admin; quiet for a week after a reminder, so the client has time to pay. */
    fun isWaiting(order: OrderRecord, now: Long = System.currentTimeMillis()): Boolean =
        dueDays(order, now) > 0 && !sentWithin(order, QUIET_DAYS, now)

    private fun sentWithin(order: OrderRecord, days: Int, now: Long): Boolean = lastSent(order)?.let { now - it < days * DAY_MS } ?: false

    /** The server writes UTC, such as 2026-11-24T04:00:00.000Z. */
    private fun millisOf(value: String): Long? = value.takeIf { it.length >= 19 }?.let {
        runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }.parse(it.take(19))?.time
        }.getOrNull()
    }
}
