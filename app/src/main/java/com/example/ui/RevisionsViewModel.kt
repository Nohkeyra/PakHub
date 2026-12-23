package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.InvoiceRevisionDto
import com.example.data.repository.AdminActionResult
import com.example.di.AppContainer
import com.example.domain.model.CachedPdfDocument
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.OrderRecord
import com.example.domain.model.PdfErrorReason
import com.example.domain.model.PdfViewerUiState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RevisionsUiState(
    val isLoading: Boolean = true,
    /** Newest first; null until the server has answered. */
    val revisions: List<InvoiceRevisionDto>? = null,
    val pdf: PdfViewerUiState = PdfViewerUiState.Idle,
)

/** Every version of one invoice that the server has issued under the same number. */
class RevisionsViewModel(
    private val order: OrderRecord,
    private val container: AppContainer,
    private val pdfFolder: File,
) : ViewModel() {

    private val _state = MutableStateFlow(RevisionsUiState())
    val state: StateFlow<RevisionsUiState> = _state.asStateFlow()
    private var shown: InvoiceRevisionDto? = null
    private var pdfJob: Job? = null

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val result = container.authedCaller.call { container.operationsApi.invoiceRevisions(order.id, it) }
            _state.update { it.copy(isLoading = false, revisions = (result as? AdminActionResult.Success)?.value?.revisions) }
        }
    }

    fun open(revision: InvoiceRevisionDto) {
        shown = revision
        val number = order.issuedInvoiceNumber
        showPdf(PdfViewerUiState.Loading(order.id, OfficialPdfType.INVOICE, LANG, number))
        pdfJob?.cancel()
        pdfJob = viewModelScope.launch {
            val result = container.authedCaller.call { container.operationsApi.invoiceRevisionPdf(order.id, revision.id, it) }
            val name = "Invoice_${number.replace(Regex("[^A-Za-z0-9_-]"), "_")}_${revision.id}.pdf"
            val file = (result as? AdminActionResult.Success)?.let { answer ->
                withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = answer.value.bytes()
                        check(bytes.decodeToString(0, minOf(5, bytes.size)) == "%PDF-")
                        File(pdfFolder.apply { mkdirs() }, name).apply { writeBytes(bytes) }
                    }.getOrNull()
                }
            }
            showPdf(
                if (file != null) {
                    PdfViewerUiState.Ready(CachedPdfDocument(order.id, file.absolutePath, name, OfficialPdfType.INVOICE, LANG), number)
                } else {
                    val reason = if (result is AdminActionResult.Success) PdfErrorReason.INVALID_PDF else PdfErrorReason.NETWORK_OR_SERVER
                    PdfViewerUiState.Error(order.id, OfficialPdfType.INVOICE, LANG, number, reason, "")
                },
            )
        }
    }

    fun retryPdf() {
        shown?.let(::open)
    }

    fun closePdf() {
        pdfJob?.cancel()
        showPdf(PdfViewerUiState.Idle)
    }

    private fun showPdf(pdf: PdfViewerUiState) = _state.update { it.copy(pdf = pdf) }

    private companion object {
        /** An archived document exists only in the language it was issued in, so the viewer offers no choice. */
        const val LANG = "bm"
    }
}
