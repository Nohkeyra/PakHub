package com.example.data.repository

import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.deletedOrders
import com.example.domain.model.visibleOrders
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

interface OrderRepository {
    fun observeOrders(uid: String, isAdmin: Boolean): Flow<OrderStreamResult>

    /** One read from the server; the copy on the phone only when the server does not answer. */
    suspend fun fetchOrders(uid: String, isAdmin: Boolean): FetchedOrders
}

data class FetchedOrders(val orders: List<OrderRecord>, val isOldCopy: Boolean)

sealed interface OrderStreamResult {
    /** [deleted] is for the admin, who can bring those back. */
    data class Success(val orders: List<OrderRecord>, val deleted: List<OrderRecord> = emptyList()) : OrderStreamResult
    data class Failure(val permissionDenied: Boolean, val detail: String) : OrderStreamResult
}

/**
 * Strictly read-only Firestore `(default)` listener aligned with production `firestore.rules`.
 * - Admin: reads every order; what was deleted is told apart by [visibleOrders]. No `limit` and no `orderBy`,
 *   like Pu's `useAdminOrders`: a limit without an order returns documents by id, so new orders
 *   could drop out silently, and an `orderBy` would hide old records that lack the field.
 * - Member: queries `whereEqualTo("userId", uid)` to satisfy rule proof.
 * No client writes ever occur here.
 */
class FirestoreOrderRepository(
    private val firestoreProvider: () -> FirebaseFirestore = { Firebase.firestore },
) : OrderRepository {

    override fun observeOrders(uid: String, isAdmin: Boolean): Flow<OrderStreamResult> = callbackFlow {
        val registration = ordersQuery(uid, isAdmin).addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(
                    OrderStreamResult.Failure(
                        permissionDenied = error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED,
                        detail = error.message ?: error.code.name,
                    ),
                )
                return@addSnapshotListener
            }

            val stored = parseOrders(snapshot)
            trySend(OrderStreamResult.Success(visibleOrders(stored, isAdmin), if (isAdmin) deletedOrders(stored) else emptyList()))
        }

        awaitClose { registration.remove() }
    }

    override suspend fun fetchOrders(uid: String, isAdmin: Boolean): FetchedOrders {
        val snapshot = ordersQuery(uid, isAdmin).get().await()
        return FetchedOrders(visibleOrders(parseOrders(snapshot), isAdmin), isOldCopy = snapshot.metadata.isFromCache)
    }

    private fun ordersQuery(uid: String, isAdmin: Boolean): Query {
        val orders = firestoreProvider().collection("orders")
        return if (isAdmin) orders else orders.whereEqualTo("userId", uid)
    }

    private fun parseOrders(snapshot: QuerySnapshot?): List<OrderRecord> =
        snapshot?.documents
            .orEmpty()
            .mapNotNull { doc -> parseOrder(doc) }
            .sortedWith(
                compareByDescending<OrderRecord> { it.createdAtMillis ?: Long.MIN_VALUE }
                    .thenBy { it.id },
            )

    private fun parseOrder(doc: DocumentSnapshot): OrderRecord? {
        val data = doc.data ?: return null
        val rawStatus = data.str("status")
        val quantity = data.intVal("quantity")
            .takeIf { it > 0 }
            ?: data.intVal("guests").takeIf { it > 0 }
            ?: data.intVal("pax")

        val eventDateRaw = data.dateString("eventDate")
            .ifBlank { data.dateString("date") }
            .ifBlank { data.str("dateTime") }

        val mealsList = (data["meals"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            .orEmpty()

        val paxByMealMap = (data["paxByMeal"] as? Map<*, *>)
            ?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val count = (v as? Number)?.toInt() ?: return@mapNotNull null
                key to count
            }
            ?.toMap()
            .orEmpty()

        val menuByMealMap = (data["menuByMeal"] as? Map<*, *>)
            ?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = v as? String ?: return@mapNotNull null
                key to value
            }
            ?.toMap()
            .orEmpty()

        val pricesMap = (data["prices"] as? Map<*, *>)
            ?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = (v as? Number)?.toDouble() ?: return@mapNotNull null
                if (!value.isFinite()) return@mapNotNull null
                key to value
            }
            ?.toMap()
            .orEmpty()

        return OrderRecord(
            id = doc.id,
            userId = data.str("userId").ifBlank { data.str("uid") },
            to = data.str("to").ifBlank { data.str("company") },
            department = data.str("department"),
            division = data.str("division"),
            attn = data.str("attn"),
            name = data.str("name"),
            contact = data.str("contact").ifBlank { data.str("phone") },
            email = data.str("email"),
            financeEmail = data.str("financeEmail"),
            billingAddress = data.str("billingAddress"),
            location = data.str("location"),
            locationDetails = data.str("locationDetails"),
            eventDateRaw = eventDateRaw,
            createdAtMillis = data.timestampMillis("createdAt")
                ?: data.timestampMillis("updatedAt"),
            quantity = quantity,
            paxByMeal = paxByMealMap,
            meals = mealsList,
            preparationType = data.str("preparationType"),
            menu = data.str("menu"),
            menuByMeal = menuByMealMap,
            notes = data.str("notes"),
            prices = pricesMap,
            deliveryCharge = data.doubleOrNull("deliveryCharge"),
            serviceChargeRate = data.doubleOrNull("serviceChargeRate"),
            serviceChargeAmount = data.doubleOrNull("serviceChargeAmount"),
            totalAmount = data.doubleOrNull("totalAmount"),
            invoiceNo = data.str("invoiceNo"),
            officialInvoiceNo = data.str("officialInvoiceNo"),
            invoiceBatchNo = data.str("invoiceBatchNo"),
            consolidatedInvoiceNo = data.str("consolidatedInvoiceNo"),
            quoteNo = data.str("quoteNo"),
            companyCode = data.str("companyCode"),
            billingMode = data.str("billingMode"),
            status = OrderStatus.fromRaw(rawStatus),
            rawStatus = rawStatus,
            paymentStatus = data.str("paymentStatus"),
            billedAt = data.dateString("billedAt"),
            invoiceDeliveryStatus = data.str("invoiceDeliveryStatus"),
            invoiceIssuedAt = data.str("invoiceIssuedAt"),
            paymentReminderStatus = data.str("paymentReminderStatus"),
            paymentReminderAt = data.str("paymentReminderAt"),
            deliveryStage = data.str("deliveryStage"),
            deliveryStageAt = data.dateString("deliveryStageAt"),
            deletedByAdmin = data["deletedByAdmin"] == true,
            deletedByUser = data["deletedByUser"] == true,
            time = data.str("time"),
            isPickup = isPickup(data["delivery"]),
            isDelivery = isDelivery(data["delivery"]),
            otwBatchId = data.str("otwBatchId"),
            latitude = ((data["locationCoordinates"] as? Map<*, *>)?.get("lat") as? Number)?.toDouble(),
            longitude = ((data["locationCoordinates"] as? Map<*, *>)?.get("lng") as? Number)?.toDouble(),
            invoiceDocumentId = data.str("invoiceDocumentId"),
            approvedAt = data.str("approvedAt"),
            billedAtRaw = data.str("billedAt"),
            customMenu = data.str("customMenu"),
            rejectionReasonCode = data.str("rejectionReasonCode"),
            cancellationCharge = data.doubleOrNull("cancellationCharge"),
        )
    }

    /** Port of `isSelfPickup` in `src/lib/orderCharges.ts`. */
    private fun isPickup(delivery: Any?): Boolean = when (delivery) {
        is String -> delivery.lowercase(Locale.ROOT) in setOf("pickup", "self_pickup", "self-pickup")
        is Map<*, *> -> listOf("method", "type", "mode", "deliveryType").any { isPickup(delivery[it] as? String) }
        else -> false
    }

    /** Port of `deliveryOrder` in `server/services/otwOrders.ts`. */
    private fun isDelivery(delivery: Any?): Boolean =
        delivery == "delivery" || (delivery as? Map<*, *>)?.get("type") == "delivery"

    private fun Map<String, Any>.str(key: String): String =
        (this[key] as? String)?.trim().orEmpty()

    private fun Map<String, Any>.intVal(key: String): Int =
        (this[key] as? Number)?.toInt() ?: 0

    private fun Map<String, Any>.doubleOrNull(key: String): Double? =
        when (val value = this[key]) {
            is Number -> value.toDouble().takeIf { it.isFinite() }
            is String -> value.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
            else -> null
        }

    private fun Map<String, Any>.dateString(key: String): String =
        when (val value = this[key]) {
            is String -> value.trim()
            is Timestamp -> isoDateFormat().format(value.toDate())
            is Date -> isoDateFormat().format(value)
            else -> ""
        }

    private fun Map<String, Any>.timestampMillis(key: String): Long? =
        when (val value = this[key]) {
            is Timestamp -> value.toDate().time
            is Date -> value.time
            is Number -> value.toLong()
            is String -> parseIsoMillis(value.trim())
            is Map<*, *> -> {
                val seconds = (value["seconds"] as? Number)?.toLong()
                    ?: (value["_seconds"] as? Number)?.toLong()
                seconds?.times(1000L)
            }
            else -> null
        }

    private fun parseIsoMillis(raw: String): Long? {
        if (raw.isBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd",
        )
        for (pattern in patterns) {
            runCatching {
                SimpleDateFormat(pattern, Locale.ROOT).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(raw)?.time
            }.getOrNull()?.let { return it }
        }
        return null
    }

    private fun isoDateFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
        }
}
