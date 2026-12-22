package com.example.domain.billing

import com.example.domain.booking.SAVED_COMPANIES
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import java.text.Normalizer
import java.util.Locale

/** Money is counted in whole cents, as in `src/lib/orderCharges.ts` of Pu. */
data class OrderQuote(
    val pricesCents: Map<String, Long>,
    val foodCents: Long,
    val serviceRateHundredths: Long,
    val serviceCents: Long,
    val deliveryCents: Long,
) {
    val totalCents: Long get() = foodCents + serviceCents + deliveryCents
}

object OrderPricing {
    const val DEFAULT_BUFFET_RATE = "10"
    private const val MAX_TOTAL_CENTS = 10_000_000_000L
    private const val MAX_CHARGE_CENTS = 100_000_000L
    private val AMOUNT_REGEX = Regex("^(\\d{1,7})(?:\\.(\\d{1,2}))?$")
    private val WHITESPACE = Regex("\\s+")

    /** "12.5" to 1250. Null when it is not an amount with at most two decimals. */
    fun parseHundredths(text: String): Long? {
        val (whole, decimals) = AMOUNT_REGEX.find(text.trim())?.destructured ?: return null
        return whole.toLong() * 100 + decimals.padEnd(2, '0').toLong()
    }

    fun mealsOf(order: OrderRecord): List<String> = order.meals.ifEmpty { listOf("default") }

    fun paxOf(order: OrderRecord, meal: String): Int = order.paxByMeal[meal]?.takeIf { it > 0 } ?: order.quantity

    /** Null while an amount is missing or not allowed. The server calculates the same total again. */
    fun quote(
        order: OrderRecord,
        pricesCents: Map<String, Long?>,
        deliveryCents: Long?,
        serviceRateHundredths: Long?,
    ): OrderQuote? {
        if (order.quantity <= 0) return null
        val prices = mealsOf(order).associateWith { meal ->
            pricesCents[meal]?.takeIf { it in 1..MAX_CHARGE_CENTS } ?: return null
        }
        val delivery = if (order.isPickup) 0 else deliveryCents?.takeIf { it in 0..MAX_CHARGE_CENTS } ?: return null
        val rate = if (order.preparationType == "buffet") {
            serviceRateHundredths?.takeIf { it in 0..10_000 } ?: return null
        } else {
            0
        }
        val food = prices.entries.sumOf { (meal, price) -> price * paxOf(order, meal) }
        val quote = OrderQuote(prices, food, rate, (food * rate + 5_000) / 10_000, delivery)
        return quote.takeIf { it.totalCents in 1..MAX_TOTAL_CENTS }
    }

    /** A paid invoice, or an order on a saved consolidated invoice, may not be priced again. */
    fun canPrice(order: OrderRecord): Boolean = order.status in PRICEABLE &&
        order.invoiceBatchNo.isBlank() && !(order.isPaid && order.hasOwnInvoice)

    /** Same text normalisation as `invoiceMatchText`, used to compare client names. */
    fun matchText(text: String): String = Normalizer
        .normalize(text.trim().replace(WHITESPACE, " "), Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)

    fun billingAddress(order: OrderRecord): String = order.billingAddress.ifBlank {
        SAVED_COMPANIES.firstOrNull { matchText(it) == matchText(order.to) }?.substringAfter(", ", "").orEmpty()
    }

    fun isAwaitingConsolidation(order: OrderRecord): Boolean = order.billingMode == "consolidated" &&
        order.invoiceBatchNo.isBlank() && !order.hasOwnInvoice &&
        order.status in CONSOLIDATABLE && (order.totalAmount ?: 0.0) > 0

    /** Orders that may share one consolidated invoice: same company, address, email and person. */
    fun consolidationGroups(orders: List<OrderRecord>): List<List<OrderRecord>> = orders
        .filter(::isAwaitingConsolidation)
        .groupBy { order -> listOf(order.to, billingAddress(order), order.email, order.name).map(::matchText) }
        .values
        .map { group -> group.sortedBy { it.eventDateRaw } }

    private val PRICEABLE = setOf(
        OrderStatus.PENDING, OrderStatus.APPROVED, OrderStatus.BILLED, OrderStatus.CANCEL_REQUESTED,
    )
    private val CONSOLIDATABLE = setOf(
        OrderStatus.APPROVED, OrderStatus.BILLED, OrderStatus.IN_TRANSIT, OrderStatus.DELIVERED, OrderStatus.COMPLETED,
    )
}

/** 1234550 to "RM 12,345.50". */
fun formatCents(cents: Long): String = String.format(Locale.ROOT, "RM %,d.%02d", cents / 100, cents % 100)

/** Reasons the customer reads in the rejection email; the server stores only the code. */
enum class RejectionReason(val code: String) { FULL("full"), DATE("date"), PAX("pax"), AREA("area") }
