package com.example.domain.billing

import com.example.domain.model.OrderRecord
import java.util.Locale

/** Who an invoice e-mail goes to. [cc] is blank when the invoice already goes to the customer. */
data class InvoiceRecipients(val to: String, val cc: String = "")

/**
 * The same rule as Pu's `src/lib/invoiceRecipients.ts`: the finance office the customer named gets
 * the invoice and the customer a copy. Without one, the customer gets it as before. Every other
 * e-mail keeps going to the customer.
 */
object FinanceEmail {
    const val MAX_LENGTH = 150

    // One plain address, so it can never become a list of recipients.
    private val ONE_ADDRESS = Regex(
        "^[a-z0-9.!#$%&'*+/=?^_`{|}~-]{1,64}@[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)+$",
    )

    /** The address in lower case, or blank when it is empty or not exactly one plain address. */
    fun normalize(value: String): String =
        value.trim().lowercase(Locale.ROOT).takeIf { it.length <= MAX_LENGTH && ONE_ADDRESS.matches(it) }.orEmpty()

    /** Something was typed that cannot be used. Empty is fine: the field is optional. */
    fun isInvalid(value: String): Boolean = value.isNotBlank() && normalize(value).isBlank()

    fun recipientsOf(order: OrderRecord): InvoiceRecipients {
        val customer = order.email.trim()
        val finance = normalize(order.financeEmail)
        if (finance.isBlank()) return InvoiceRecipients(customer)
        return InvoiceRecipients(finance, normalize(customer).takeIf { it != finance }.orEmpty())
    }

    /**
     * An order on a consolidated invoice, with the address its fellow orders name when it names none
     * itself. Two different addresses decide nothing: the customer stays the recipient.
     */
    fun withBatch(order: OrderRecord, orders: List<OrderRecord>): OrderRecord {
        if (order.invoiceBatchNo.isBlank() || order.financeEmail.isNotBlank()) return order
        val named = orders.filter { it.invoiceBatchNo == order.invoiceBatchNo }
            .map { normalize(it.financeEmail) }.filter { it.isNotBlank() }.distinct()
        return named.singleOrNull()?.let { order.copy(financeEmail = it) } ?: order
    }
}
