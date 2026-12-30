package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.AdminOrderDataDto
import com.example.data.remote.AdminOrderRequestDto
import com.example.data.remote.ClientBillingDto
import com.example.data.remote.ConsolidatedRequestDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.FailureKind
import com.example.core.time.isoNow
import com.example.data.repository.isPdf
import com.example.di.AppContainer
import com.example.domain.model.CachedPdfDocument
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.OrderRecord
import com.example.domain.model.PdfErrorReason
import com.example.domain.model.PdfViewerUiState
import com.example.feature.billing.PricingInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class PricingUiState(
    val consolidatedClients: Set<String> = emptySet(),
    val isBusy: Boolean = false,
    val error: AdminActionResult.Failure? = null,
    /** Set when the server saved the prices. Blank when no RW number was issued. */
    val savedInvoiceNo: String? = null,
)

/** What saving a price sends to the server, at [now]. */
internal fun billingRequest(order: OrderRecord, input: PricingInput, now: String): AdminOrderRequestDto {
    val quote = input.quote
    return AdminOrderRequestDto(
        action = "update",
        orderId = order.id,
        data = AdminOrderDataDto(
            status = "billed",
            prices = quote.pricesCents.mapValues { it.value / 100.0 },
            deliveryCharge = quote.deliveryCents / 100.0,
            serviceChargeRate = quote.serviceRateHundredths / 100.0,
            serviceChargeAmount = quote.serviceCents / 100.0,
            totalAmount = quote.totalCents / 100.0,
            billingMode = if (input.consolidated) "consolidated" else "individual",
            approvedAt = order.approvedAt.ifBlank { now },
            billedAt = order.billedAtRaw.ifBlank { now },
        ),
        expectedTotalAmount = input.seenTotal,
    )
}

class PricingViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(PricingUiState())
    val state: StateFlow<PricingUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val result = container.authedCaller.call { container.operationsApi.billingSettings(it) }
            if (result is AdminActionResult.Success) {
                _state.update { it.copy(consolidatedClients = result.value.consolidatedClients.toSet()) }
            }
        }
    }

    fun submit(order: OrderRecord, input: PricingInput) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            val request = billingRequest(order, input, isoNow())
            val quote = input.quote
            val mode = request.data?.billingMode.orEmpty()
            // The same prices pressed again after "no answer" carry the same key.
            val action = "bill|${order.id}|$quote|$mode"
            val result = container.idempotencyKeys.run(action) { key ->
                container.authedCaller.call { container.operationsApi.updateOrder(request, it, key) }
            }
            when (result) {
                is AdminActionResult.Success -> {
                    if (input.rememberForClient) {
                        container.authedCaller.call {
                            container.operationsApi.setClientBilling(ClientBillingDto(order.to, mode), it)
                        }
                    }
                    val issued = result.value.invoiceNo?.takeIf { it.startsWith("RW") }.orEmpty()
                    _state.update { it.copy(isBusy = false, savedInvoiceNo = issued) }
                }
                is AdminActionResult.Failure -> _state.update { it.copy(isBusy = false, error = result) }
            }
        }
    }
}

data class ConsolidatedUiState(
    val isBusy: Boolean = false,
    val error: AdminActionResult.Failure? = null,
    val pdf: PdfViewerUiState = PdfViewerUiState.Idle,
    /** The exact request that was previewed; only this one may be issued. */
    val previewed: ConsolidatedRequestDto? = null,
    val issuedNumbers: List<String> = emptyList(),
)

class ConsolidatedViewModel(private val container: AppContainer, private val pdfFolder: File) : ViewModel() {

    private val _state = MutableStateFlow(ConsolidatedUiState())
    val state: StateFlow<ConsolidatedUiState> = _state.asStateFlow()
    private var reservedNumber: String? = null

    fun preview(orderIds: List<String>, address: String, lang: String, includeNotes: Boolean) = launchBusy {
        val number = reservedNumber ?: when (
            val reserved = container.authedCaller.call { container.operationsApi.reserveInvoiceNumber(it) }
        ) {
            is AdminActionResult.Success -> reserved.value.nextInvoiceNo
                ?: return@launchBusy fail(AdminActionResult.Failure("No invoice number", kind = FailureKind.SERVER))
            is AdminActionResult.Failure -> return@launchBusy fail(reserved)
        }
        reservedNumber = number
        val request = ConsolidatedRequestDto(orderIds, number, includeNotes, lang, address.trim())
        when (val result = container.authedCaller.call { container.operationsApi.previewConsolidated(request, it) }) {
            is AdminActionResult.Failure -> fail(result)
            is AdminActionResult.Success -> {
                val file = File(pdfFolder.apply { mkdirs() }, "Preview_$number.pdf")
                val saved = withContext(Dispatchers.IO) {
                    runCatching { result.value.bytes().also(file::writeBytes).isPdf() }.getOrDefault(false)
                }
                _state.update {
                    it.copy(
                        previewed = request.takeIf { saved },
                        pdf = if (saved) {
                            PdfViewerUiState.Ready(
                                CachedPdfDocument(number, file.absolutePath, file.name, OfficialPdfType.INVOICE, lang),
                                title = number,
                            )
                        } else {
                            PdfViewerUiState.Error(
                                number, OfficialPdfType.INVOICE, lang, number, PdfErrorReason.INVALID_PDF, "",
                            )
                        },
                    )
                }
            }
        }
    }

    /** Shows the same preview in the other language; that version is then the one to issue. */
    fun previewIn(lang: String) {
        val shown = _state.value.previewed ?: return
        if (shown.lang != lang) preview(shown.orderIds, shown.billingAddress, lang, shown.includeNotes)
    }

    fun issue() = launchBusy {
        val request = _state.value.previewed ?: return@launchBusy
        val issued = container.idempotencyKeys.run("consolidated|$request") { key ->
            container.authedCaller.call { container.operationsApi.commitConsolidated(request, it, key) }
        }
        // Also after "no answer": this number may be used by now. The server gives it again if it is not.
        reservedNumber = null
        when (val result = issued) {
            is AdminActionResult.Failure -> fail(result)
            is AdminActionResult.Success -> {
                val numbers = result.value.pages.map { it.invoiceNo }.filter { it.isNotBlank() }
                _state.update {
                    it.copy(previewed = null, issuedNumbers = numbers.ifEmpty { listOf(result.value.invoiceNo) })
                }
            }
        }
    }

    /** The selection changed, so the last preview no longer shows what would be issued. */
    fun clearPreview() = _state.update { it.copy(previewed = null, error = null, issuedNumbers = emptyList()) }

    fun closePdf() = _state.update { it.copy(pdf = PdfViewerUiState.Idle) }

    private fun fail(failure: AdminActionResult.Failure) = _state.update { it.copy(error = failure) }

    private fun launchBusy(work: suspend () -> Unit) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            try {
                work()
            } finally {
                _state.update { it.copy(isBusy = false) }
            }
        }
    }
}
