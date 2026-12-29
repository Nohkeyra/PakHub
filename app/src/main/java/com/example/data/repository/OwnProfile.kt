package com.example.data.repository

import android.util.Log
import com.example.core.time.isoNow
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val PROFILE_SYNC_TAG = "WawasanProfile"
private const val PROFILE_SYNC_TIMEOUT_MS = 10_000L

private fun safeProfileName(displayName: String?, email: String): String =
    displayName?.trim()?.takeIf { it.isNotEmpty() } ?: email.substringBefore("@").trim()

/**
 * Changes fields of the signed-in user's own profile; [change] gives null to leave it as it is.
 * A transaction, so what the web app writes at the same time is not lost. It also fails without a
 * connection, where a plain write would wait for one with the button turning.
 */
suspend fun writeOwnProfile(change: (stored: DocumentSnapshot) -> Map<String, Any>?) {
    val user = checkNotNull(Firebase.auth.currentUser)
    val document = Firebase.firestore.collection("users").document(user.uid)
    Firebase.firestore.runTransaction { transaction ->
        val stored = transaction.get(document)
        val changed = change(stored)?.plus("updatedAt" to isoNow())
        if (changed != null && stored.exists()) {
            transaction.update(document, changed)
        } else if (changed != null) {
            val email = user.email?.trim().orEmpty()
            val owner = mapOf(
                "uid" to user.uid,
                "name" to safeProfileName(user.displayName, email),
                "email" to email,
            )
            transaction.set(document, owner + changed)
        }
    }.await()
}

/**
 * Ensures `/users/{uid}` exists after sign-in or session restore and fills blank identity fields
 * without overwriting values the user edited on the web app. Never fails sign-in when offline;
 * returns true once confirmed so callers can retry later if false.
 */
suspend fun syncSignedInUserProfile(timeoutMs: Long = PROFILE_SYNC_TIMEOUT_MS): Boolean = withContext(NonCancellable) {
    val user = Firebase.auth.currentUser ?: return@withContext false
    try {
        withTimeout(timeoutMs) {
            writeOwnProfile { stored ->
                val updates = mutableMapOf<String, Any>()
                val email = user.email?.trim().orEmpty()
                val displayName = safeProfileName(user.displayName, email)
                if (!stored.exists()) {
                    updates["uid"] = user.uid
                    updates["name"] = displayName
                    updates["email"] = email
                } else {
                    if (stored.getString("uid").isNullOrBlank()) updates["uid"] = user.uid
                    if (stored.getString("name").isNullOrBlank() && displayName.isNotBlank()) updates["name"] = displayName
                    if (stored.getString("email").isNullOrBlank() && email.isNotBlank()) updates["email"] = email
                }
                updates.takeIf { it.isNotEmpty() }
            }
        }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFirestoreException) {
        Log.w(PROFILE_SYNC_TAG, "Profile sync deferred (${e.code}): ${e.message}")
        false
    } catch (e: Exception) {
        Log.w(PROFILE_SYNC_TAG, "Profile sync skipped: ${e.javaClass.simpleName}")
        false
    }
}
