package com.example.domain.model

import com.example.domain.billing.FinanceOffice
import com.example.domain.billing.formatCents
import kotlin.math.roundToLong
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Strictly mirrors production `src/types.ts` and `src/lib/invoiceBatch.ts`
 * so native Android agrees 100% with the Express backend and web/Capacitor apps.
 */
enum class OrderStatus(val raw: String) {
    PENDING("pending"),
    APPROVED("approved"),
    BILLED("billed"),
    IN_TRANSIT("in_transit"),
    DELIVERED("delivered"),
    COMPLETED("completed"),
    CANCEL_REQUESTED("cancel_requested"),
    CANCELLED("cancelled"),
    REJECTED("rejected"),
    UNKNOWN("unknown");

    companion object {
        fun fromRaw(value: String?): OrderStatus {
            val normalized = value?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return when (normalized) {
                "pending", "baharu" -> PENDING
                "approved", "diluluskan" -> APPROVED
                "billed", "dibilkan" -> BILLED
                "in_transit" -> IN_TRANSIT
                "delivered" -> DELIVERED
                "completed" -> COMPLETED
                "cancel_requested" -> CANCEL_REQUESTED
                "cancelled" -> CANCELLED
                "rejected" -> REJECTED
                else -> UNKNOWN
            }
        }
    }
}

enum class DocumentFilter {
    ALL,
    INVOICES,
    QUOTATIONS,
    PENDING,
    UNPAID,
}

enum class OfficialPdfType(val apiValue: String) {
    INVOICE("invoice"),
    QUOTATION("quotation"),
}

data class OrderRecord(
    val id: String,
    val userId: String = "",
    val to: String = "",
    val department: String = "",
    val division: String = "",
    val attn: String = "",
    val name: String = "",
    val contact: String = "",
    val email: String = "",
    /** The finance office that accepted this order's invoice; the server never puts another one here. */
    val financeEmail: String = "",
    val billingAddress: String = "",
    val location: String = "",
    val locationDetails: String = "",
    val eventDateRaw: String = "",
    val createdAtMillis: Long? = null,
    val quantity: Int = 0,
    val paxByMeal: Map<String, Int> = emptyMap(),
    val meals: List<String> = emptyList(),
    val preparationType: String = "",
    val menu: String = "",
    val menuByMeal: Map<String, String> = emptyMap(),
    val notes: String = "",
    val prices: Map<String, Double> = emptyMap(),
    val deliveryCharge: Double? = null,
    val serviceChargeRate: Double? = null,
    val serviceChargeAmount: Double? = null,
    val totalAmount: Double? = null,
    val invoiceNo: String = "",
    val officialInvoiceNo: String = "",
    val invoiceBatchNo: String = "",
    val consolidatedInvoiceNo: String = "",
    val quoteNo: String = "",
    val companyCode: String = "",
    val billingMode: String = "",
    val status: OrderStatus = OrderStatus.UNKNOWN,
    val rawStatus: String = "",
    val paymentStatus: String = "",
    val billedAt: String = "",
    val invoiceDeliveryStatus: String = "",
    /** When the consolidated invoice was issued; blank on an invoice of its own. */
    val invoiceIssuedAt: String = "",
    /** The last payment reminder: queued, delivered, failed or uncertain. Only the server writes it. */
    val paymentReminderStatus: String = "",
    val paymentReminderAt: String = "",
    val deliveryStage: String = "",
    val deliveryStageAt: String = "",
    val deletedByAdmin: Boolean = false,
    val deletedByUser: Boolean = false,
    /** HH:mm, Malaysia time. */
    val time: String = "",
    val isPickup: Boolean = false,
    /** Written as a delivery; an older order may say neither this nor pickup. */
    val isDelivery: Boolean = false,
    /** Set while and after this order travels in a group. */
    val otwBatchId: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val invoiceDocumentId: String = "",
    val approvedAt: String = "",
    val billedAtRaw: String = "",
    val customMenu: String = "",
    /** One of `RejectionReason`; blank when the restaurant gave none. */
    val rejectionReasonCode: String = "",
    /** What the customer pays for a cancelled order, in ringgit. Told to the customer, not invoiced. */
    val cancellationCharge: Double? = null,
) {
    /** Port of `hasIndividualInvoice` in `src/lib/billingMode.ts`. */
    val hasOwnInvoice: Boolean
        get() = invoiceBatchNo.isBlank() && consolidatedInvoiceNo.isBlank() &&
            (invoiceDocumentId.isNotBlank() || hasIssuedInvoice)

    /** yyyy-MM-dd, or blank when the stored date is not in that form. */
    val eventDateKey: String
        get() = eventDateRaw.take(10).takeIf { ISO_DATE.matches(it) }.orEmpty()

    /**
     * Exact port of `hasIssuedInvoice` from `src/lib/invoiceBatch.ts`.
     * A reserved RW number alone is NEVER evidence of an issued invoice.
     */
    val hasIssuedInvoice: Boolean
        get() {
            if (invoiceBatchNo.isNotBlank()) return true
            val candidate = officialInvoiceNo.trim().ifBlank { invoiceNo.trim() }
            val matchesPattern = OFFICIAL_OR_LEGACY_RW_REGEX.matches(candidate)
            val validTotal = totalAmount != null && totalAmount.isFinite() && totalAmount > 0.0
            val billedLikeStatus = status in BILLED_ISSUED_STATUSES ||
                rawStatus.trim().lowercase(Locale.ROOT) == "dibilkan"
            return matchesPattern && validTotal && (billedLikeStatus || billedAt.isNotBlank())
        }

    /**
     * Exact port of `storedInvoiceNumber` from `src/lib/invoiceBatch.ts`.
     */
    val storedInvoiceNumber: String
        get() {
            if (invoiceBatchNo.isNotBlank()) {
                return consolidatedInvoiceNo.trim().ifBlank { invoiceBatchNo.trim() }
            }
            return officialInvoiceNo.trim().ifBlank { invoiceNo.trim() }
        }

    /**
     * Authoritative issued invoice number — empty if not actually issued.
     */
    val issuedInvoiceNumber: String
        get() = if (hasIssuedInvoice) storedInvoiceNumber else ""

    /** The server keeps versions of an invoice of its own, not of one that several orders share. */
    val hasInvoiceVersions: Boolean
        get() = hasIssuedInvoice && invoiceBatchNo.isBlank() && issuedInvoiceNumber.isNotBlank()

    val isPaid: Boolean
        get() = paymentStatus.trim().equals("paid", ignoreCase = true)

    val isStopped: Boolean
        get() = status == OrderStatus.CANCELLED || status == OrderStatus.REJECTED

    /** Waits for a decision from the restaurant. */
    val isWaiting: Boolean
        get() = status == OrderStatus.PENDING || status == OrderStatus.APPROVED || status == OrderStatus.CANCEL_REQUESTED

    val isUnpaidInvoice: Boolean
        get() = hasIssuedInvoice && !isPaid && !isStopped

    val displayClientTitle: String
        get() {
            val company = to.trim()
            return if (company.isNotBlank() && !company.equals("Majlis Persendirian", ignoreCase = true)) {
                company
            } else {
                name.trim().ifBlank { company.ifBlank { id } }
            }
        }

    /** The dishes without the names of the meals: "Tengahari: Ayam, Ikan" becomes "Ayam, Ikan". */
    val dishNames: String
        get() = menu.split(" | ").map { it.substringAfter(": ").trim() }.filter { it.isNotBlank() }.joinToString(", ")

    val displayEventDate: String
        get() = formatMalaysiaDate(eventDateRaw, createdAtMillis)

    val displayTotalMyr: String
        get() = totalAmount?.takeIf { it.isFinite() && it > 0.0 }?.let { formatMyr(it) } ?: "—"

    val documentReferenceLabel: String
        get() = when {
            issuedInvoiceNumber.isNotBlank() -> issuedInvoiceNumber
            quoteNo.isNotBlank() -> quoteNo.trim()
            else -> id.take(8).uppercase(Locale.ROOT)
        }

    val hasValidPetronasCodeFormat: Boolean
        get() = FOUR_DIGIT_CODE_REGEX.matches(companyCode.trim())

    /**
     * Mirrors `canRecordOrderPayment` on the server: invoiced orders only.
     */
    val canTogglePayment: Boolean
        get() = hasIssuedInvoice

    /**
     * Mirrors `riderRoutes.ts` line 49 eligibility for manual delivery stage updates.
     */
    val canUpdateDeliveryStage: Boolean
        get() = status in DELIVERY_ELIGIBLE_STATUSES && effectiveDeliveryStage != "delivered"

    val effectiveDeliveryStage: String
        get() = when {
            deliveryStage == "on_the_way" || deliveryStage == "delivered" -> deliveryStage
            status == OrderStatus.IN_TRANSIT -> "on_the_way"
            status == OrderStatus.DELIVERED || status == OrderStatus.COMPLETED -> "delivered"
            else -> ""
        }

    /** The food is on the road right now: not an old order whose stage was never closed. */
    val isOnTheWay: Boolean
        get() = status in DELIVERY_ELIGIBLE_STATUSES && effectiveDeliveryStage == "on_the_way"

    /**
     * Mirrors `VALID_STATUS_TRANSITIONS` from `src/lib/orderStatus.ts`.
     * Omits `billed` from quick-status buttons when unpriced (total <= 0) because the server
     * requires unit prices > RM 0.00 before issuing an RW invoice.
     */
    val allowedQuickStatusTransitions: List<OrderStatus>
        get() = when (status) {
            OrderStatus.PENDING -> listOf(OrderStatus.APPROVED, OrderStatus.REJECTED, OrderStatus.CANCELLED)
            OrderStatus.APPROVED -> listOf(OrderStatus.CANCELLED)
            OrderStatus.BILLED -> listOf(OrderStatus.COMPLETED, OrderStatus.CANCELLED)
            OrderStatus.IN_TRANSIT -> listOf(OrderStatus.DELIVERED, OrderStatus.COMPLETED, OrderStatus.CANCELLED)
            OrderStatus.DELIVERED -> listOf(OrderStatus.COMPLETED)
            // CANCEL_REQUESTED has an answer of its own: cancel, cancel with a charge, or keep the order.
            else -> emptyList()
        }

    val canEmailIssuedInvoice: Boolean
        get() = hasIssuedInvoice && status in EMAIL_ELIGIBLE_STATUSES

    companion object {
        private val ISO_DATE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        private val OFFICIAL_OR_LEGACY_RW_REGEX = Regex("^RW(?:\\d{6}$|[ _-].+)", RegexOption.IGNORE_CASE)
        private val FOUR_DIGIT_CODE_REGEX = Regex("^\\d{4}$")
        private val BILLED_ISSUED_STATUSES = setOf(
            OrderStatus.BILLED,
            OrderStatus.IN_TRANSIT,
            OrderStatus.DELIVERED,
            OrderStatus.COMPLETED,
        )
        private val DELIVERY_ELIGIBLE_STATUSES = setOf(
            OrderStatus.APPROVED,
            OrderStatus.BILLED,
            OrderStatus.IN_TRANSIT,
        )
        private val EMAIL_ELIGIBLE_STATUSES = setOf(
            OrderStatus.BILLED,
            OrderStatus.IN_TRANSIT,
            OrderStatus.DELIVERED,
            OrderStatus.COMPLETED,
        )
    }
}

data class CompanyPresetRecord(
    val id: String,
    val userId: String = "",
    val presetName: String = "",
    val companyName: String = "",
    val companyCode: String = "",
    val department: String = "",
    val division: String = "",
    val billingAddress: String = "",
    val deliveryAddress: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
) {
    val displayTitle: String
        get() = presetName.trim().ifBlank { companyName.trim().ifBlank { id } }

    val hasFourDigitCode: Boolean
        get() = FOUR_DIGIT_CODE_REGEX.matches(companyCode.trim())

    companion object {
        private val FOUR_DIGIT_CODE_REGEX = Regex("^\\d{4}$")
    }
}

data class UserProfileRecord(
    val uid: String,
    val name: String = "",
    val email: String = "",
    val contact: String = "",
    val company: String = "",
    val companyCode: String = "",
    val department: String = "",
    val division: String = "",
    val billingAddress: String = "",
    /** The same one as in Pu: filled in once in one app, it is there in the other. */
    val financeOffice: FinanceOffice = FinanceOffice(),
    /** The head of the customer's company, "Attn" on the invoice. The customer is the person in charge. */
    val attn: String = "",
    val savedLocations: List<SavedLocation> = emptyList(),
    /** What the customer switched off; a missing field on the server means on. */
    val muted: Set<CustomerNotice> = emptySet(),
)

/** The switches the server checks before a push and an e-mail: `statusPreferenceKey` in Pu's `emailService.ts`. */
enum class CustomerNotice(val field: String) {
    STATUS("notifyOrderStatus"),
    BILL("notifyBilledUpdates"),
    CANCELLATION("notifyCancelApproval"),
}

data class CachedPdfDocument(
    val orderId: String,
    val absolutePath: String,
    val displayFileName: String,
    val docType: OfficialPdfType,
    val lang: String,
)

enum class PaymentAdviceFilter {
    ALL,
    NEEDS_REVIEW,
    MATCHED,
    REVIEWED,
}

data class PaymentAdviceItem(
    val id: String,
    val subject: String = "",
    val from: String = "",
    val receivedAt: String = "",
    val excerpt: String = "",
    val status: String = "received",
    val reviewReason: String = "",
    val invoiceNumbers: List<String> = emptyList(),
    val matchedInvoices: List<String> = emptyList(),
    val matchedOrderIds: List<String> = emptyList(),
) {
    /**
     * Exact mirror of `isUnreviewedAdvice` in `src/lib/paymentAdvice.ts`.
     */
    val isUnreviewed: Boolean
        get() {
            val normalized = status.trim().lowercase(Locale.ROOT)
            return normalized == "received" || normalized == "needs_review"
        }

    val isMatched: Boolean
        get() = status.trim().equals("matched", ignoreCase = true)

    val isReviewed: Boolean
        get() = status.trim().equals("reviewed", ignoreCase = true)

    val displayReceivedAt: String
        get() = formatMalaysiaDateTime(receivedAt)
}

private val ISO_DATETIME_PREFIX = Regex("^(\\d{4})-(\\d{2})-(\\d{2})[T ](\\d{2}):(\\d{2})")

fun formatMalaysiaDateTime(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return "—"
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )
    for (p in patterns) {
        // Each pattern on its own: a time without milliseconds fails the first one.
        runCatching {
            val parsed = SimpleDateFormat(p, Locale.ROOT).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(trimmed)
            if (parsed != null) {
                return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
                }.format(parsed)
            }
        }
    }
    ISO_DATETIME_PREFIX.find(trimmed)?.let { m ->
        val (y, mo, d, h, min) = m.destructured
        return "$d/$mo/$y $h:$min"
    }
    return formatMalaysiaDate(trimmed, null)
}

enum class PdfErrorReason {
    UNAUTHORIZED,
    NOT_FOUND,
    NOT_ISSUED_YET,
    INVALID_PDF,
    NETWORK_OR_SERVER,
}

sealed interface LiveDataState<out T> {
    data object Loading : LiveDataState<Nothing>
    data class Ready<T>(val data: T) : LiveDataState<T>
    data class Error(val permissionDenied: Boolean, val detail: String) : LiveDataState<Nothing>
}

sealed interface PdfViewerUiState {
    data object Idle : PdfViewerUiState
    data class Loading(
        val orderId: String,
        val docType: OfficialPdfType,
        val lang: String,
        val title: String,
    ) : PdfViewerUiState

    data class Ready(
        val document: CachedPdfDocument,
        val title: String,
    ) : PdfViewerUiState

    data class Error(
        val orderId: String,
        val docType: OfficialPdfType,
        val lang: String,
        val title: String,
        val reason: PdfErrorReason,
        val detail: String,
    ) : PdfViewerUiState
}

/** 1601.0 to "RM 1,601.00", the same on every phone. */
fun formatMyr(amount: Double): String {
    return formatCents((amount * 100).roundToLong())
}

private val ISO_DATE_PREFIX = Regex("^(\\d{4})-(\\d{2})-(\\d{2})")
private val DMY_DATE_PREFIX = Regex("^(\\d{2})[/-](\\d{2})[/-](\\d{4})")

fun formatMalaysiaDate(raw: String, fallbackMillis: Long?): String {
    val trimmed = raw.trim()
    ISO_DATE_PREFIX.find(trimmed)?.let { match ->
        val (y, m, d) = match.destructured
        return "$d/$m/$y"
    }
    DMY_DATE_PREFIX.find(trimmed)?.let { match ->
        val (d, m, y) = match.destructured
        return "$d/$m/$y"
    }
    if (fallbackMillis != null && fallbackMillis > 0L) {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
        }
        return sdf.format(Date(fallbackMillis))
    }
    return trimmed.ifBlank { "—" }
}
