package com.example.core.auth

import android.util.Log
import com.example.core.time.isoNow
import com.example.data.repository.syncSignedInUserProfile
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

enum class EmailAuthMode { SIGN_IN, REGISTER, RESET }

data class EmailAuthInput(
    val mode: EmailAuthMode,
    val email: String,
    val password: String = "",
    val name: String = "",
    val phone: String = "",
)

enum class EmailAuthResult { SUCCESS, WRONG_CREDENTIALS, EMAIL_IN_USE, WEAK_PASSWORD, TOO_MANY_TRIES, OFFLINE, FAILED }

/** Email and password accounts of the same Firebase project that Pu uses. */
object EmailAuthHelper {

    private const val TAG = "WawasanAuth"
    const val MIN_PASSWORD_LENGTH = 6
    private const val PROFILE_TIMEOUT_MS = 10_000L

    suspend fun submit(input: EmailAuthInput): EmailAuthResult = try {
        val email = input.email.trim()
        when (input.mode) {
            EmailAuthMode.SIGN_IN -> {
                Firebase.auth.signInWithEmailAndPassword(email, input.password).await()
                syncSignedInUserProfile()
            }
            EmailAuthMode.RESET -> Firebase.auth.sendPasswordResetEmail(email).await()
            EmailAuthMode.REGISTER -> register(email, input)
        }
        EmailAuthResult.SUCCESS
    } catch (e: CancellationException) {
        throw e
    } catch (_: FirebaseAuthWeakPasswordException) {
        EmailAuthResult.WEAK_PASSWORD
    } catch (_: FirebaseAuthUserCollisionException) {
        EmailAuthResult.EMAIL_IN_USE
    } catch (_: FirebaseAuthInvalidCredentialsException) {
        EmailAuthResult.WRONG_CREDENTIALS
    } catch (_: FirebaseAuthInvalidUserException) {
        // Do not reveal whether the account exists.
        if (input.mode == EmailAuthMode.RESET) EmailAuthResult.SUCCESS else EmailAuthResult.WRONG_CREDENTIALS
    } catch (_: FirebaseTooManyRequestsException) {
        EmailAuthResult.TOO_MANY_TRIES
    } catch (_: FirebaseNetworkException) {
        EmailAuthResult.OFFLINE
    } catch (e: Exception) {
        Log.w(TAG, "Email sign-in failed: ${e.javaClass.simpleName}")
        EmailAuthResult.FAILED
    }

    // The sign-in screen closes as soon as the account exists, which cancels its scope.
    private suspend fun register(email: String, input: EmailAuthInput) = withContext(NonCancellable) {
        val user = Firebase.auth.createUserWithEmailAndPassword(email, input.password).await().user
            ?: error("Missing user after registration")
        val resolvedEmail = (user.email ?: email).trim()
        val safeName = input.name.trim().ifEmpty { resolvedEmail.substringBefore("@") }
        try {
            if (safeName.isNotEmpty()) {
                user.updateProfile(userProfileChangeRequest { displayName = safeName }).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Auth displayName was not saved: ${e.javaClass.simpleName}")
        }
        try {
            // Fields and names allowed by `firestore.rules` for a new `users/{uid}`.
            val saving = Firebase.firestore.collection("users").document(user.uid).set(
                mapOf(
                    "uid" to user.uid,
                    "name" to safeName,
                    "email" to resolvedEmail,
                    "contact" to input.phone.trim(),
                    "updatedAt" to isoNow(),
                ),
            )
            // Without a connection Firestore waits forever; it still sends the profile later.
            withTimeout(PROFILE_TIMEOUT_MS) { saving.await() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Profile was not saved (${e.code}): ${e.message}")
        } catch (e: Exception) {
            Log.w(TAG, "Profile was not saved: ${e.javaClass.simpleName}")
        }
        try {
            user.sendEmailVerification().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Verification email was not sent: ${e.javaClass.simpleName}")
        }
    }
}
