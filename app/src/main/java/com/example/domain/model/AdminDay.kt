package com.example.domain.model

/** What the restaurant has to know first: work that waits, today's events and the ones after. */
data class AdminDay(
    val waiting: List<OrderRecord>,
    val cancelRequests: Int,
    val unpaid: List<OrderRecord>,
    val unpaidCents: Long,
    val today: List<OrderRecord>,
    val next: List<OrderRecord>,
) {
    companion object {
        fun from(orders: List<OrderRecord>, today: String): AdminDay {
            val visible = orders.filterNot { it.deletedByAdmin }
            val events = visible
                .filter { it.eventDateKey.isNotBlank() && !it.isStopped }
                .sortedWith(compareBy({ it.eventDateKey }, { it.time.ifBlank { "99" } }))
            val unpaid = visible.filter { it.isUnpaidInvoice }
            return AdminDay(
                waiting = visible.filter { it.isWaiting },
                cancelRequests = visible.count { it.status == OrderStatus.CANCEL_REQUESTED },
                unpaid = unpaid,
                unpaidCents = unpaid.sumOf { Math.round((it.totalAmount?.takeIf(Double::isFinite) ?: 0.0) * 100) },
                today = events.filter { it.eventDateKey == today },
                next = events.filter { it.eventDateKey > today }.take(5),
            )
        }
    }
}
