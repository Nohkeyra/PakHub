package com.example.ui

import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.auth.GoogleCredentialHelper
import com.example.core.localization.AppLanguage
import com.example.core.preferences.AppPreferencesRepository
import com.example.core.preferences.UiPreferences
import com.example.data.repository.AuthRepository
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.AuthUiState
import com.example.domain.model.BackendHealthState
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(
    private val preferencesRepository: AppPreferencesRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    /** Null until the stored choice is read, so the app never starts in the wrong theme or language. */
    val uiPreferences: StateFlow<UiPreferences?> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    val authState: StateFlow<AuthUiState> = authRepository.authState
    val backendHealth: StateFlow<BackendHealthState> = authRepository.backendHealth

    private val _signOutAllError = MutableStateFlow(false)
    val signOutAllError: StateFlow<Boolean> = _signOutAllError.asStateFlow()

    private val _isSigningOut = MutableStateFlow(false)
    val isSigningOut: StateFlow<Boolean> = _isSigningOut.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun toggleThemeMode() {
        val next = if ((uiPreferences.value ?: return).themeMode == AppThemeMode.DARK) {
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
        val next = if ((uiPreferences.value ?: return).language == AppLanguage.ENGLISH) {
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

    fun signOutCurrentDevice(credentialManager: CredentialManager, leaveDevice: suspend () -> Unit) {
        if (_isSigningOut.value) return
        viewModelScope.launch {
            _isSigningOut.value = true
            _signOutAllError.value = false
            try {
                val isAdmin = (authState.value as? AuthUiState.Authenticated)
                    ?.session?.adminState is AdminVerificationState.AdminVerified
                leaveDevice()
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

    /** [leaveDevice] runs only once the server has ended the sessions; until then the account stays here. */
    fun signOutAllDevices(credentialManager: CredentialManager, leaveDevice: suspend () -> Unit) {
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
                leaveDevice()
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
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppViewModel(preferencesRepository, authRepository) as T
        }
    }
}
