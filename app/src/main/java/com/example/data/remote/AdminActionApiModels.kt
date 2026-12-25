package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class UpdateOrderStatusRequestDto(
    @Json(name = "status") val status: String,
    /** In ringgit, and only with `cancelled`. Left out when there is none. */
    @Json(name = "cancellationCharge") val cancellationCharge: Double? = null,
)

@JsonClass(generateAdapter = true)
data class UpdateOrderStatusResponseDto(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "invoiceNo") val invoiceNo: String? = null,
    @Json(name = "error") val error: String? = null,
)

@JsonClass(generateAdapter = true)
data class UpdatePaymentStatusRequestDto(
    @Json(name = "paymentStatus") val paymentStatus: String,
)

@JsonClass(generateAdapter = true)
data class UpdatePaymentStatusResponseDto(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "orderId") val orderId: String? = null,
    @Json(name = "paymentStatus") val paymentStatus: String? = null,
    @Json(name = "paidAt") val paidAt: String? = null,
    @Json(name = "paymentVerifiedBy") val paymentVerifiedBy: String? = null,
    @Json(name = "error") val error: String? = null,
)

@JsonClass(generateAdapter = true)
data class UpdateDeliveryStageRequestDto(
    @Json(name = "stage") val stage: String,
)

@JsonClass(generateAdapter = true)
data class UpdateDeliveryStageResponseDto(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "deliveryStage") val deliveryStage: String? = null,
    @Json(name = "code") val code: String? = null,
)

@JsonClass(generateAdapter = true)
data class InvoiceEmailPreviewRequestDto(
    @Json(name = "orderId") val orderId: String,
    @Json(name = "email") val email: String,
    @Json(name = "cc") val cc: String? = null,
    @Json(name = "lang") val lang: String,
    @Json(name = "submissionMode") val submissionMode: String,
    /** The admin confirmed that this invoice goes to PETRONAS Email Collector; the server refuses it otherwise. */
    @Json(name = "collectorEligible") val collectorEligible: Boolean? = null,
    @Json(name = "supportingFiles") val supportingFiles: List<SupportingFileDto>? = null,
)

@JsonClass(generateAdapter = true)
data class SupportingFileDto(
    @Json(name = "filename") val filename: String,
    @Json(name = "contentBase64") val contentBase64: String,
)

@JsonClass(generateAdapter = true)
data class InvoiceEmailPreviewPayloadDto(
    @Json(name = "id") val id: String,
    @Json(name = "email") val email: String,
    @Json(name = "subject") val subject: String,
    @Json(name = "text") val text: String,
    @Json(name = "filename") val filename: String,
    @Json(name = "cc") val cc: String? = null,
    @Json(name = "invoiceNumbers") val invoiceNumbers: List<String> = emptyList(),
    @Json(name = "expiresAt") val expiresAt: Long = 0L,
    @Json(name = "submissionMode") val submissionMode: String = "standard",
    @Json(name = "companyCode") val companyCode: String? = null,
    @Json(name = "totalBytes") val totalBytes: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class InvoiceEmailPreviewResponseDto(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "preview") val preview: InvoiceEmailPreviewPayloadDto? = null,
    @Json(name = "error") val error: String? = null,
)

@JsonClass(generateAdapter = true)
data class SendInvoiceRequestDto(
    @Json(name = "previewId") val previewId: String,
)

@JsonClass(generateAdapter = true)
data class SendInvoiceResponseDto(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "status") val status: String? = null,
    @Json(name = "jobId") val jobId: String? = null,
    @Json(name = "error") val error: String? = null,
)

@JsonClass(generateAdapter = true)
data class SendInvoiceWhatsappRequestDto(
    @Json(name = "orderId") val orderId: String,
    @Json(name = "recipientPhone") val recipientPhone: String,
    @Json(name = "lang") val lang: String,
)

@JsonClass(generateAdapter = true)
data class SendInvoiceWhatsappResponseDto(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "messageId") val messageId: String? = null,
    /** A wa.me link with the invoice message typed in. The server sends nothing itself. */
    @Json(name = "whatsappUrl") val whatsappUrl: String? = null,
    @Json(name = "error") val error: String? = null,
)

@JsonClass(generateAdapter = true)
data class GenericApiErrorDto(
    @Json(name = "error") val error: String? = null,
    @Json(name = "code") val code: String? = null,
)

@JsonClass(generateAdapter = true)
data class PaymentAdviceMessageDto(
    @Json(name = "id") val id: String,
    @Json(name = "subject") val subject: String = "",
    @Json(name = "from") val from: String = "",
    @Json(name = "receivedAt") val receivedAt: String = "",
    @Json(name = "excerpt") val excerpt: String = "",
    @Json(name = "status") val status: String = "received",
    @Json(name = "reviewReason") val reviewReason: String = "",
    @Json(name = "invoiceNumbers") val invoiceNumbers: List<String> = emptyList(),
    @Json(name = "matchedInvoices") val matchedInvoices: List<String> = emptyList(),
    @Json(name = "matchedOrderIds") val matchedOrderIds: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class PaymentAdviceListResponseDto(
    @Json(name = "messages") val messages: List<PaymentAdviceMessageDto> = emptyList(),
    @Json(name = "unreviewedCount") val unreviewedCount: Int = 0,
    @Json(name = "error") val error: String? = null,
)

@JsonClass(generateAdapter = true)
data class PaymentAdviceReviewResponseDto(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "id") val id: String? = null,
    @Json(name = "changed") val changed: Boolean = false,
    @Json(name = "error") val error: String? = null,
)
