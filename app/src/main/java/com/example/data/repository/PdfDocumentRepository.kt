package com.example.data.repository

import android.content.Context
import com.example.data.remote.AuthTokenProvider
import com.example.data.remote.WawasanApiService
import com.example.domain.model.CachedPdfDocument
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.PdfErrorReason
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

interface PdfDocumentRepository {
    suspend fun downloadOfficialPdf(
        orderId: String,
        docType: OfficialPdfType,
        lang: String,
        suggestedNumber: String,
    ): PdfDownloadResult
}

sealed interface PdfDownloadResult {
    data class Success(val document: CachedPdfDocument) : PdfDownloadResult
    data class Failure(val reason: PdfErrorReason, val detail: String) : PdfDownloadResult
}

/**
 * Downloads authoritative server-rendered PDFs via `GET /api/invoice/:orderId/pdf`
 * into `cacheDir/pdfs/` with Bearer header authentication (never query-string tokens)
 * and zero broad storage permissions.
 */
class RemotePdfDocumentRepository(
    context: Context,
    private val apiService: WawasanApiService,
    private val tokenProvider: AuthTokenProvider,
) : PdfDocumentRepository {

    private val cacheDir = File(context.applicationContext.cacheDir, "pdfs")

    override suspend fun downloadOfficialPdf(
        orderId: String,
        docType: OfficialPdfType,
        lang: String,
        suggestedNumber: String,
    ): PdfDownloadResult = withContext(Dispatchers.IO) {
        val safeOrderId = orderId.trim()
        if (!SAFE_ORDER_ID_REGEX.matches(safeOrderId)) {
            return@withContext PdfDownloadResult.Failure(PdfErrorReason.NOT_FOUND, "Invalid order ID")
        }

        val normalizedLang = if (lang == "en") "en" else "bm"
        val token = try {
            Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                ?: tokenProvider.currentIdTokenOrNull()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            tokenProvider.currentIdTokenOrNull()
        }

        if (token.isNullOrBlank()) {
            return@withContext PdfDownloadResult.Failure(PdfErrorReason.UNAUTHORIZED, "Missing ID token")
        }
        tokenProvider.updateToken(token)

        val response = try {
            apiService.downloadOrderPdf(
                orderId = safeOrderId,
                docType = docType.apiValue,
                lang = normalizedLang,
                bearerAuthorization = "Bearer $token",
            )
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
                404 -> PdfErrorReason.NOT_FOUND
                409 -> PdfErrorReason.NOT_ISSUED_YET
                else -> PdfErrorReason.NETWORK_OR_SERVER
            }
            return@withContext PdfDownloadResult.Failure(reason, "HTTP ${response.code()}")
        }

        val body = response.body()
            ?: return@withContext PdfDownloadResult.Failure(PdfErrorReason.INVALID_PDF, "Empty response")

        val bytes = try {
            body.use { it.bytes() }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return@withContext PdfDownloadResult.Failure(
                PdfErrorReason.NETWORK_OR_SERVER,
                e.localizedMessage ?: "Read error",
            )
        }

        // Verify authentic PDF magic bytes ("%PDF-") so HTML/JSON error pages are never fed to PdfRenderer.
        if (bytes.size < 5 ||
            bytes[0] != 0x25.toByte() || // %
            bytes[1] != 0x50.toByte() || // P
            bytes[2] != 0x44.toByte() || // D
            bytes[3] != 0x46.toByte() || // F
            bytes[4] != 0x2D.toByte()    // -
        ) {
            return@withContext PdfDownloadResult.Failure(PdfErrorReason.INVALID_PDF, "Response is not a PDF")
        }

        if (!cacheDir.exists()) cacheDir.mkdirs()
        trimOldCachedFiles()

        val prefix = if (docType == OfficialPdfType.INVOICE) "Invoice" else "Quotation"
        val cleanNo = suggestedNumber.trim()
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(40)
        val displayFileName = if (cleanNo.isNotBlank()) {
            "${prefix}_${cleanNo}_${normalizedLang.uppercase()}.pdf"
        } else {
            "${prefix}_${safeOrderId.take(12)}_${normalizedLang.uppercase()}.pdf"
        }

        val diskName = "${prefix}_${safeOrderId}_${normalizedLang}.pdf"
        val targetFile = File(cacheDir, diskName)
        targetFile.writeBytes(bytes)

        PdfDownloadResult.Success(
            CachedPdfDocument(
                orderId = safeOrderId,
                absolutePath = targetFile.absolutePath,
                displayFileName = displayFileName,
                docType = docType,
                lang = normalizedLang,
            ),
        )
    }

    private fun trimOldCachedFiles() {
        val files = cacheDir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
        if (files.size > MAX_CACHED_FILES) {
            files.drop(MAX_CACHED_FILES).forEach { runCatching { it.delete() } }
        }
    }

    companion object {
        private val SAFE_ORDER_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,100}$")
        private const val MAX_CACHED_FILES = 12
    }
}
