package com.example.core.auth

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

/**
 * Removes the Firestore copy kept on the phone once its account has signed out. The SDK can only
 * clear it before its first use, so a sign-out is noted here and the next start does the clearing.
 */
object SignedOutCache {
    private const val PREFERENCES = "signed_out_cache"
    private const val KEY_OWNER = "owner"
    private const val KEY_DUE = "due"

    /** Call before anything else reads Firestore. */
    fun watch(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) return
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (isDue(preferences)) {
            // Kept for the next start when it fails.
            Firebase.firestore.clearPersistence()
                .addOnSuccessListener { preferences.edit().remove(KEY_DUE).apply() }
        }
        Firebase.auth.addAuthStateListener { note(preferences, it.currentUser?.uid) }
    }

    /** Remembers whose data may be on the phone; a sign-out or another account marks it for removal. */
    fun note(preferences: SharedPreferences, uid: String?) {
        val owner = preferences.getString(KEY_OWNER, null)
        val edit = preferences.edit().putString(KEY_OWNER, uid)
        if (owner != null && owner != uid) edit.putBoolean(KEY_DUE, true)
        edit.apply()
    }

    fun isDue(preferences: SharedPreferences): Boolean = preferences.getBoolean(KEY_DUE, false)
}
