package com.example.domain.model

private val OVER = setOf(OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.DELIVERED, OrderStatus.COMPLETED)

/** Port of `src/lib/orderRemoval.ts` in Pu. A customer hides an invoice once it is paid, or an order the restaurant removed. */
val OrderRecord.canHideOwn: Boolean
    get() = deletedByAdmin || isPaid

/** Removed while the customer still expected it. Tidying a paid or finished order is no news to them. */
val OrderRecord.isRemovedByRestaurant: Boolean
    get() = deletedByAdmin && !isPaid && status !in OVER

/** A debt that left the list of debts by being deleted, before unpaid invoices were kept. */
val OrderRecord.wasUnpaidWhenDeleted: Boolean
    get() = copy(deletedByAdmin = false).isUnpaidInvoice

/** What each side sees. An unpaid invoice shows again to the customer, also when it was hidden before this rule. */
fun visibleOrders(orders: List<OrderRecord>, isAdmin: Boolean): List<OrderRecord> =
    orders.filter { if (isAdmin) !it.deletedByAdmin else !it.deletedByUser || it.isUnpaidInvoice }

/** What the restaurant deleted: lost debts first, then the newest. */
fun deletedOrders(orders: List<OrderRecord>): List<OrderRecord> =
    orders.filter { it.deletedByAdmin }
        .sortedWith(compareByDescending<OrderRecord> { it.wasUnpaidWhenDeleted }.thenByDescending { it.createdAtMillis ?: 0 })
