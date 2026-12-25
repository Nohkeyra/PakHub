package com.example.domain.model

import com.example.domain.billing.PaymentReminder
import com.example.domain.delivery.OtwGroup

/** What the restaurant has to know first: work that waits, today's events and the ones after. */
data class AdminDay(
    val waiting: List<OrderRecord>,
    /** The waiting order whose event comes first. One whose day has passed is named only when none is still to come. */
    val nearestWaiting: OrderRecord?,
    val cancelRequests: Int,
    val unpaid: List<OrderRecord>,
    val unpaidCents: Long,
    /** The invoice e-mail did not go out, or nobody knows whether it did. */
    val emailProblems: List<OrderRecord>,
    /** Unpaid for 30 days, and not reminded this week. */
    val reminders: List<OrderRecord>,
    val today: List<OrderRecord>,
    val next: List<OrderRecord>,
) {
    companion object {
        private val EMAIL_PROBLEMS = setOf("failed", "uncertain")

        fun from(orders: List<OrderRecord>, today: String): AdminDay {
            val visible = orders.filterNot { it.deletedByAdmin }
            val events = visible
                .filter { it.eventDateKey.isNotBlank() && !it.isStopped }
                .sortedWith(compareBy({ it.eventDateKey }, { OtwGroup.minuteOf(it.time) ?: Int.MAX_VALUE }))
            val unpaid = visible.filter { it.isUnpaidInvoice }
            val waiting = events.filter { it.isWaiting }
            return AdminDay(
                waiting = visible.filter { it.isWaiting },
                nearestWaiting = waiting.firstOrNull { it.eventDateKey >= today } ?: waiting.lastOrNull(),
                cancelRequests = visible.count { it.status == OrderStatus.CANCEL_REQUESTED },
                unpaid = unpaid,
                unpaidCents = unpaid.sumOf { Math.round((it.totalAmount?.takeIf(Double::isFinite) ?: 0.0) * 100) },
                emailProblems = visible.filter { it.canEmailIssuedInvoice && it.invoiceDeliveryStatus in EMAIL_PROBLEMS },
                reminders = visible.filter { PaymentReminder.isWaiting(it) },
                today = events.filter { it.eventDateKey == today },
                next = events.filter { it.eventDateKey > today }.take(5),
            )
        }
    }
}
