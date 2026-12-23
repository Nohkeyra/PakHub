package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.PriceConflictDto
import com.example.data.repository.AdminActionResult
import com.example.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConflictsUiState(
    val conflicts: List<PriceConflictDto> = emptyList(),
    val busyId: String? = null,
    val hasFailed: Boolean = false,
)

/** Prices sent late that the server refused, because the order had changed since. */
class ConflictsViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(ConflictsUiState())
    val state: StateFlow<ConflictsUiState> = _state.asStateFlow()

    /** A failed look keeps what is known; the next visit to the home screen looks again. */
    fun load() {
        viewModelScope.launch {
            val result = container.authedCaller.call { container.operationsApi.priceConflicts(it) }
            if (result is AdminActionResult.Success) _state.update { it.copy(conflicts = result.value.conflicts) }
        }
    }

    fun dismiss(conflict: PriceConflictDto) {
        if (_state.value.busyId != null) return
        _state.update { it.copy(busyId = conflict.id, hasFailed = false) }
        viewModelScope.launch {
            val result = container.authedCaller.call { container.operationsApi.dismissPriceConflict(conflict.id, it) }
            _state.update {
                val isGone = result is AdminActionResult.Success
                it.copy(
                    conflicts = if (isGone) it.conflicts - conflict else it.conflicts,
                    busyId = null,
                    hasFailed = !isGone,
                )
            }
        }
    }
}
