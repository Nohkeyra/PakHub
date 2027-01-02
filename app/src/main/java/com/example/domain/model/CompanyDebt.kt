package com.example.domain.model

import com.example.domain.billing.PaymentReminder

/** An unpaid invoice. A consolidated one covers several [orders] and is one debt. */
data class UnpaidInvoice(val number: String, val orders: List<OrderRecord>, val cents: Long, val days: Int?) {
    val first: OrderRecord get() = orders.first()

    companion object {
        /** The one that has waited longest first. */
        fun listOf(orders: List<OrderRecord>, now: Long = System.currentTimeMillis()): List<UnpaidInvoice> =
            orders.filter { it.isUnpaidInvoice && !it.deletedByAdmin }
                .groupBy { it.issuedInvoiceNumber.ifBlank { it.id } }
                .map { (number, same) ->
                    UnpaidInvoice(number, same, same.sumOf(::centsOf), same.mapNotNull { PaymentReminder.ageDays(it, now) }.maxOrNull())
                }
                .sortedWith(compareByDescending<UnpaidInvoice> { it.days ?: -1 }.thenBy { it.number })

        fun centsOf(order: OrderRecord): Long = Math.round((order.totalAmount?.takeIf(Double::isFinite) ?: 0.0) * 100)
    }
}

/** What one company still owes, over all its invoices. */
data class CompanyDebt(val company: String, val invoices: List<UnpaidInvoice>) {
    val cents: Long = invoices.sumOf { it.cents }
    val oldestDays: Int? = invoices.mapNotNull { it.days }.maxOrNull()

    companion object {
        /** The largest debt first. */
        fun from(orders: List<OrderRecord>, now: Long = System.currentTimeMillis()): List<CompanyDebt> =
            UnpaidInvoice.listOf(orders, now)
                .groupBy { it.first.displayClientTitle.trim().lowercase().replace(Regex("\\s+"), " ") }
                .values.map { CompanyDebt(it.first().first.displayClientTitle, it) }
                .sortedByDescending { it.cents }
    }
}
