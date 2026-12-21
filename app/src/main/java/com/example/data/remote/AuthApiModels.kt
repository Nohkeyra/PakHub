package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Response from `GET /api/health` (`server.ts`).
 */
@JsonClass(generateAdapter = true)
data class HealthDatabaseDto(
    @Json(name = "status") val status: String = "disconnected",
)

@JsonClass(generateAdapter = true)
data class HealthResponseDto(
    @Json(name = "status") val status: String = "unavailable",
    @Json(name = "database") val database: HealthDatabaseDto? = null,
)

/**
 * Response from `GET /api/admin/verify` (`server/routes/authRoutes.ts`).
 * `claimsUpdated == true` signals the app to force-refresh the Firebase ID token
 * so the newly synced `admin: true` custom claim takes effect for Firestore rules.
 */
@JsonClass(generateAdapter = true)
data class AdminVerifyResponseDto(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "verified") val verified: Boolean = false,
    @Json(name = "admin") val admin: Boolean = false,
    @Json(name = "claimsUpdated") val claimsUpdated: Boolean = false,
)

/**
 * Response from `POST /api/admin/logout` and `POST /api/admin/logout-all`.
 */
@JsonClass(generateAdapter = true)
data class SimpleAuthResponseDto(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "message") val message: String? = null,
    @Json(name = "error") val error: String? = null,
)
