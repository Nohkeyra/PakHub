package com.example.feature.delivery

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.WawasanApplication
import com.example.data.remote.RiderExtendDto
import com.example.data.remote.RiderFixDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.FailureKind
import com.example.data.repository.asChange
import com.example.core.localization.localized
import com.example.di.AppContainer
import com.example.domain.delivery.Arrival
import com.example.domain.model.OrderRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class RiderShareState(
    val orderId: String? = null,
    val lastSentAt: Long? = null,
    /** When the server ends this session. */
    val endsAt: Long? = null,
    /** Why the last position did not go out; screens show it in plain words. */
    val failure: AdminActionResult.Failure? = null,
    val noGps: Boolean = false,
)

/** Shares this phone's position for one order while a notification is visible. The server stops it after four hours. */
class RiderService : Service(), LocationListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Only the newest position matters; older ones waiting for the network are dropped. */
    private val fixes = Channel<Location>(Channel.CONFLATED)
    private lateinit var container: AppContainer

    /** Texts in the language of the app, not of the phone. */
    private val words: Context
        get() = localized(runBlocking { container.preferencesRepository.preferences.first().language })
    private var orderId = ""
    private var sessionId = ""
    private var sequence = 0L
    private var isStopping = false
    private var sharing: Job? = null
    private var venue: Location? = null
    private var clientTitle = ""
    private var arrival = Arrival()

    /** Asked the server to close the order; the server then ends the session, also when its answer got lost. */
    private var hasAskedDelivered = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        container = (application as WawasanApplication).appContainer
        followEnd()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finish(null)
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_EXTEND) {
            // From a notification that outlived its service.
            if (orderId.isBlank()) stopSelf()
            scope.launch { extend(container, orderId, sessionId)?.let { failure -> mutableState.update { it.copy(failure = failure) } } }
            return START_NOT_STICKY
        }
        val requested = intent?.getStringExtra(EXTRA_ORDER_ID)
        if (requested == null) return START_NOT_STICKY
        // Android stops an app that asks for a foreground service and does not show it, so this comes first.
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
        )
        if (isStopping || requested == orderId) return START_NOT_STICKY
        // Another order takes over; the server closes the session of the one before.
        sharing?.cancel()
        getSystemService(LocationManager::class.java).removeUpdates(this)
        while (fixes.tryReceive().isSuccess) Unit
        sessionId = ""
        orderId = requested
        clientTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        venue = if (intent.hasExtra(EXTRA_LATITUDE) && intent.hasExtra(EXTRA_LONGITUDE)) {
            Location("venue").apply {
                latitude = intent.getDoubleExtra(EXTRA_LATITUDE, 0.0)
                longitude = intent.getDoubleExtra(EXTRA_LONGITUDE, 0.0)
            }
        } else {
            null
        }
        arrival = Arrival()
        hasAskedDelivered = false
        mutableState.value = RiderShareState(orderId = orderId)
        sharing = scope.launch { share() }
        return START_NOT_STICKY
    }

    private suspend fun share() {
        when (val started = container.authedCaller.call { container.operationsApi.startRiderSession(orderId, it) }) {
            is AdminActionResult.Failure -> return finish(started)
            is AdminActionResult.Success -> {
                val session = started.value.session
                    ?: return finish(AdminActionResult.Failure("SESSION", kind = FailureKind.SERVER))
                sessionId = session.id
                sequence = session.lastSequence
                mutableState.update { it.copy(endsAt = millis(session.expiresAt)) }
            }
        }
        if (!listenToGps()) return finish(null, noGps = true)
        for (fix in fixes) {
            sequence += 1
            val body = RiderFixDto(
                sessionId = sessionId,
                sequence = sequence,
                active = true,
                lat = fix.latitude,
                lng = fix.longitude,
                accuracy = fix.accuracy.toDouble(),
                speed = if (fix.hasSpeed()) (fix.speed * 3.6).coerceIn(0.0, 300.0) else 0.0,
                heading = if (fix.hasBearing()) ((fix.bearing + 360) % 360).toDouble() else 0.0,
                capturedAt = isoFormat().format(Date(fix.time)),
            )
            when (val sent = container.authedCaller.call { container.operationsApi.sendRiderLocation(orderId, body, it) }) {
                is AdminActionResult.Success -> mutableState.update {
                    it.copy(lastSentAt = System.currentTimeMillis(), failure = null)
                }
                is AdminActionResult.Failure -> {
                    // After a lost answer to "delivered" the order itself shows how it ended.
                    if (sent.message in ENDED_CODES) return finish(sent.takeUnless { hasAskedDelivered }, isEnded = true)
                    // A lost connection is temporary; the next position is sent as usual.
                    mutableState.update { it.copy(failure = sent) }
                }
            }
            val hasArrived = venue?.let { arrival.isReached(fix.distanceTo(it), fix.accuracy) } == true
            if (hasArrived && AutoDelivered.isOn(this) && markDelivered()) return finish(null, isEnded = true)
        }
    }

    /** False when the server did not confirm it; the next position tries again. */
    private suspend fun markDelivered(): Boolean {
        hasAskedDelivered = true
        return when (val result = container.adminActionRepository.updateDeliveryStage(orderId, "delivered")) {
            is AdminActionResult.Success -> {
                announceDelivered()
                true
            }
            is AdminActionResult.Failure -> {
                mutableState.update { it.copy(failure = result) }
                false
            }
        }
    }

    /** The rider sees which order closed by itself. */
    private fun announceDelivered() = getSystemService(NotificationManager::class.java).notify(
        orderId.hashCode(),
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(words.getString(R.string.tracking_delivered))
            .setContentText(clientTitle)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    orderId.hashCode(),
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra(MainActivity.EXTRA_ORDER_ID, orderId),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .build(),
    )

    /** Keeps the end of the session in the notification right. */
    private fun followEnd() {
        scope.launch {
            state.map { it.endsAt }.distinctUntilChanged().filterNotNull().collect {
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun listenToGps(): Boolean {
        if (!hasLocationPermission(this)) return false
        val manager = getSystemService(LocationManager::class.java)
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { it in manager.allProviders && manager.isProviderEnabled(it) }
        providers.forEach { manager.requestLocationUpdates(it, UPDATE_MS, 0f, this, Looper.getMainLooper()) }
        return providers.isNotEmpty()
    }

    override fun onLocationChanged(location: Location) {
        // The server refuses positions less accurate than 100 m.
        if (location.hasAccuracy() && location.accuracy > 0 && location.accuracy <= MAX_ACCURACY_M) fixes.trySend(location)
    }

    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit

    @Deprecated("Still called before Android 10")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    /** [isEnded] when the server has already closed the session. */
    private fun finish(failure: AdminActionResult.Failure?, noGps: Boolean = false, isEnded: Boolean = false) {
        if (isStopping) return
        isStopping = true
        getSystemService(LocationManager::class.java).removeUpdates(this)
        fixes.close()
        scope.launch {
            withContext(NonCancellable) {
                if (sessionId.isNotBlank() && failure == null && !noGps && !isEnded) {
                    withTimeoutOrNull(STOP_TIMEOUT_MS) {
                        val last = RiderFixDto(sessionId, sequence + 1, active = false)
                        container.authedCaller.call { container.operationsApi.sendRiderLocation(orderId, last, it) }
                    }
                }
                mutableState.value = RiderShareState(failure = failure, noGps = noGps)
                ServiceCompat.stopForeground(this@RiderService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        getSystemService(LocationManager::class.java).removeUpdates(this)
        if (mutableState.value.orderId == orderId) mutableState.value = RiderShareState()
        scope.cancel()
        super.onDestroy()
    }

    private fun notification() = run {
        val words = words
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, words.getString(R.string.rider_channel), NotificationManager.IMPORTANCE_LOW),
            )
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(words.getString(R.string.rider_sharing))
            .setContentText(state.value.endsAt?.let { words.getString(R.string.rider_until, clock(it)) } ?: words.getString(R.string.rider_sharing_body))
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), flags))
            .addAction(0, words.getString(R.string.rider_stop), PendingIntent.getService(this, 2, stopIntent(this), flags))
            .addAction(0, words.getString(R.string.rider_extend), PendingIntent.getService(this, 3, extendIntent(), flags))
            .build()
    }

    private fun extendIntent() = Intent(this, RiderService::class.java).setAction(ACTION_EXTEND)

    companion object {
        private const val CHANNEL = "rider_location"
        private const val NOTIFICATION_ID = 41
        private const val ACTION_STOP = "com.example.STOP_RIDER"
        private const val ACTION_EXTEND = "com.example.EXTEND_RIDER"
        private const val EXTRA_ORDER_ID = "order_id"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_LATITUDE = "latitude"
        private const val EXTRA_LONGITUDE = "longitude"
        private const val UPDATE_MS = 5_000L
        private const val STOP_TIMEOUT_MS = 8_000L
        private const val MAX_ACCURACY_M = 100f
        private val ENDED_CODES = setOf("SESSION_REPLACED", "TRACKING_ENDED", "ORDER_NOT_FOUND", "ORDER_NOT_ELIGIBLE")

        private val mutableState = MutableStateFlow(RiderShareState())
        val state: StateFlow<RiderShareState> = mutableState.asStateFlow()

        fun hasLocationPermission(context: Context): Boolean = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        fun start(context: Context, order: OrderRecord) = ContextCompat.startForegroundService(
            context,
            Intent(context, RiderService::class.java)
                .putExtra(EXTRA_ORDER_ID, order.id)
                .putExtra(EXTRA_TITLE, order.displayClientTitle)
                .apply {
                    if (order.latitude != null && order.longitude != null) {
                        putExtra(EXTRA_LATITUDE, order.latitude)
                        putExtra(EXTRA_LONGITUDE, order.longitude)
                    }
                },
        )

        fun stop(context: Context) {
            if (mutableState.value.orderId != null) context.startService(stopIntent(context))
        }

        private fun stopIntent(context: Context) = Intent(context, RiderService::class.java).setAction(ACTION_STOP)

        /** Four more hours from now, also for a session that another phone started. Null on success, otherwise the reason. */
        suspend fun extend(container: AppContainer, orderId: String, sessionId: String): AdminActionResult.Failure? {
            if (sessionId.isBlank()) return null
            val body = RiderExtendDto(sessionId)
            return when (val result = container.authedCaller.call { container.operationsApi.extendRiderSession(orderId, body, it) }) {
                is AdminActionResult.Failure -> result.asChange()
                is AdminActionResult.Success -> {
                    val endsAt = result.value.session?.let { millis(it.expiresAt) }
                    mutableState.update { if (it.orderId == orderId) it.copy(endsAt = endsAt, failure = null) else it }
                    null
                }
            }
        }

        fun millis(iso: String): Long? = try {
            isoFormat().parse(iso)?.time
        } catch (_: ParseException) {
            null
        }

        /** Malaysia time, like every time in the app. */
        fun clock(at: Long): String = SimpleDateFormat("HH:mm", Locale.ROOT)
            .apply { timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur") }.format(Date(at))

        private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }
}
