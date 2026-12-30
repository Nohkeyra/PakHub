package com.example.data.repository

import android.content.Context
import android.util.Base64
import com.example.data.remote.AuthTokenProvider
import com.example.data.remote.GenericApiErrorDto
import com.example.data.remote.InvoiceEmailPreviewPayloadDto
import com.example.data.remote.InvoiceEmailPreviewRequestDto
import com.example.data.remote.SendInvoiceRequestDto
import com.example.data.remote.SendInvoiceWhatsappRequestDto
import com.example.data.remote.SupportingFileDto
import com.example.data.remote.UpdateDeliveryStageRequestDto
import com.example.data.remote.UpdateOrderStatusRequestDto
import com.example.data.remote.UpdatePaymentStatusRequestDto
import com.example.data.remote.WawasanApiService
import com.example.domain.billing.InvoiceRecipients
import com.example.domain.billing.PaymentReminder
import com.example.domain.model.CachedPdfDocument
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.PaymentAdviceItem
import com.example.domain.model.PdfErrorReason
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.File

interface AdminActionRepository {
    /** [cancellationCharge] is in ringgit and goes only with `cancelled`. */
    suspend fun updateOrderStatus(orderId: String, newStatus: String, cancellationCharge: Double? = null): AdminActionResult<Unit>
    suspend fun updatePaymentStatus(orderId: String, paid: Boolean): AdminActionResult<String>
    suspend fun updateDeliveryStage(orderId: String, stage: String): AdminActionResult<String>
    suspend fun createInvoiceEmailPreview(
        orderId: String,
        recipients: InvoiceRecipients,
        lang: String,
        submissionMode: String,
        collector: CollectorSubmission = CollectorSubmission(),
    ): AdminActionResult<InvoiceEmailPreviewPayloadDto>

    suspend fun downloadEmailPreviewPdf(
        orderId: String,
        previewId: String,
        displayFileName: String,
        lang: String,
    ): PdfDownloadResult

    suspend fun queueInvoiceEmail(previewId: String): AdminActionResult<String>
    /** Returns the wa.me link that opens WhatsApp with the invoice message typed in. */
    suspend fun sendInvoiceWhatsapp(
        orderId: String,
        recipientPhone: String,
        lang: String,
    ): AdminActionResult<String>

    suspend fun getPaymentAdviceInbox(): AdminActionResult<List<PaymentAdviceItem>>

    suspend fun markPaymentAdviceReviewed(id: String): AdminActionResult<Boolean>

    /** Takes an email off the inbox. Orders it marked paid stay paid. */
    suspend fun deletePaymentAdvice(id: String): AdminActionResult<Unit>
}

/** What the PETRONAS Email Collector needs beyond the invoice: the admin's own confirmation, and papers in their order. */
data class CollectorSubmission(val isConfirmed: Boolean = false, val files: List<SupportingPdf> = emptyList())

class SupportingPdf(val name: String, val bytes: ByteArray)

sealed interface AdminActionResult<out T> {
    data class Success<T>(val value: T) : AdminActionResult<T>

    /**
     * [message] is the server's or the system's own text, for logs and checks only. Screens show
     * [kind] in plain words through `failureText`, never [message].
     */
    data class Failure(
        val message: String,
        val httpCode: Int? = null,
        val kind: FailureKind = FailureKind.forHttp(httpCode),
        /** The server's name for this refusal, such as `CANCEL_TOO_LATE`. */
        val code: String? = null,
    ) : AdminActionResult<Nothing>
}

/**
 * Performs strictly server-authorized mutations via Express Admin SDK routes.
 * Every call fetches a fresh Firebase ID token and sends it in `Authorization: Bearer`.
 * No direct client Firestore writes exist anywhere in this class.
 */
class RemoteAdminActionRepository(
    context: Context,
    private val apiService: WawasanApiService,
    private val tokenProvider: AuthTokenProvider,
    private val moshi: Moshi,
    private val idempotencyKeys: IdempotencyKeys = IdempotencyKeys(),
) : AdminActionRepository {

    private val appContext = context.applicationContext
    private val cacheDir = File(appContext.cacheDir, "pdfs")
    private val errorAdapter by lazy { moshi.adapter(GenericApiErrorDto::class.java) }

    override suspend fun updateOrderStatus(orderId: String, newStatus: String, cancellationCharge: Double?): AdminActionResult<Unit> =
        change("status|$orderId|$newStatus|$cancellationCharge") { bearer, key ->
            val response = apiService.updateOrderStatus(
                orderId = orderId,
                body = UpdateOrderStatusRequestDto(status = newStatus, cancellationCharge = cancellationCharge),
                bearerAuthorization = bearer,
                idempotencyKey = key,
            )
            if (response.isSuccessful && response.body()?.success == true) {
                AdminActionResult.Success(Unit)
            } else {
                AdminActionResult.Failure(
                    message = response.body()?.error ?: extractServerError(response),
                    httpCode = response.code(),
                )
            }
        }

    override suspend fun updatePaymentStatus(orderId: String, paid: Boolean): AdminActionResult<String> =
        change("payment|$orderId|$paid") { bearer, key ->
            val target = if (paid) "paid" else "unpaid"
            val response = apiService.updateOrderPaymentStatus(
                orderId = orderId,
                body = UpdatePaymentStatusRequestDto(paymentStatus = target),
                bearerAuthorization = bearer,
                idempotencyKey = key,
            )
            if (response.isSuccessful && response.body()?.success == true) {
                AdminActionResult.Success(response.body()?.paymentStatus ?: target)
            } else {
                AdminActionResult.Failure(
                    message = response.body()?.error ?: extractServerError(response),
                    httpCode = response.code(),
                )
            }
        }

    override suspend fun updateDeliveryStage(orderId: String, stage: String): AdminActionResult<String> =
        change("stage|$orderId|$stage") { bearer, key ->
            val response = apiService.updateDeliveryStage(
                orderId = orderId,
                body = UpdateDeliveryStageRequestDto(stage = stage),
                bearerAuthorization = bearer,
                idempotencyKey = key,
            )
            if (response.isSuccessful && response.body()?.success == true) {
                AdminActionResult.Success(response.body()?.deliveryStage ?: stage)
            } else {
                AdminActionResult.Failure(
                    message = response.body()?.code ?: extractServerError(response),
                    httpCode = response.code(),
                )
            }
        }

    override suspend fun createInvoiceEmailPreview(
        orderId: String,
        recipients: InvoiceRecipients,
        lang: String,
        submissionMode: String,
        collector: CollectorSubmission,
    ): AdminActionResult<InvoiceEmailPreviewPayloadDto> = withAuth { bearer ->
        val isCollector = submissionMode == "petronas_collector"
        val response = apiService.createInvoiceEmailPreview(
            body = InvoiceEmailPreviewRequestDto(
                orderId = orderId,
                email = recipients.to.trim(),
                cc = recipients.cc.trim().takeIf { it.isNotEmpty() && !isCollector },
                lang = if (lang == "en") "en" else "bm",
                submissionMode = submissionMode.takeIf { isCollector || it == PaymentReminder.MODE } ?: "standard",
                collectorEligible = if (isCollector) collector.isConfirmed else null,
                supportingFiles = collector.files.takeIf { isCollector && it.isNotEmpty() }
                    ?.map { SupportingFileDto(it.name, Base64.encodeToString(it.bytes, Base64.NO_WRAP)) },
            ),
            bearerAuthorization = bearer,
        )
        val preview = response.body()?.preview
        if (response.isSuccessful && response.body()?.success == true && preview != null) {
            AdminActionResult.Success(preview)
        } else {
            AdminActionResult.Failure(
                message = response.body()?.error ?: extractServerError(response),
                httpCode = response.code(),
            )
        }
    }

    override suspend fun downloadEmailPreviewPdf(
        orderId: String,
        previewId: String,
        displayFileName: String,
        lang: String,
    ): PdfDownloadResult = withContext(Dispatchers.IO) {
        val token = fetchBearerToken()
            ?: return@withContext PdfDownloadResult.Failure(PdfErrorReason.UNAUTHORIZED, "Missing ID token")

        val response = try {
            apiService.downloadInvoiceEmailPreviewPdf(previewId, token)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return@withContext PdfDownloadResult.Failure(
                PdfErrorReason.NETWORK_OR_SERVER,
                e.localizedMessage ?: "Network error",
            )
        }

        if (!response.isSuccessful) {
            val reason = when (response.code()) {
                401, 403 -> PdfErrorReason.UNAUTHORIZED
                404, 410 -> PdfErrorReason.NOT_FOUND
                else -> PdfErrorReason.NETWORK_OR_SERVER
            }
            return@withContext PdfDownloadResult.Failure(reason, "HTTP ${response.code()}")
        }

        val bytes = try {
            response.body()?.use { it.bytes() }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return@withContext PdfDownloadResult.Failure(PdfErrorReason.NETWORK_OR_SERVER, "Read error")
        } ?: return@withContext PdfDownloadResult.Failure(PdfErrorReason.INVALID_PDF, "Empty response")

        if (!bytes.isPdf()) {
            return@withContext PdfDownloadResult.Failure(PdfErrorReason.INVALID_PDF, "Invalid PDF signature")
        }

        if (!cacheDir.exists()) cacheDir.mkdirs()
        val safeId = previewId.replace(Regex("[^A-Za-z0-9-]"), "_")
        val targetFile = File(cacheDir, "EmailPreview_$safeId.pdf")
        targetFile.writeBytes(bytes)

        PdfDownloadResult.Success(
            CachedPdfDocument(
                orderId = orderId,
                absolutePath = targetFile.absolutePath,
                displayFileName = displayFileName.ifBlank { "Invoice_Preview.pdf" },
                docType = OfficialPdfType.INVOICE,
                lang = lang,
            ),
        )
    }

    override suspend fun queueInvoiceEmail(previewId: String): AdminActionResult<String> =
        change("email|$previewId") { bearer, key ->
            val response = apiService.queueInvoiceEmail(
                body = SendInvoiceRequestDto(previewId = previewId),
                bearerAuthorization = bearer,
                idempotencyKey = key,
            )
            if (response.isSuccessful && response.body()?.success == true) {
                AdminActionResult.Success(response.body()?.status ?: "queued")
            } else {
                AdminActionResult.Failure(
                    message = response.body()?.error ?: extractServerError(response),
                    httpCode = response.code(),
                )
            }
        }

    /**
     * The server only builds a wa.me link with the invoice message; nothing reaches the client
     * until the admin presses Send in WhatsApp. So a repeat cannot send twice, and no key is needed.
     */
    override suspend fun sendInvoiceWhatsapp(
        orderId: String,
        recipientPhone: String,
        lang: String,
    ): AdminActionResult<String> = withAuth { bearer ->
        val response = apiService.sendInvoiceWhatsapp(
            body = SendInvoiceWhatsappRequestDto(
                orderId = orderId,
                recipientPhone = recipientPhone.trim(),
                lang = if (lang == "en") "en" else "bm",
            ),
            bearerAuthorization = bearer,
        )
        val link = response.body()?.whatsappUrl
        when {
            response.isSuccessful && response.body()?.success == true && link != null && link.startsWith(WHATSAPP_LINK) ->
                AdminActionResult.Success(link)
            response.isSuccessful -> AdminActionResult.Failure("No WhatsApp link", kind = FailureKind.SERVER)
            else -> AdminActionResult.Failure(
                message = response.body()?.error ?: extractServerError(response),
                httpCode = response.code(),
            )
        }
    }

    override suspend fun getPaymentAdviceInbox(): AdminActionResult<List<PaymentAdviceItem>> =
        withAuth { bearer ->
            val response = apiService.getPaymentAdviceInbox(bearer)
            if (response.isSuccessful) {
                val items = response.body()?.messages.orEmpty().map { dto ->
                    PaymentAdviceItem(
                        id = dto.id,
                        subject = dto.subject,
                        from = dto.from,
                        receivedAt = dto.receivedAt,
                        excerpt = dto.excerpt,
                        status = dto.status,
                        reviewReason = dto.reviewReason,
                        invoiceNumbers = dto.invoiceNumbers,
                        matchedInvoices = dto.matchedInvoices,
                        matchedOrderIds = dto.matchedOrderIds,
                    )
                }
                AdminActionResult.Success(items)
            } else {
                AdminActionResult.Failure(
                    message = response.body()?.error ?: extractServerError(response),
                    httpCode = response.code(),
                )
            }
        }

    override suspend fun markPaymentAdviceReviewed(id: String): AdminActionResult<Boolean> =
        withAuth { bearer ->
            val response = apiService.markPaymentAdviceReviewed(id, bearer)
            if (response.isSuccessful && response.body()?.success == true) {
                AdminActionResult.Success(response.body()?.changed == true)
            } else {
                AdminActionResult.Failure(
                    message = response.body()?.error ?: extractServerError(response),
                    httpCode = response.code(),
                )
            }
        }

    override suspend fun deletePaymentAdvice(id: String): AdminActionResult<Unit> =
        withAuth { bearer ->
            val response = apiService.deletePaymentAdvice(id, bearer)
            if (response.isSuccessful && response.body()?.success == true) {
                AdminActionResult.Success(Unit)
            } else {
                AdminActionResult.Failure(
                    message = response.body()?.error ?: extractServerError(response),
                    httpCode = response.code(),
                )
            }
        }

    /** A change: sent with its idempotency key, and "no answer" reported as "may already be done". */
    private suspend fun <T> change(
        action: String,
        block: suspend (bearer: String, key: String) -> AdminActionResult<T>,
    ): AdminActionResult<T> = idempotencyKeys.run(action) { key -> withAuth { bearer -> block(bearer, key) } }

    private suspend fun <T> withAuth(block: suspend (String) -> AdminActionResult<T>): AdminActionResult<T> =
        withContext(Dispatchers.IO) {
            val bearer = fetchBearerToken()
                ?: return@withContext AdminActionResult.Failure("Authentication required.", 401)
            try {
                block(bearer)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                failureOf(e)
            }
        }

    private suspend fun fetchBearerToken(): String? {
        val token = try {
            Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                ?: tokenProvider.currentIdTokenOrNull()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            tokenProvider.currentIdTokenOrNull()
        }
        if (token.isNullOrBlank()) return null
        tokenProvider.updateToken(token)
        return "Bearer $token"
    }

    private fun extractServerError(response: Response<*>): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        val parsed = if (raw.isNotBlank()) {
            runCatching { errorAdapter.fromJson(raw) }.getOrNull()
        } else {
            null
        }
        return parsed?.error?.takeIf { it.isNotBlank() }
            ?: parsed?.code?.takeIf { it.isNotBlank() }
            ?: "HTTP ${response.code()}"
    }

    private companion object {
        /** Only a WhatsApp link from the server is opened, never another address. */
        const val WHATSAPP_LINK = "https://wa.me/"
    }
}
