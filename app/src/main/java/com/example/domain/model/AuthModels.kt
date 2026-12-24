package com.example.domain.model

sealed interface AdminVerificationState {
    data object Idle : AdminVerificationState
    data object Verifying : AdminVerificationState
    data class AdminVerified(val claimsRefreshed: Boolean) : AdminVerificationState
    data object NotAdmin : AdminVerificationState
    data object BackendUnreachable : AdminVerificationState

    /**
     * What the screens show when a new check gives [next]. Someone the server has already confirmed
     * stays an admin while it is asked again, and when it cannot be reached; only its answer changes that.
     */
    fun followedBy(next: AdminVerificationState): AdminVerificationState =
        if (this is AdminVerified && (next is Verifying || next is BackendUnreachable)) this else next
}

sealed interface BackendHealthState {
    data object Unknown : BackendHealthState
    data object Checking : BackendHealthState
    data class Healthy(val databaseConnected: Boolean) : BackendHealthState
    data object Unavailable : BackendHealthState
}

data class AuthenticatedSession(
    val uid: String,
    val displayName: String,
    val email: String,
    val emailVerified: Boolean,
    val photoUrl: String? = null,
    val adminState: AdminVerificationState = AdminVerificationState.Idle,
)

sealed interface AuthUiState {
    data object Unauthenticated : AuthUiState
    data class Authenticated(val session: AuthenticatedSession) : AuthUiState
}
