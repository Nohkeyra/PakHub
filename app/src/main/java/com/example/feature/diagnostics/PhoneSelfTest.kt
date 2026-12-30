package com.example.feature.diagnostics

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import com.example.BuildConfig
import com.example.core.diagnostics.SelfTest
import com.example.core.time.isoNow
import com.example.data.remote.CheckResultDto
import com.example.data.remote.DiagnosticReportDto
import com.example.data.remote.SelfCheckDto
import com.example.data.repository.AdminActionResult
import com.example.di.AppContainer
import com.example.feature.delivery.CurrentPlace
import com.example.feature.more.isAllowedToNotify
import com.example.push.PushManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import com.google.firebase.messaging.messaging
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * The checks of "App diagnostics" on this phone. Each does the real thing it names and only reads;
 * the one file written is its own, in the cache, and removed again.
 */
fun phoneSelfTest(context: Context, container: AppContainer): Map<String, suspend () -> SelfTest.Outcome> {
    // Asked once and shared by the three checks that need the server's side.
    val asking = Mutex()
    var answer: AdminActionResult<SelfCheckDto>? = null
    suspend fun askServer(): AdminActionResult<SelfCheckDto> = asking.withLock {
        answer ?: run {
            // Only while notifications are on: asking for an address otherwise would make a new one.
            val address = if (PushManager.isEnabled(context)) {
                runCatching { Firebase.messaging.token.await() }.getOrNull()
            } else {
                null
            }
            container.authedCaller.call { container.operationsApi.selfCheck(it, address?.let(::addressHash)) }
        }.also { answer = it }
    }
    suspend fun serverSide(): SelfCheckDto? = (askServer() as? AdminActionResult.Success)?.value

    return mapOf(
        check("network") {
            val manager = context.getSystemService(ConnectivityManager::class.java)
            val network = manager.activeNetwork?.let(manager::getNetworkCapabilities)
            when {
                network == null || !network.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> SelfTest.fail("offline")
                !network.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> SelfTest.warning("not-confirmed")
                else -> SelfTest.pass
            }
        },
        check("backend") {
            val started = SystemClock.elapsedRealtime()
            val response = container.operationsApi.ready()
            when {
                !response.isSuccessful -> SelfTest.fail("HTTP ${response.code()}")
                SystemClock.elapsedRealtime() - started > SLOW_MS -> SelfTest.warning("slow")
                else -> SelfTest.pass
            }
        },
        // Only a guest is shown this one: can the phone reach Google's sign-in service at all? Any answer will
        // do, so it names no account and sends no key.
        check("signin_service") {
            withContext(Dispatchers.IO) {
                val connection = URL(SIGN_IN_SERVICE).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = SIGN_IN_WAIT_MS
                    connection.readTimeout = SIGN_IN_WAIT_MS
                    val code = connection.responseCode
                    if (code >= 500) SelfTest.fail("HTTP $code") else SelfTest.pass
                } finally {
                    connection.disconnect()
                }
            }
        },
        check("authentication") {
            // A new token from Firebase, so an old cached one cannot pass for a working sign-in.
            val token = Firebase.auth.currentUser?.getIdToken(true)?.await()?.token
            if (token.isNullOrBlank()) SelfTest.fail("no-token") else SelfTest.pass
        },
        check("session") {
            when (val result = askServer()) {
                is AdminActionResult.Success -> SelfTest.pass
                is AdminActionResult.Failure -> when (result.httpCode) {
                    401 -> SelfTest.fail("HTTP 401")
                    null -> SelfTest.fail("offline")
                    else -> SelfTest.warning("HTTP ${result.httpCode}")
                }
            }
        },
        check("firebase") {
            // A public document read from Google's servers, not from the phone's cache.
            Firebase.firestore.collection("app_config").document("version").get(Source.SERVER).await()
            SelfTest.pass
        },
        check("firestore") {
            val uid = Firebase.auth.currentUser?.uid
            if (uid == null) {
                SelfTest.fail("no-token")
            } else {
                Firebase.firestore.collection("users").document(uid).get(Source.SERVER).await()
                if (serverSide()?.database == "fail") SelfTest.fail("server-database") else SelfTest.pass
            }
        },
        check("notifications") {
            when {
                !isAllowedToNotify(context) -> SelfTest.warning("not-allowed")
                !PushManager.isEnabled(context) -> SelfTest.warning("turned-off")
                else -> pushOutcome(serverSide()?.push)
            }
        },
        // Never asks for permission, and the position stays on the phone.
        check("location") {
            when {
                !CurrentPlace.isAllowed(context) -> SelfTest.notTested("no-permission")
                CurrentPlace.find(context) is CurrentPlace.Answer.Found -> SelfTest.pass
                else -> SelfTest.warning("no-position")
            }
        },
        check("menu") {
            val response = container.apiService.getMenu()
            val menu = response.body()
            when {
                !response.isSuccessful || menu == null -> SelfTest.fail("HTTP ${response.code()}")
                menu.items.isEmpty() -> SelfTest.fail("empty")
                menu.isDefault -> SelfTest.warning("built-in-list")
                else -> SelfTest.pass
            }
        },
        check("storage") {
            withContext(Dispatchers.IO) {
                val file = File(context.cacheDir, "self_test")
                val value = UUID.randomUUID().toString()
                file.writeText(value)
                val kept = file.readText() == value
                file.delete()
                if (kept) SelfTest.pass else SelfTest.fail("not-kept")
            }
        },
        check("version") {
            val newer = container.appUpdates.newer()
            when {
                newer == null -> SelfTest.notTested("unknown")
                newer.isEmpty() -> SelfTest.pass
                else -> SelfTest.warning("latest $newer")
            }
        },
    )
}

/** Without an account: nothing is asked in anyone's name, and what needs a sign-in is named, not failed. */
fun guestSelfTest(context: Context, container: AppContainer): Map<String, suspend () -> SelfTest.Outcome> =
    phoneSelfTest(context, container) +
        SelfTest.ACCOUNT_IDS.map { check(it) { SelfTest.notTested(SelfTest.NEEDS_SIGN_IN) } } +
        // A guest has no notifications yet, so only whether the phone would let them in, and a no is not a fault.
        check("notifications") { if (isAllowedToNotify(context)) SelfTest.pass else SelfTest.notTested("not-allowed") }

/** What the server's answer about the saved notification address comes to. */
internal fun pushOutcome(push: String?): SelfTest.Outcome = when (push) {
    "ok" -> SelfTest.pass
    "none", "invalid" -> SelfTest.fail("server-$push")
    // The account keeps one address, and it is another app's or phone's.
    "other" -> SelfTest.warning("other-device")
    else -> SelfTest.warning("not-confirmed")
}

internal fun addressHash(address: String): String =
    MessageDigest.getInstance("SHA-256").digest(address.trim().toByteArray()).joinToString("") { "%02x".format(it) }

/** What the admin receives: results and the phone's model and versions, nothing about the person. */
fun buildReport(results: List<CheckResultDto>) = DiagnosticReportDto(
    reportId = UUID.randomUUID().toString(),
    app = "pakhub",
    version = BuildConfig.VERSION_NAME,
    platform = "android",
    model = "${Build.MANUFACTURER} ${Build.MODEL}".take(60),
    os = "Android ${Build.VERSION.RELEASE}",
    takenAt = isoNow(),
    checks = results,
)

private fun check(id: String, body: suspend () -> SelfTest.Outcome) = id to body

private const val SLOW_MS = 5_000L
private const val SIGN_IN_SERVICE = "https://identitytoolkit.googleapis.com/v1/projects"
private const val SIGN_IN_WAIT_MS = 9_000
