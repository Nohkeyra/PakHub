package com.example.ui

import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.auth.GoogleCredentialHelper
import com.example.core.config.BackendConfig
import com.example.core.localization.AppLanguage
import com.example.core.preferences.AppPreferencesRepository
import com.example.core.preferences.UiPreferences
import com.example.data.firebase.FirebaseIntegrationGateway
import com.example.data.repository.AuthRepository
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.AuthUiState
import com.example.domain.model.BackendHealthState
import com.example.domain.model.IntegrationStatus
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EnvironmentSnapshot(
    val backendBaseUrl: String = BackendConfig.BACKEND_BASE_URL,
    val firebaseProjectId: String = BackendConfig.FIREBASE_PROJECT_ID,
    val firestoreDatabaseId: String = BackendConfig.FIRESTORE_DATABASE_ID,
    val buildStage: String = BackendConfig.BUILD_STAGE,
    val authStatus: IntegrationStatus = IntegrationStatus.Connected,
    val firestoreStatus: IntegrationStatus = IntegrationStatus.PendingApproval,
)

class AppViewModel(
    private val preferencesRepository: AppPreferencesRepository,
    private val authRepository: AuthRepository,
    firebaseGateway: FirebaseIntegrationGateway,
) : ViewModel() {

    val uiPreferences: StateFlow<UiPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiPreferences(),
        )

    val authState: StateFlow<AuthUiState> = authRepository.authState
    val backendHealth: StateFlow<BackendHealthState> = authRepository.backendHealth

    private val _signOutAllError = MutableStateFlow(false)
    val signOutAllError: StateFlow<Boolean> = _signOutAllError.asStateFlow()

    private val _isSigningOut = MutableStateFlow(false)
    val isSigningOut: StateFlow<Boolean> = _isSigningOut.asStateFlow()

    val environment: EnvironmentSnapshot = EnvironmentSnapshot(
        firebaseProjectId = firebaseGateway.projectId,
        firestoreDatabaseId = firebaseGateway.databaseId,
        authStatus = firebaseGateway.authStatus,
        firestoreStatus = firebaseGateway.firestoreStatus,
    )

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun toggleThemeMode() {
        val next = if (uiPreferences.value.themeMode == AppThemeMode.DARK) {
            AppThemeMode.LIGHT
        } else {
            AppThemeMode.DARK
        }
        setThemeMode(next)
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setLanguage(language)
        }
    }

    fun toggleLanguage() {
        val next = if (uiPreferences.value.language == AppLanguage.ENGLISH) {
            AppLanguage.BAHASA_MELAYU
        } else {
            AppLanguage.ENGLISH
        }
        setLanguage(next)
    }

    fun verifySessionWithBackend() {
        viewModelScope.launch {
            authRepository.verifyCurrentSessionWithBackend()
        }
    }

    fun checkBackendHealth() {
        viewModelScope.launch {
            authRepository.checkBackendHealth()
        }
    }

    fun signOutCurrentDevice(credentialManager: CredentialManager) {
        if (_isSigningOut.value) return
        viewModelScope.launch {
            _isSigningOut.value = true
            _signOutAllError.value = false
            try {
                val isAdmin = (authState.value as? AuthUiState.Authenticated)
                    ?.session?.adminState is AdminVerificationState.AdminVerified
                if (isAdmin) {
                    authRepository.revokeCurrentDeviceOnBackend()
                }
                authRepository.clearCachedToken()
                GoogleCredentialHelper.clearCredentialsAndSignOut(credentialManager)
            } finally {
                _isSigningOut.value = false
            }
        }
    }

    fun signOutAllDevices(credentialManager: CredentialManager) {
        if (_isSigningOut.value) return
        viewModelScope.launch {
            _isSigningOut.value = true
            _signOutAllError.value = false
            try {
                val revoked = authRepository.revokeAllDevicesOnBackend()
                if (!revoked) {
                    // Match production authService.ts: keep local session so admin can retry.
                    _signOutAllError.value = true
                    return@launch
                }
                authRepository.clearCachedToken()
                GoogleCredentialHelper.clearCredentialsAndSignOut(credentialManager)
            } finally {
                _isSigningOut.value = false
            }
        }
    }

    fun dismissSignOutAllError() {
        _signOutAllError.value = false
    }

    class Factory(
        private val preferencesRepository: AppPreferencesRepository,
        private val authRepository: AuthRepository,
        private val firebaseGateway: FirebaseIntegrationGateway,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppViewModel(preferencesRepository, authRepository, firebaseGateway) as T
        }
    }
}
