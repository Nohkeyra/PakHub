package com.example.feature.delivery

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.example.data.repository.MapPoint
import kotlin.coroutines.resume
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Where this phone is, asked for once. */
object CurrentPlace {
    sealed interface Answer {
        data class Found(val point: MapPoint) : Answer

        /** Location is switched off for the whole phone. */
        data object SwitchedOff : Answer

        /** No satellite and no network said where it is in time. */
        data object NotFound : Answer
    }

    val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    /** Someone may allow only the rough place: the pin then lands near by and is moved by hand. */
    fun isAllowed(context: Context) = permissions.any { isGiven(context, it) }

    /** All that can answer are asked at once; the first exact place wins, or the best one when the time is up. */
    suspend fun find(context: Context): Answer {
        val manager = context.getSystemService(LocationManager::class.java)
        if (!LocationManagerCompat.isLocationEnabled(manager)) return Answer.SwitchedOff
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter {
            it in manager.allProviders && manager.isProviderEnabled(it) &&
                (it != LocationManager.GPS_PROVIDER || isGiven(context, Manifest.permission.ACCESS_FINE_LOCATION))
        }
        if (providers.isEmpty()) return Answer.SwitchedOff
        var best: Location? = null
        withTimeoutOrNull(WAIT_MS) {
            coroutineScope {
                val places = Channel<Location?>(providers.size)
                val asked = providers.map { launch { places.send(ask(context, manager, it)) } }
                repeat(providers.size) {
                    val place = places.receive() ?: return@repeat
                    if (place.accuracy < (best?.accuracy ?: Float.MAX_VALUE)) best = place
                    if (place.accuracy <= EXACT_M) {
                        asked.forEach { it.cancel() }
                        return@coroutineScope
                    }
                }
            }
        }
        return best?.let { Answer.Found(MapPoint(it.latitude, it.longitude)) } ?: Answer.NotFound
    }

    @SuppressLint("MissingPermission")
    private suspend fun ask(context: Context, manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { answer ->
            val stop = CancellationSignal()
            answer.invokeOnCancellation { stop.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(manager, provider, stop, ContextCompat.getMainExecutor(context)) {
                    if (answer.isActive) answer.resume(it)
                }
            } catch (_: SecurityException) {
                // The permission was taken back a moment ago.
                if (answer.isActive) answer.resume(null)
            }
        }

    private fun isGiven(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** As long as the web app waits. */
    private const val WAIT_MS = 10_000L
    private const val EXACT_M = 50f
}
