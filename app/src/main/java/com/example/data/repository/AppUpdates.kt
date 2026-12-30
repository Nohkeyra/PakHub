package com.example.data.repository

import android.content.Context
import androidx.core.content.edit
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody

/** What `version.json` of a release says. The build on `main` writes it, see `build-apk.yml`. */
@JsonClass(generateAdapter = true)
data class AppRelease(
    val versionCode: Int,
    val versionName: String,
    /** Anything older has to update before it can go on. */
    val minVersionCode: Int = 0,
    val sha256: String,
    val size: Long,
    val notes: ReleaseNotes = ReleaseNotes(),
)

@JsonClass(generateAdapter = true)
data class ReleaseNotes(val en: List<String> = emptyList(), val ms: List<String> = emptyList())

enum class UpdateCheck { CHECKING, LATEST, FAILED }

data class UpdateState(
    /** Only a release that is newer than this app. */
    val release: AppRelease? = null,
    val isOpen: Boolean = false,
    val isForced: Boolean = false,
    /** What came of the last time the person asked. */
    val check: UpdateCheck? = null,
    /** From 0 to 1 while the APK comes in. */
    val progress: Float? = null,
    val hasFailed: Boolean = false,
    val file: File? = null,
    /** The APK has just arrived; Android's installer opens once by itself. */
    val opensInstaller: Boolean = false,
)

/**
 * New versions from the public repository that holds only the APKs. Android itself refuses an APK
 * that is not signed with the key of this app; the checksum here finds a broken download first.
 * [client] must not add the sign-in token.
 */
class AppUpdates(
    context: Context,
    private val client: OkHttpClient,
    moshi: Moshi,
    private val scope: CoroutineScope,
    private val installed: Int = BuildConfig.VERSION_CODE,
) {
    private val adapter = moshi.adapter(AppRelease::class.java)
    private val folder = File(context.cacheDir, FOLDER)
    private val memory = context.getSharedPreferences("wawasan_device", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(UpdateState())
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var job: Job? = null
    private var checkedAt = 0L

    /** When the app comes to the front. Quiet, unless there is a version that was not put off before. */
    fun checkQuietly(now: Long) {
        if (job?.isActive == true || checkedAt > 0 && now - checkedAt < PAUSE_MS) return
        job = scope.launch {
            val release = latest() ?: return@launch
            checkedAt = now
            if (release.versionCode <= installed) {
                runInterruptible(Dispatchers.IO) { folder.deleteRecursively() }
                return@launch
            }
            val isForced = installed < release.minVersionCode
            val isPutOff = memory.getInt(PUT_OFF, 0) == release.versionCode
            _state.update { UpdateState(release, isOpen = it.isOpen || isForced || !isPutOff, isForced = isForced) }
        }
    }

    /** From the settings. */
    fun check() {
        if (_state.value.progress != null) return
        job?.cancel()
        _state.update { it.copy(check = UpdateCheck.CHECKING) }
        job = scope.launch {
            val release = latest()
            _state.value = when {
                release == null -> _state.value.copy(check = UpdateCheck.FAILED)
                release.versionCode <= installed -> UpdateState(check = UpdateCheck.LATEST)
                else -> UpdateState(release, isOpen = true, isForced = installed < release.minVersionCode)
            }
        }
    }

    /** For System health: the newer version's name, "" when this one is the newest, null when it could not ask. */
    suspend fun newer(): String? = latest()?.let { if (it.versionCode > installed) it.versionName else "" }

    fun later() {
        val release = _state.value.release ?: return
        job?.cancel()
        memory.edit { putInt(PUT_OFF, release.versionCode) }
        _state.update { UpdateState(release) }
    }

    fun download() {
        val release = _state.value.release ?: return
        if (_state.value.progress != null) return
        job?.cancel()
        _state.update { it.copy(progress = 0f, hasFailed = false, file = null) }
        job = scope.launch {
            val file = attempt { fetch(release) }
            _state.update { it.copy(progress = null, hasFailed = file == null, file = file, opensInstaller = file != null) }
        }
    }

    fun installerOpened(isOpen: Boolean) = _state.update { it.copy(opensInstaller = false, hasFailed = !isOpen) }

    private suspend fun latest(): AppRelease? = attempt {
        get("$RELEASES/latest/download/version.json") { adapter.fromJson(it.source()) }
    }?.takeIf { VERSION.matches(it.versionName) }

    private suspend fun fetch(release: AppRelease): File {
        val file = File(folder, "Wawasan-Order-${release.versionName}.apk")
        return get("$RELEASES/download/v${release.versionName}/Wawasan-Order.apk") { body ->
            folder.deleteRecursively()
            folder.mkdirs()
            val digest = MessageDigest.getInstance("SHA-256")
            val part = File(folder, "part")
            part.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                val source = body.byteStream()
                var done = 0L
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    done += count
                    if (done > release.size) throw IOException("Longer than announced")
                    out.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                    _state.update { if (it.progress == null) it else it.copy(progress = done.toFloat() / release.size) }
                }
            }
            val sum = digest.digest().joinToString("") { "%02x".format(it) }
            if (!sum.equals(release.sha256, ignoreCase = true) || !part.renameTo(file)) throw IOException("Broken download")
            file
        }
    }

    private suspend fun <T> get(url: String, read: (ResponseBody) -> T): T = runInterruptible(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).execute().use {
            if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
            read(it.body ?: throw IOException("Empty"))
        }
    }

    private suspend fun <T> attempt(task: suspend () -> T): T? = try {
        task()
    } catch (_: Exception) {
        // A stopped download must not report back over what came after it.
        currentCoroutineContext().ensureActive()
        null
    }

    companion object {
        /** Also in `file_paths.xml`, which lets the installer read it. */
        const val FOLDER = "updates"
        private const val RELEASES = "https://github.com/Nohkeyra/Wawasan-order/releases"
        private const val PUT_OFF = "update_put_off"
        private const val PAUSE_MS = 6 * 60 * 60 * 1000L
        private val VERSION = Regex("""\d+(\.\d+)+""")
    }
}
