package com.example.domain.model

import com.example.domain.billing.OrderPricing

/** The one thing to do next with an order. Everything else on the order sheet is optional. */
enum class OrderStep {
    // Restaurant
    DECIDE, PRICE, ON_THE_WAY, DELIVERED, MARK_PAID,

    // Customer
    REMIND, TRACK, OPEN_INVOICE, REORDER,
}

/** Null when the order needs nothing more. */
fun OrderRecord.nextStep(isAdmin: Boolean): OrderStep? = if (isAdmin) restaurantStep() else customerStep()

private fun OrderRecord.restaurantStep(): OrderStep? = when {
    status == OrderStatus.CANCEL_REQUESTED -> OrderStep.DECIDE
    isStopped -> null
    OrderPricing.canPrice(this) && (totalAmount ?: 0.0) <= 0.0 -> OrderStep.PRICE
    isOnTheWay -> OrderStep.DELIVERED
    // Nobody drives to a customer who collects the food.
    canUpdateDeliveryStage && !isPickup -> OrderStep.ON_THE_WAY
    isUnpaidInvoice -> OrderStep.MARK_PAID
    else -> null
}

private fun OrderRecord.customerStep(): OrderStep? = when {
    isRemovedByRestaurant -> OrderStep.REORDER
    status == OrderStatus.PENDING -> OrderStep.REMIND
    isOnTheWay -> OrderStep.TRACK
    isStopped -> OrderStep.REORDER
    hasIssuedInvoice -> OrderStep.OPEN_INVOICE
    // Approved, but the prices or the invoice are still to come.
    status == OrderStatus.APPROVED && effectiveDeliveryStage.isBlank() -> OrderStep.REMIND
    else -> null
}
