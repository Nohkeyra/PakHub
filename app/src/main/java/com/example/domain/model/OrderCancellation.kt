package com.example.domain.model

import com.example.domain.billing.OrderPricing
import com.example.domain.booking.BookingPolicy
import com.example.domain.delivery.OtwGroup

/** Why the customer cannot ask to cancel in the app. */
enum class CancelBlock { STATUS, ON_THE_WAY, TOO_LATE }

/** Port of `src/lib/orderCancellation.ts` in Pu. The server checks the same rules again. */
object OrderCancellation {
    /** Until this long before the event the customer asks in the app; after that by phone. */
    const val REQUEST_HOURS = 10

    private const val MAX_CHARGE_CENTS = 100_000_000L
    private val THOUSANDS = Regex("^\\d{1,3}(,\\d{3})+(?=\\.|$)")

    /**
     * What the admin typed as the charge, in cents; null when it is not an amount.
     * "1,500.00" is one thousand five hundred. Any other comma is a mistake, never a decimal point.
     */
    fun parseCharge(text: String): Long? {
        val plain = THOUSANDS.replace(text.trim()) { it.value.replace(",", "") }
        return OrderPricing.parseHundredths(plain)?.takeIf { it in 1..MAX_CHARGE_CENTS }
    }
}

/** Null when the customer may ask to cancel in the app. */
fun OrderRecord.cancelBlock(now: Long = System.currentTimeMillis()): CancelBlock? {
    if (isRemovedByRestaurant) return CancelBlock.STATUS
    if (status != OrderStatus.PENDING && status != OrderStatus.APPROVED && status != OrderStatus.BILLED) return CancelBlock.STATUS
    if (effectiveDeliveryStage.isNotBlank()) return CancelBlock.ON_THE_WAY
    // An order without a readable time starts with its day.
    val start = BookingPolicy.eventMillis(eventDateKey, "00:00")?.plus((OtwGroup.minuteOf(time) ?: 0) * 60_000L) ?: return null
    return if (start - now < OrderCancellation.REQUEST_HOURS * 3_600_000L) CancelBlock.TOO_LATE else null
}
