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

/**
 * What the ID token itself says, for when the server cannot answer: a customer is not shut out by a
 * slow or failing server. Without a token nothing is decided. The server and the Firestore rules
 * still decide what the account may read and change.
 */
fun roleFromClaims(claims: Map<String, Any?>?): AdminVerificationState = when {
    claims == null -> AdminVerificationState.BackendUnreachable
    claims["admin"] == true -> AdminVerificationState.AdminVerified(claimsRefreshed = false)
    else -> AdminVerificationState.NotAdmin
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
