package com.example.core.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.repository.syncSignedInUserProfile
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "WawasanAuth"

/**
 * Null-safe recursive unwrapper so Credential Manager always receives an Activity
 * even when triggered from themed Compose containers, dialogs, or bottom sheets.
 */
tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface GoogleSignInOutcome {
    data object Success : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Failure(val message: String?) : GoogleSignInOutcome
}

object GoogleCredentialHelper {

    /**
     * Silent startup attempt using previously authorized accounts only.
     * Uses a single credential option per request for API 36 compatibility.
     */
    suspend fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
    ): Boolean {
        if (Firebase.auth.currentUser != null) return true
        val activity = context.findActivity() ?: return false
        val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
            ?: return false

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
                Firebase.auth.signInWithCredential(firebaseCredential).await()
                syncSignedInUserProfile()
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            false
        } catch (e: Exception) {
            Log.w(TAG, "Silent Google auto sign-in unavailable: ${e.message}")
            false
        }
    }

    /**
     * Interactive Google Sign-In sheet triggered by an explicit button click.
     * Uses a single `GetSignInWithGoogleOption` per request for API 36 responsiveness.
     */
    suspend fun signInWithGoogleInteractive(
        context: Context,
        credentialManager: CredentialManager,
    ): GoogleSignInOutcome {
        val activity = context.findActivity()
            ?: return GoogleSignInOutcome.Failure(null)
        val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
            ?: return GoogleSignInOutcome.Failure(null)

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
                Firebase.auth.signInWithCredential(firebaseCredential).await()
                syncSignedInUserProfile()
                GoogleSignInOutcome.Success
            } else {
                GoogleSignInOutcome.Failure(null)
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            GoogleSignInOutcome.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            GoogleSignInOutcome.Failure(e.localizedMessage)
        }
    }

    /**
     * Clears Credential Manager state and signs out from Firebase Auth inside
     * [NonCancellable] so UI unmounting cannot interrupt teardown.
     */
    suspend fun clearCredentialsAndSignOut(credentialManager: CredentialManager) {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
            }
        }
    }
}
