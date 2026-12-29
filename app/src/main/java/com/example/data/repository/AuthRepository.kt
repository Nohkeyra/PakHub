package com.example.data.repository

import android.util.Log
import com.example.data.remote.AuthTokenProvider
import com.example.data.remote.WawasanApiService
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.AuthUiState
import com.example.domain.model.AuthenticatedSession
import com.example.domain.model.BackendHealthState
import com.example.domain.model.roleFromClaims
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.IOException

private const val TAG = "WawasanAuthRepo"
private val RETRY_WAITS_MS = longArrayOf(5_000L, 30_000L, 120_000L)

interface AuthRepository {
    val authState: StateFlow<AuthUiState>
    val backendHealth: StateFlow<BackendHealthState>
    suspend fun verifyCurrentSessionWithBackend(): AdminVerificationState
    suspend fun checkBackendHealth(): BackendHealthState
    suspend fun revokeCurrentDeviceOnBackend(): Boolean
    suspend fun revokeAllDevicesOnBackend(): Boolean
    fun clearCachedToken()
}

/**
 * Coordinates the existing Firebase Auth (`restoran-wawasan`) session with the
 * authoritative Render Express endpoints (`GET /api/admin/verify`,
 * `POST /api/admin/logout`, `POST /api/admin/logout-all`, `GET /api/health`).
 */
class FirebaseWawasanAuthRepository(
    private val apiService: WawasanApiService,
    private val tokenProvider: AuthTokenProvider,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : AuthRepository {

    private val firebaseAuth: FirebaseAuth = Firebase.auth

    private val _authState = MutableStateFlow<AuthUiState>(
        firebaseAuth.currentUser?.toAuthUiState() ?: AuthUiState.Unauthenticated,
    )
    override val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _backendHealth = MutableStateFlow<BackendHealthState>(BackendHealthState.Unknown)
    override val backendHealth: StateFlow<BackendHealthState> = _backendHealth.asStateFlow()

    @Volatile
    private var retry: Job? = null

    @Volatile
    private var syncedProfileUid: String? = null

    @Volatile
    private var inFlightSyncUid: String? = null

    private val idTokenListener = FirebaseAuth.IdTokenListener { auth ->
        val user = auth.currentUser
        if (user == null) {
            syncedProfileUid = null
            inFlightSyncUid = null
            tokenProvider.updateToken(null)
            _authState.value = AuthUiState.Unauthenticated
        } else {
            _authState.value = AuthUiState.Authenticated(user.toSession(adminState = shownState(user)))
            scope.launch {
                try {
                    val token = user.getIdToken(false).await().token
                    tokenProvider.updateToken(token)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Unable to sync refreshed ID token: ${e.message}")
                }
                if (syncedProfileUid != user.uid && inFlightSyncUid != user.uid) {
                    inFlightSyncUid = user.uid
                    try {
                        if (syncSignedInUserProfile() && firebaseAuth.currentUser?.uid == user.uid) {
                            syncedProfileUid = user.uid
                        }
                    } finally {
                        if (inFlightSyncUid == user.uid) inFlightSyncUid = null
                    }
                }
            }
        }
    }

    init {
        firebaseAuth.addIdTokenListener(idTokenListener)
    }

    override suspend fun verifyCurrentSessionWithBackend(): AdminVerificationState {
        val user = firebaseAuth.currentUser ?: run {
            tokenProvider.updateToken(null)
            _authState.value = AuthUiState.Unauthenticated
            return AdminVerificationState.Idle
        }

        retry?.cancel()
        show(user, AdminVerificationState.Verifying)

        askServer(user)?.let {
            show(user, it)
            return it
        }
        val fallback = shownState(user).takeIf { it is AdminVerificationState.AdminVerified }
            ?: roleFromClaims(savedClaims(user))
        show(user, fallback)
        if (fallback != AdminVerificationState.BackendUnreachable) askAgainLater(user)
        return fallback
    }

    /** The server's answer, or null when it gave none. */
    private suspend fun askServer(user: FirebaseUser): AdminVerificationState? = try {
        val freshToken = user.getIdToken(true).await().token
            ?: throw IOException("Missing Firebase ID token")
        tokenProvider.updateToken(freshToken)

        val response = apiService.verifyAdmin("Bearer $freshToken")
        when {
            response.isSuccessful && response.body()?.admin == true -> {
                val claimsUpdated = response.body()?.claimsUpdated == true
                if (claimsUpdated) {
                    // Force-refresh ID token immediately so newly copied `admin: true` claim
                    // takes effect for future Phase 2 Firestore listeners.
                    val updatedToken = user.getIdToken(true).await().token
                    tokenProvider.updateToken(updatedToken)
                }
                AdminVerificationState.AdminVerified(claimsRefreshed = claimsUpdated)
            }
            response.code() == 401 || response.code() == 403 -> AdminVerificationState.NotAdmin
            else -> {
                Log.w(TAG, "Unexpected /api/admin/verify status: ${response.code()}")
                null
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Backend admin verification unreachable: ${e.message}")
        null
    }

    private suspend fun savedClaims(user: FirebaseUser): Map<String, Any?>? = try {
        user.getIdToken(false).await().claims
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "No saved ID token to read the role from: ${e.message}")
        null
    }

    /** Asks quietly until the server answers, so the screen in use is not covered again. */
    private fun askAgainLater(user: FirebaseUser) {
        retry = scope.launch {
            for (wait in RETRY_WAITS_MS) {
                delay(wait)
                if (firebaseAuth.currentUser?.uid != user.uid) return@launch
                val answer = askServer(user) ?: continue
                show(user, answer)
                return@launch
            }
        }
    }

    private fun shownState(user: FirebaseUser): AdminVerificationState =
        (_authState.value as? AuthUiState.Authenticated)?.session?.takeIf { it.uid == user.uid }?.adminState
            ?: AdminVerificationState.Idle

    /** Nothing happens after a sign-out or a change of account while the server was asked. */
    private fun show(user: FirebaseUser, state: AdminVerificationState) {
        if (firebaseAuth.currentUser?.uid != user.uid) return
        _authState.value = AuthUiState.Authenticated(user.toSession(adminState = shownState(user).followedBy(state)))
    }

    override suspend fun checkBackendHealth(): BackendHealthState {
        _backendHealth.value = BackendHealthState.Checking
        val state = try {
            val response = apiService.checkHealth()
            if (response.isSuccessful) {
                val body = response.body()
                val dbOk = body?.database?.status == "connected"
                if (body?.status == "ok") {
                    BackendHealthState.Healthy(databaseConnected = dbOk)
                } else {
                    BackendHealthState.Unavailable
                }
            } else {
                BackendHealthState.Unavailable
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Backend health check failed: ${e.message}")
            BackendHealthState.Unavailable
        }
        _backendHealth.value = state
        return state
    }

    override suspend fun revokeCurrentDeviceOnBackend(): Boolean {
        val user = firebaseAuth.currentUser ?: return true
        return try {
            val token = user.getIdToken(false).await().token ?: tokenProvider.currentIdTokenOrNull()
                ?: return false
            val response = apiService.logoutAdminSession("Bearer $token")
            response.isSuccessful
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Backend single-device logout revocation failed: ${e.message}")
            false
        }
    }

    override suspend fun revokeAllDevicesOnBackend(): Boolean {
        val user = firebaseAuth.currentUser ?: return false
        return try {
            val token = user.getIdToken(true).await().token ?: return false
            tokenProvider.updateToken(token)
            val response = apiService.logoutAllAdminDevices("Bearer $token")
            response.isSuccessful
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Backend logout-all revocation failed: ${e.message}")
            false
        }
    }

    override fun clearCachedToken() {
        tokenProvider.updateToken(null)
    }

    private fun FirebaseUser.toAuthUiState(): AuthUiState =
        AuthUiState.Authenticated(toSession(adminState = AdminVerificationState.Idle))

    private fun FirebaseUser.toSession(adminState: AdminVerificationState): AuthenticatedSession =
        AuthenticatedSession(
            uid = uid,
            displayName = displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore('@').orEmpty(),
            email = email.orEmpty(),
            emailVerified = isEmailVerified,
            photoUrl = photoUrl?.toString(),
            adminState = adminState,
        )
}
