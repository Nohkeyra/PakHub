package com.example.data.remote

import com.squareup.moshi.JsonClass

/** What only the server can answer about this account. */
@JsonClass(generateAdapter = true)
data class SelfCheckDto(val session: String = "", val database: String = "", val push: String = "")

/** One line of a self-test: the same ids and statuses as in Pu, and a short code, never a message. */
@JsonClass(generateAdapter = true)
data class CheckResultDto(val id: String, val status: String, val error: String = "")

@JsonClass(generateAdapter = true)
data class DiagnosticReportDto(
    /** The same on every try, so that the server keeps one copy. */
    val reportId: String,
    val app: String,
    val version: String,
    val platform: String,
    val model: String,
    val os: String,
    val takenAt: String,
    val checks: List<CheckResultDto>,
)

@JsonClass(generateAdapter = true)
data class ReportReceivedDto(val status: String = "", val duplicate: Boolean = false)

@JsonClass(generateAdapter = true)
data class StoredReportDto(
    val id: String,
    val app: String = "",
    val version: String = "",
    val model: String = "",
    val os: String = "",
    val role: String = "",
    val takenAt: String = "",
    val checks: List<CheckResultDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class FailureCountDto(val id: String, val count: Int = 0)

@JsonClass(generateAdapter = true)
data class VersionCountDto(val app: String = "", val version: String = "", val reports: Int = 0, val withFailures: Int = 0)

@JsonClass(generateAdapter = true)
data class ErrorCountDto(val id: String, val error: String = "", val count: Int = 0)

@JsonClass(generateAdapter = true)
data class ReportSummaryDto(
    val total: Int = 0,
    val withFailures: Int = 0,
    val failures: List<FailureCountDto> = emptyList(),
    val versions: List<VersionCountDto> = emptyList(),
    val errors: List<ErrorCountDto> = emptyList(),
)

/** The newest reports first, for the admin only. */
@JsonClass(generateAdapter = true)
data class DiagnosticReportsDto(val reports: List<StoredReportDto> = emptyList(), val summary: ReportSummaryDto = ReportSummaryDto())
