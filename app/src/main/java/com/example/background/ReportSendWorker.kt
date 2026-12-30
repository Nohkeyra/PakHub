package com.example.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.WawasanApplication
import com.example.core.diagnostics.Delivery
import kotlinx.coroutines.CancellationException

/** Sends a self-test report that could not go out, once there is internet again. */
class ReportSendWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = try {
        val outbox = (applicationContext as WawasanApplication).appContainer.reportOutbox
        if (outbox.flush() == Delivery.PENDING && outbox.waiting().isNotEmpty() && runAttemptCount < MAX_RETRIES) {
            Result.retry()
        } else {
            Result.success()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Result.success()
    }

    private companion object {
        /** With the doubling wait this is more than a day. The next start of the app tries again. */
        const val MAX_RETRIES = 12
    }
}
