package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.MessageRecipientDto
import com.example.data.remote.NewOrderMessageDto
import com.example.data.remote.OrderMessageDto
import com.example.data.remote.OrderMessagesDto
import com.example.data.remote.SentOrderMessageDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.FailureKind
import com.example.data.repository.OrderMessageDrafts
import com.example.data.repository.asChange
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OrderMessageUiState(
    val text: String = "",
    /** Null until the server has answered. */
    val recipient: MessageRecipientDto? = null,
    /** Newest first. */
    val messages: List<OrderMessageDto> = emptyList(),
    val loadFailure: AdminActionResult.Failure? = null,
    /** The admin reads the words once more, as the customer will. */
    val isChecking: Boolean = false,
    val isSending: Boolean = false,
    val sendFailure: AdminActionResult.Failure? = null,
    /** The message that just went out. */
    val sent: OrderMessageDto? = null,
) {
    val canCheck get() = text.isNotBlank()

    /** The message may be there already, and sending it once more is safe. */
    val isUncertain get() = sendFailure?.let {
        it.kind == FailureKind.UNCERTAIN || (it.kind == FailureKind.SERVER && it.httpCode != TOO_MANY)
    } == true

    private companion object {
        /** The one answer of the kind [FailureKind.SERVER] that is a clear refusal. */
        const val TOO_MANY = 429
    }
}

/** The restaurant's own words to the customer of one order: write, read once more, send. Not a chat. */
class OrderMessageViewModel(
    private val orderId: String,
    private val drafts: OrderMessageDrafts,
    private val fetch: suspend () -> AdminActionResult<OrderMessagesDto>,
    private val post: suspend (NewOrderMessageDto) -> AdminActionResult<SentOrderMessageDto>,
) : ViewModel() {

    private val _state = MutableStateFlow(OrderMessageUiState(text = drafts.of(orderId).text))
    val state: StateFlow<OrderMessageUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loadFailure = null) }
        viewModelScope.launch {
            when (val result = fetch()) {
                is AdminActionResult.Success -> _state.update {
                    it.copy(recipient = result.value.recipient, messages = result.value.messages)
                }
                is AdminActionResult.Failure -> _state.update { it.copy(loadFailure = result) }
            }
        }
    }

    fun write(text: String) {
        // A picture character is two halves; the limit must not leave one of them.
        val kept = text.take(MAX_LENGTH).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }
        drafts.write(orderId, kept)
        _state.update { it.copy(text = kept) }
    }

    fun check() = _state.update { it.copy(isChecking = it.canCheck) }

    /** Back to an empty page, after one message went out. */
    fun another() = _state.update { it.copy(sent = null) }

    fun edit() = _state.update { it.copy(isChecking = false, sendFailure = null) }

    fun send() {
        if (_state.value.isSending) return
        _state.update { it.copy(isSending = true, sendFailure = null) }
        viewModelScope.launch {
            val draft = drafts.of(orderId)
            when (val result = post(NewOrderMessageDto(draft.text, draft.key)).asChange()) {
                is AdminActionResult.Success -> {
                    val message = result.value.message
                    drafts.clear(orderId)
                    _state.update { known ->
                        known.copy(
                            text = "", isChecking = false, isSending = false, sent = message,
                            messages = listOf(message) + known.messages.filter { it.id != message.id },
                        )
                    }
                }
                is AdminActionResult.Failure -> _state.update {
                    if (result.code == NO_ACCOUNT) {
                        it.copy(isChecking = false, isSending = false, recipient = it.recipient?.copy(hasAppAccount = false))
                    } else {
                        it.copy(isSending = false, sendFailure = result)
                    }
                }
            }
        }
    }

    companion object {
        /** `ORDER_MESSAGE_MAX_LENGTH` in `src/lib/orderMessages.ts` of Pu. */
        const val MAX_LENGTH = 500
        private const val NO_ACCOUNT = "NO_APP_ACCOUNT"
    }
}
