package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/** `POST /api/auth/email-code` and `/verify` (`server/routes/emailCodeRoutes.ts`), shared with Pu. */
@JsonClass(generateAdapter = true)
data class EmailCodeSendDto(
    @Json(name = "email") val email: String,
    @Json(name = "lang") val lang: String,
)

@JsonClass(generateAdapter = true)
data class EmailCodeSentDto(
    @Json(name = "requestId") val requestId: String = "",
    @Json(name = "resendAfterSeconds") val resendAfterSeconds: Int = 60,
)

@JsonClass(generateAdapter = true)
data class EmailCodeCheckDto(
    @Json(name = "requestId") val requestId: String,
    @Json(name = "email") val email: String,
    @Json(name = "code") val code: String,
)

@JsonClass(generateAdapter = true)
data class EmailCodeAcceptedDto(
    @Json(name = "customToken") val customToken: String = "",
)

@JsonClass(generateAdapter = true)
data class EmailCodeErrorDto(
    @Json(name = "code") val code: String? = null,
    @Json(name = "attemptsLeft") val attemptsLeft: Int? = null,
)
