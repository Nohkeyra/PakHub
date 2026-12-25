package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.InboxDto
import com.example.data.remote.InboxMessageDto
import com.example.data.repository.AdminActionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InboxUiState(
    /** Null until the server has answered once. */
    val messages: List<InboxMessageDto>? = null,
    val unread: Int = 0,
    val failure: AdminActionResult.Failure? = null,
)

/** The news about the customer's orders that the server keeps; Pu shows the same list. */
class InboxViewModel(
    private val fetch: suspend (lang: String) -> AdminActionResult<InboxDto>,
    private val sendRead: suspend () -> AdminActionResult<*>,
) : ViewModel() {

    private val _state = MutableStateFlow(InboxUiState())
    val state: StateFlow<InboxUiState> = _state.asStateFlow()

    /** A failed look keeps the messages that are known. */
    fun load(lang: String) {
        viewModelScope.launch { look(lang) }
    }

    /** Opening the list reads it. What was new keeps its mark until the next look. */
    fun open(lang: String) {
        viewModelScope.launch {
            look(lang)
            if (_state.value.unread > 0 && sendRead() is AdminActionResult.Success) _state.update { it.copy(unread = 0) }
        }
    }

    private suspend fun look(lang: String) {
        when (val result = fetch(lang)) {
            is AdminActionResult.Success -> _state.value = InboxUiState(result.value.messages, result.value.unread)
            is AdminActionResult.Failure -> _state.update { it.copy(failure = result) }
        }
    }
}
