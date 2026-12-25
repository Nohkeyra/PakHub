package com.example.data.repository

import com.example.core.time.isoNow
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await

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
            val owner = mapOf("uid" to user.uid, "name" to user.displayName.orEmpty(), "email" to user.email.orEmpty())
            transaction.set(document, owner + changed)
        }
    }.await()
}
