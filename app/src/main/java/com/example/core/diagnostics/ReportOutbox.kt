package com.example.core.diagnostics

import android.content.SharedPreferences
import com.example.data.remote.DiagnosticReportDto
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class Delivery { DELIVERED, PENDING, REJECTED }

@JsonClass(generateAdapter = true)
data class WaitingReport(val uid: String, val report: DiagnosticReportDto)

/**
 * A self-test report waits here until the server has it, and keeps its id on every try, so it is
 * stored once however often it is sent. A report only goes out under the account that made it.
 */
class ReportOutbox(
    private val preferences: SharedPreferences,
    moshi: Moshi,
    private val currentUid: () -> String?,
    private val post: suspend (DiagnosticReportDto) -> Delivery,
) {
    private val adapter = moshi.adapter<List<WaitingReport>>(
        Types.newParameterizedType(List::class.java, WaitingReport::class.java),
    )
    private val sending = Mutex()

    fun waiting(): List<WaitingReport> = synchronized(this) {
        runCatching { adapter.fromJson(preferences.getString(KEY, null) ?: "[]") }.getOrNull().orEmpty()
    }

    fun add(uid: String, report: DiagnosticReportDto) = synchronized(this) {
        keep(waiting().filterNot { it.report.reportId == report.reportId } + WaitingReport(uid, report))
    }

    private fun remove(reportId: String) = synchronized(this) {
        keep(waiting().filterNot { it.report.reportId == reportId })
    }

    private fun keep(list: List<WaitingReport>) {
        preferences.edit().putString(KEY, adapter.toJson(list.takeLast(MOST_WAITING))).apply()
    }

    /**
     * Tries every report of the signed-in account, then again after each wait in [waits].
     * Null when none was left to send.
     */
    suspend fun flush(waits: List<Long> = emptyList()): Delivery? = sending.withLock {
        val uid = currentUid() ?: return@withLock Delivery.PENDING
        var last: Delivery? = null
        for (item in waiting().filter { it.uid == uid }) {
            var outcome = post(item.report)
            for (wait in waits) {
                if (outcome != Delivery.PENDING) break
                delay(wait)
                outcome = post(item.report)
            }
            if (outcome != Delivery.PENDING) remove(item.report.reportId)
            last = outcome
        }
        last
    }

    private companion object {
        const val KEY = "waiting_reports"
        const val MOST_WAITING = 5
    }
}
