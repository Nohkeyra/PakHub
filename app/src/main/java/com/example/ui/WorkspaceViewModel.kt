package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.InvoiceEmailPreviewPayloadDto
import com.example.data.repository.AdminActionRepository
import com.example.data.repository.AdminActionResult
import com.example.data.repository.BookingRepository
import com.example.data.repository.ClientDirectoryRepository
import com.example.data.repository.CollectorSubmission
import com.example.data.repository.OrderRepository
import com.example.data.repository.OrderStreamResult
import com.example.data.repository.PdfDocumentRepository
import com.example.data.repository.PdfDownloadResult
import com.example.data.repository.PresetStreamResult
import com.example.data.repository.asChange
import com.example.data.repository.ProfileStreamResult
import com.example.domain.billing.FinanceEmail
import com.example.domain.billing.InvoiceRecipients
import com.example.domain.billing.PaymentReminder
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.CompanyPresetRecord
import com.example.domain.model.LiveDataState
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentAdviceItem
import com.example.domain.model.PdfViewerUiState
import com.example.domain.model.UserProfileRecord
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A snackbar line: [text] on success, or [failure] in plain words on error. */
data class AdminFeedbackMessage(
    val text: String,
    val isError: Boolean,
    val id: Long = System.nanoTime(),
    val failure: AdminActionResult.Failure? = null,
) {
    companion object {
        fun failed(failure: AdminActionResult.Failure) = AdminFeedbackMessage("", isError = true, failure = failure)
    }
}

sealed interface InvoiceEmailPreviewUiState {
    /** A payment reminder instead of the invoice itself. */
    val isReminder: Boolean get() = false

    data object Idle : InvoiceEmailPreviewUiState
    data class Form(val order: OrderRecord, override val isReminder: Boolean = false) : InvoiceEmailPreviewUiState
    data class LoadingPreview(val order: OrderRecord, override val isReminder: Boolean = false) : InvoiceEmailPreviewUiState
    data class ReadyToSend(
        val order: OrderRecord,
        val preview: InvoiceEmailPreviewPayloadDto,
        override val isReminder: Boolean = false,
    ) : InvoiceEmailPreviewUiState
    data class Sending(
        val order: OrderRecord,
        val preview: InvoiceEmailPreviewPayloadDto,
        override val isReminder: Boolean = false,
    ) : InvoiceEmailPreviewUiState
    data class Error(
        val order: OrderRecord,
        val failure: AdminActionResult.Failure,
        override val isReminder: Boolean = false,
    ) : InvoiceEmailPreviewUiState
}

/**
 * Session-scoped ViewModel driving live Firestore `(default)` reads, native PDF rendering,
 * and server-authorized Phase 3 admin operations (status, payment, delivery stage,
 * 2-step invoice email preview/send, and official WhatsApp sharing).
 */
class WorkspaceViewModel(
    private val orderRepository: OrderRepository,
    private val clientDirectoryRepository: ClientDirectoryRepository,
    private val pdfDocumentRepository: PdfDocumentRepository,
    private val adminActionRepository: AdminActionRepository,
    private val bookingRepository: BookingRepository,
) : ViewModel() {

    private var activeScopeKey: String? = null
    private var ordersJob: Job? = null
    private var presetsJob: Job? = null
    private var profileJob: Job? = null
    private var paymentAdviceJob: Job? = null
    private var paymentAdviceReviewJob: Job? = null
    private var pdfJob: Job? = null

    private var lastPdfRequest: PdfRequest? = null

    private data class PdfRequest(
        val orderId: String,
        val docType: OfficialPdfType,
        val lang: String,
        val suggestedNumber: String,
        val title: String,
    )

    private val _ordersState = MutableStateFlow<LiveDataState<List<OrderRecord>>>(LiveDataState.Loading)
    val ordersState: StateFlow<LiveDataState<List<OrderRecord>>> = _ordersState.asStateFlow()

    private val _deletedOrders = MutableStateFlow<List<OrderRecord>>(emptyList())
    val deletedOrders: StateFlow<List<OrderRecord>> = _deletedOrders.asStateFlow()

    private val _presetsState = MutableStateFlow<LiveDataState<List<CompanyPresetRecord>>>(LiveDataState.Loading)
    val presetsState: StateFlow<LiveDataState<List<CompanyPresetRecord>>> = _presetsState.asStateFlow()

    private val _profileState = MutableStateFlow<LiveDataState<UserProfileRecord?>>(LiveDataState.Loading)
    val profileState: StateFlow<LiveDataState<UserProfileRecord?>> = _profileState.asStateFlow()

    private val _pdfViewerState = MutableStateFlow<PdfViewerUiState>(PdfViewerUiState.Idle)
    val pdfViewerState: StateFlow<PdfViewerUiState> = _pdfViewerState.asStateFlow()

    private val _isActionRunning = MutableStateFlow(false)
    val isActionRunning: StateFlow<Boolean> = _isActionRunning.asStateFlow()

    private val _actionFeedback = MutableStateFlow<AdminFeedbackMessage?>(null)
    val actionFeedback: StateFlow<AdminFeedbackMessage?> = _actionFeedback.asStateFlow()

    /** A wa.me link for the screen to open; the admin then presses Send in WhatsApp. */
    private val _whatsappLink = MutableStateFlow<String?>(null)
    val whatsappLink: StateFlow<String?> = _whatsappLink.asStateFlow()

    private val _emailPreviewState = MutableStateFlow<InvoiceEmailPreviewUiState>(InvoiceEmailPreviewUiState.Idle)
    val emailPreviewState: StateFlow<InvoiceEmailPreviewUiState> = _emailPreviewState.asStateFlow()

    private val _paymentAdviceState = MutableStateFlow<LiveDataState<List<PaymentAdviceItem>>>(LiveDataState.Loading)
    val paymentAdviceState: StateFlow<LiveDataState<List<PaymentAdviceItem>>> = _paymentAdviceState.asStateFlow()

    private val _reviewingAdviceId = MutableStateFlow<String?>(null)
    val reviewingAdviceId: StateFlow<String?> = _reviewingAdviceId.asStateFlow()

    val unreviewedAdviceCount: StateFlow<Int> = _paymentAdviceState
        .map { state ->
            when (state) {
                is LiveDataState.Ready -> state.data.count { it.isUnreviewed }
                else -> 0
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    fun bindSession(uid: String, adminState: AdminVerificationState) {
        // Only an explicit backend classification may activate role-scoped listeners.
        val isAdmin = when (adminState) {
            is AdminVerificationState.AdminVerified -> true
            is AdminVerificationState.NotAdmin -> false
            else -> {
                stopListenersAndClear()
                return
            }
        }
        val newKey = "$uid|$isAdmin"
        if (activeScopeKey == newKey) return
        activeScopeKey = newKey
        startListeners(uid = uid, isAdmin = isAdmin)
    }

    fun restartListeners(uid: String, adminState: AdminVerificationState) {
        activeScopeKey = null
        bindSession(uid, adminState)
    }

    private fun stopListenersAndClear() {
        activeScopeKey = null
        ordersJob?.cancel()
        presetsJob?.cancel()
        profileJob?.cancel()
        paymentAdviceJob?.cancel()
        paymentAdviceReviewJob?.cancel()
        pdfJob?.cancel()
        ordersJob = null
        presetsJob = null
        profileJob = null
        paymentAdviceJob = null
        paymentAdviceReviewJob = null
        pdfJob = null
        lastPdfRequest = null
        _reviewingAdviceId.value = null
        _ordersState.value = LiveDataState.Loading
        _deletedOrders.value = emptyList()
        _presetsState.value = LiveDataState.Loading
        _profileState.value = LiveDataState.Ready(null)
        _paymentAdviceState.value = LiveDataState.Ready(emptyList())
        _pdfViewerState.value = PdfViewerUiState.Idle
        _emailPreviewState.value = InvoiceEmailPreviewUiState.Idle
        _whatsappLink.value = null
        _actionFeedback.value = null
    }

    private fun startListeners(uid: String, isAdmin: Boolean) {
        ordersJob?.cancel()
        presetsJob?.cancel()
        profileJob?.cancel()
        paymentAdviceJob?.cancel()
        paymentAdviceReviewJob?.cancel()
        pdfJob?.cancel()
        paymentAdviceJob = null
        paymentAdviceReviewJob = null
        pdfJob = null
        lastPdfRequest = null
        _reviewingAdviceId.value = null
        _paymentAdviceState.value = LiveDataState.Ready(emptyList())
        _pdfViewerState.value = PdfViewerUiState.Idle
        _emailPreviewState.value = InvoiceEmailPreviewUiState.Idle
        _whatsappLink.value = null
        _actionFeedback.value = null

        _ordersState.value = LiveDataState.Loading
        _deletedOrders.value = emptyList()
        _presetsState.value = LiveDataState.Loading
        _profileState.value = LiveDataState.Loading

        ordersJob = viewModelScope.launch {
            orderRepository.observeOrders(uid = uid, isAdmin = isAdmin).collect { result ->
                if (result is OrderStreamResult.Success) _deletedOrders.value = result.deleted
                _ordersState.value = when (result) {
                    is OrderStreamResult.Success -> LiveDataState.Ready(result.orders)
                    is OrderStreamResult.Failure -> LiveDataState.Error(
                        permissionDenied = result.permissionDenied,
                        detail = result.detail,
                    )
                }
            }
        }

        presetsJob = viewModelScope.launch {
            clientDirectoryRepository.observeCompanyPresets(uid = uid, isAdmin = isAdmin).collect { result ->
                _presetsState.value = when (result) {
                    is PresetStreamResult.Success -> LiveDataState.Ready(result.presets)
                    is PresetStreamResult.Failure -> LiveDataState.Error(
                        permissionDenied = result.permissionDenied,
                        detail = result.detail,
                    )
                }
            }
        }

        if (isAdmin) {
            // Admin identities do not subscribe to customer profile documents.
            _profileState.value = LiveDataState.Ready(null)
        } else {
            profileJob = viewModelScope.launch {
                clientDirectoryRepository.observeUserProfile(uid = uid).collect { result ->
                    _profileState.value = when (result) {
                        is ProfileStreamResult.Success -> LiveDataState.Ready(result.profile)
                        is ProfileStreamResult.Failure -> LiveDataState.Error(
                            permissionDenied = result.permissionDenied,
                            detail = result.detail,
                        )
                    }
                }
            }
        }

        if (isAdmin) {
            loadPaymentAdvice()
        } else {
            _paymentAdviceState.value = LiveDataState.Ready(emptyList())
        }
    }

    fun loadPaymentAdvice() {
        // Never publish an admin response after this ViewModel is rebound to a customer.
        val requestScope = activeScopeKey?.takeIf { it.endsWith("|true") } ?: return
        paymentAdviceJob?.cancel()
        paymentAdviceJob = viewModelScope.launch {
            _paymentAdviceState.value = LiveDataState.Loading
            when (val result = adminActionRepository.getPaymentAdviceInbox()) {
                is AdminActionResult.Success -> {
                    if (activeScopeKey != requestScope) return@launch
                    _paymentAdviceState.value = LiveDataState.Ready(result.value)
                }
                is AdminActionResult.Failure -> {
                    if (activeScopeKey != requestScope) return@launch
                    _paymentAdviceState.value = LiveDataState.Error(
                        permissionDenied = result.httpCode == 401 || result.httpCode == 403,
                        detail = result.message,
                    )
                }
            }
        }
    }

    fun markPaymentAdviceReviewed(id: String, successLabel: String) {
        val requestScope = activeScopeKey?.takeIf { it.endsWith("|true") } ?: return
        if (_reviewingAdviceId.value != null) return
        paymentAdviceReviewJob?.cancel()
        paymentAdviceReviewJob = viewModelScope.launch {
            _reviewingAdviceId.value = id
            try {
                when (val result = adminActionRepository.markPaymentAdviceReviewed(id)) {
                    is AdminActionResult.Success -> {
                        if (activeScopeKey != requestScope) return@launch
                        val current = (_paymentAdviceState.value as? LiveDataState.Ready)?.data
                        if (current != null) {
                            val updated = current.map { item ->
                                if (item.id == id) item.copy(status = "reviewed") else item
                            }
                            _paymentAdviceState.value = LiveDataState.Ready(updated)
                        }
                        _actionFeedback.value = AdminFeedbackMessage(successLabel, isError = false)
                    }
                    is AdminActionResult.Failure -> {
                        if (activeScopeKey != requestScope) return@launch
                        _actionFeedback.value = AdminFeedbackMessage.failed(result)
                    }
                }
            } finally {
                if (activeScopeKey == requestScope) _reviewingAdviceId.value = null
            }
        }
    }

    fun deletePaymentAdvice(id: String, successLabel: String) {
        val requestScope = activeScopeKey?.takeIf { it.endsWith("|true") } ?: return
        viewModelScope.launch {
            when (val result = adminActionRepository.deletePaymentAdvice(id)) {
                is AdminActionResult.Success -> {
                    if (activeScopeKey != requestScope) return@launch
                    val current = (_paymentAdviceState.value as? LiveDataState.Ready)?.data
                    if (current != null) _paymentAdviceState.value = LiveDataState.Ready(current.filterNot { it.id == id })
                    _actionFeedback.value = AdminFeedbackMessage(successLabel, isError = false)
                }
                is AdminActionResult.Failure -> {
                    if (activeScopeKey != requestScope) return@launch
                    _actionFeedback.value = AdminFeedbackMessage.failed(result)
                }
            }
        }
    }

    fun openOfficialPdf(
        order: OrderRecord,
        docType: OfficialPdfType,
        lang: String,
    ) {
        val number = if (docType == OfficialPdfType.INVOICE) {
            order.issuedInvoiceNumber.ifBlank { order.storedInvoiceNumber }
        } else {
            order.quoteNo.trim()
        }
        val title = if (number.isNotBlank()) {
            "$number · ${order.displayClientTitle}"
        } else {
            order.displayClientTitle
        }
        val request = PdfRequest(
            orderId = order.id,
            docType = docType,
            lang = if (lang == "en") "en" else "bm",
            suggestedNumber = number,
            title = title,
        )
        fetchPdf(request)
    }

    fun switchPdfLanguage(newLang: String) {
        val current = lastPdfRequest ?: return
        val normalized = if (newLang == "en") "en" else "bm"
        if (current.lang == normalized && _pdfViewerState.value is PdfViewerUiState.Ready) return
        fetchPdf(current.copy(lang = normalized))
    }

    fun retryPdfDownload() {
        val current = lastPdfRequest ?: return
        fetchPdf(current)
    }

    fun closePdfViewer() {
        pdfJob?.cancel()
        _pdfViewerState.value = PdfViewerUiState.Idle
    }

    // --- Phase 3: Server-Authorized Admin Actions ---

    fun updateOrderStatus(order: OrderRecord, newStatus: OrderStatus, successLabel: String) {
        if (_isActionRunning.value) return
        viewModelScope.launch {
            _isActionRunning.value = true
            try {
                when (val result = adminActionRepository.updateOrderStatus(order.id, newStatus.raw)) {
                    is AdminActionResult.Success -> {
                        _actionFeedback.value = AdminFeedbackMessage(successLabel, isError = false)
                    }
                    is AdminActionResult.Failure -> {
                        _actionFeedback.value = AdminFeedbackMessage.failed(result)
                    }
                }
            } finally {
                _isActionRunning.value = false
            }
        }
    }

    fun updatePaymentStatus(order: OrderRecord, markPaid: Boolean, successLabel: String) {
        if (_isActionRunning.value) return
        viewModelScope.launch {
            _isActionRunning.value = true
            try {
                when (val result = adminActionRepository.updatePaymentStatus(order.id, markPaid)) {
                    is AdminActionResult.Success -> {
                        _actionFeedback.value = AdminFeedbackMessage(successLabel, isError = false)
                    }
                    is AdminActionResult.Failure -> {
                        _actionFeedback.value = AdminFeedbackMessage.failed(result)
                    }
                }
            } finally {
                _isActionRunning.value = false
            }
        }
    }

    fun updateDeliveryStage(order: OrderRecord, stage: String, successLabel: String) {
        if (_isActionRunning.value) return
        viewModelScope.launch {
            _isActionRunning.value = true
            try {
                when (val result = adminActionRepository.updateDeliveryStage(order.id, stage)) {
                    is AdminActionResult.Success -> {
                        _actionFeedback.value = AdminFeedbackMessage(successLabel, isError = false)
                    }
                    is AdminActionResult.Failure -> {
                        _actionFeedback.value = AdminFeedbackMessage.failed(result)
                    }
                }
            } finally {
                _isActionRunning.value = false
            }
        }
    }

    fun openInvoiceEmailComposer(order: OrderRecord) {
        val orders = (_ordersState.value as? LiveDataState.Ready)?.data.orEmpty()
        _emailPreviewState.value = InvoiceEmailPreviewUiState.Form(FinanceEmail.withBatch(order, orders))
    }

    /** Opens with the e-mail already prepared: the admin reads it and sends it. */
    fun openPaymentReminder(order: OrderRecord, lang: String) {
        val orders = (_ordersState.value as? LiveDataState.Ready)?.data.orEmpty()
        val named = FinanceEmail.withBatch(order, orders)
        createInvoiceEmailPreview(named, FinanceEmail.recipientsOf(named), lang, PaymentReminder.MODE)
    }

    fun createInvoiceEmailPreview(
        order: OrderRecord,
        recipients: InvoiceRecipients,
        lang: String,
        submissionMode: String,
        collector: CollectorSubmission = CollectorSubmission(),
    ) {
        val isReminder = submissionMode == PaymentReminder.MODE
        val waiting = InvoiceEmailPreviewUiState.LoadingPreview(order, isReminder)
        _emailPreviewState.value = waiting
        viewModelScope.launch {
            val result = adminActionRepository.createInvoiceEmailPreview(
                orderId = order.id,
                recipients = recipients,
                lang = lang,
                submissionMode = submissionMode,
                collector = collector,
            )
            // Closed while the preview was made: it must not open again by itself.
            if (_emailPreviewState.value !== waiting) return@launch
            when (result) {
                is AdminActionResult.Success -> {
                    _emailPreviewState.value = InvoiceEmailPreviewUiState.ReadyToSend(
                        order = order,
                        preview = result.value,
                        isReminder = isReminder,
                    )
                }
                is AdminActionResult.Failure -> {
                    _emailPreviewState.value = InvoiceEmailPreviewUiState.Error(
                        order = order,
                        failure = result,
                        isReminder = isReminder,
                    )
                }
            }
        }
    }

    fun inspectEmailPreviewPdf(order: OrderRecord, preview: InvoiceEmailPreviewPayloadDto, lang: String) {
        pdfJob?.cancel()
        val title = "${preview.invoiceNumbers.firstOrNull() ?: preview.filename} · ${order.displayClientTitle}"
        _pdfViewerState.value = PdfViewerUiState.Loading(
            orderId = order.id,
            docType = OfficialPdfType.INVOICE,
            lang = lang,
            title = title,
        )
        pdfJob = viewModelScope.launch {
            when (
                val result = adminActionRepository.downloadEmailPreviewPdf(
                    orderId = order.id,
                    previewId = preview.id,
                    displayFileName = preview.filename,
                    lang = lang,
                )
            ) {
                is PdfDownloadResult.Success -> {
                    _pdfViewerState.value = PdfViewerUiState.Ready(
                        document = result.document,
                        title = title,
                    )
                }
                is PdfDownloadResult.Failure -> {
                    _pdfViewerState.value = PdfViewerUiState.Error(
                        orderId = order.id,
                        docType = OfficialPdfType.INVOICE,
                        lang = lang,
                        title = title,
                        reason = result.reason,
                        detail = result.detail,
                    )
                }
            }
        }
    }

    fun confirmSendInvoiceEmail(
        order: OrderRecord,
        preview: InvoiceEmailPreviewPayloadDto,
        queuedLabel: String,
    ) {
        val isReminder = _emailPreviewState.value.isReminder
        _emailPreviewState.value = InvoiceEmailPreviewUiState.Sending(order, preview, isReminder)
        viewModelScope.launch {
            when (val result = adminActionRepository.queueInvoiceEmail(preview.id)) {
                is AdminActionResult.Success -> {
                    _emailPreviewState.value = InvoiceEmailPreviewUiState.Idle
                    _actionFeedback.value = AdminFeedbackMessage(queuedLabel, isError = false)
                }
                is AdminActionResult.Failure -> {
                    _emailPreviewState.value = InvoiceEmailPreviewUiState.Error(order, result, isReminder)
                }
            }
        }
    }

    fun dismissEmailPreview() {
        _emailPreviewState.value = InvoiceEmailPreviewUiState.Idle
    }

    fun sendInvoiceWhatsapp(order: OrderRecord, phone: String, lang: String, successLabel: String) {
        if (_isActionRunning.value) return
        viewModelScope.launch {
            _isActionRunning.value = true
            try {
                when (val result = adminActionRepository.sendInvoiceWhatsapp(order.id, phone, lang)) {
                    is AdminActionResult.Success -> {
                        _whatsappLink.value = result.value
                        _actionFeedback.value = AdminFeedbackMessage(successLabel, isError = false)
                    }
                    is AdminActionResult.Failure -> {
                        _actionFeedback.value = AdminFeedbackMessage.failed(result)
                    }
                }
            } finally {
                _isActionRunning.value = false
            }
        }
    }

    fun requestCancellation(order: OrderRecord, successLabel: String) =
        runCustomerAction(successLabel) { bookingRepository.requestCancellation(order.id) }

    fun remindRestaurant(order: OrderRecord, successLabel: String) =
        runCustomerAction(successLabel) { bookingRepository.remindRestaurant(order.id) }

    private fun runCustomerAction(successLabel: String, action: suspend () -> AdminActionResult<Unit>) {
        if (_isActionRunning.value) return
        viewModelScope.launch {
            _isActionRunning.value = true
            try {
                _actionFeedback.value = when (val result = action().asChange()) {
                    is AdminActionResult.Success -> AdminFeedbackMessage(successLabel, isError = false)
                    is AdminActionResult.Failure -> AdminFeedbackMessage.failed(result)
                }
            } finally {
                _isActionRunning.value = false
            }
        }
    }

    fun whatsappLinkHandled(opened: Boolean, notOpenedLabel: String) {
        _whatsappLink.value = null
        if (!opened) _actionFeedback.value = AdminFeedbackMessage(notOpenedLabel, isError = true)
    }

    fun dismissFeedback() {
        _actionFeedback.value = null
    }

    private fun fetchPdf(request: PdfRequest) {
        lastPdfRequest = request
        pdfJob?.cancel()
        _pdfViewerState.value = PdfViewerUiState.Loading(
            orderId = request.orderId,
            docType = request.docType,
            lang = request.lang,
            title = request.title,
        )
        pdfJob = viewModelScope.launch {
            when (
                val result = pdfDocumentRepository.downloadOfficialPdf(
                    orderId = request.orderId,
                    docType = request.docType,
                    lang = request.lang,
                    suggestedNumber = request.suggestedNumber,
                )
            ) {
                is PdfDownloadResult.Success -> {
                    _pdfViewerState.value = PdfViewerUiState.Ready(
                        document = result.document,
                        title = request.title,
                    )
                }
                is PdfDownloadResult.Failure -> {
                    _pdfViewerState.value = PdfViewerUiState.Error(
                        orderId = request.orderId,
                        docType = request.docType,
                        lang = request.lang,
                        title = request.title,
                        reason = result.reason,
                        detail = result.detail,
                    )
                }
            }
        }
    }

    override fun onCleared() {
        ordersJob?.cancel()
        presetsJob?.cancel()
        profileJob?.cancel()
        paymentAdviceJob?.cancel()
        paymentAdviceReviewJob?.cancel()
        pdfJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val orderRepository: OrderRepository,
        private val clientDirectoryRepository: ClientDirectoryRepository,
        private val pdfDocumentRepository: PdfDocumentRepository,
        private val adminActionRepository: AdminActionRepository,
        private val bookingRepository: BookingRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorkspaceViewModel(
                orderRepository = orderRepository,
                clientDirectoryRepository = clientDirectoryRepository,
                pdfDocumentRepository = pdfDocumentRepository,
                adminActionRepository = adminActionRepository,
                bookingRepository = bookingRepository,
            ) as T
        }
    }
}
