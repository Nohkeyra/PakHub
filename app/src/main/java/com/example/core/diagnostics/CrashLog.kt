package com.example.core.diagnostics

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.data.remote.AppErrorReportDto
import com.example.data.remote.OperationsApi
import java.io.File
import kotlinx.coroutines.CancellationException

/**
 * A crash is written to the phone as it happens and sent to the restaurant's own server the next time
 * the app opens, so the admin reads it under System health. Crashlytics keeps the full trace.
 */
object CrashLog {
    private const val FILE = "last_crash.txt"
    private const val LONGEST = 4_000

    /** Where the person was; set as they move through the app. */
    @Volatile
    var screen: String = ""

    private fun file(context: Context) = File(context.filesDir, FILE)

    /** Keeps the handler that was there, so that Crashlytics and Android still hear of the crash. */
    fun install(context: Context) {
        val kept = file(context)
        val next = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val message = "${error.javaClass.name}: ${error.message.orEmpty()}".replace('\n', ' ')
                kept.writeText("$screen\n$message\n${error.stackTraceToString()}".take(LONGEST))
            }
            next?.uncaughtException(thread, error)
        }
    }

    suspend fun send(context: Context, api: () -> OperationsApi) {
        val kept = file(context)
        if (!kept.exists()) return
        val parts = runCatching { kept.readText().split('\n', limit = 3) }.getOrDefault(emptyList())
        if (parts.size < 3) {
            kept.delete()
            return
        }
        val report = AppErrorReportDto(
            app = "pakhub",
            version = BuildConfig.VERSION_NAME,
            device = "${Build.MODEL} · Android ${Build.VERSION.RELEASE}",
            screen = parts[0],
            message = parts[1],
            stack = parts[2],
        )
        try {
            // A report the server will never take is not kept for ever.
            val response = api().reportAppError(report)
            if (response.isSuccessful || response.code() == 400) kept.delete()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline: tried again the next time the app opens.
        }
    }
}
