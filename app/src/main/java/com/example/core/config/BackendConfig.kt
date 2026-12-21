package com.example.core.config

import com.example.BuildConfig

/**
 * Authoritative configuration pointing exclusively to the existing Restoran Wawasan
 * production infrastructure. Never replace or invent alternate backend/Firebase targets.
 */
object BackendConfig {
    const val BACKEND_BASE_URL: String = BuildConfig.BACKEND_BASE_URL
    const val FIREBASE_PROJECT_ID: String = BuildConfig.FIREBASE_PROJECT_ID
    const val FIRESTORE_DATABASE_ID: String = "(default)"
    const val BUILD_STAGE: String = "Phase 3 · Admin Actions"
}
