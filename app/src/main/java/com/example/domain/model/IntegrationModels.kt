package com.example.domain.model

/**
 * Sealed representation of integration readiness across external systems.
 */
sealed interface IntegrationStatus {
    data object PendingApproval : IntegrationStatus
    data object NotConnected : IntegrationStatus
    data object Connected : IntegrationStatus
}

/**
 * Explicit UI state sealed contract for future feature ViewModels.
 */
sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val messageResId: Int) : UiState<Nothing>
}
