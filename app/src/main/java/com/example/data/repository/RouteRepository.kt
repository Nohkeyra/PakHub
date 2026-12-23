package com.example.data.repository

import com.example.data.remote.WawasanApiService
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request

data class MapPoint(val latitude: Double, val longitude: Double)

/** What the map of a delivery needs besides the rider: where the event is, and the road to it. */
class RouteRepository(private val api: WawasanApiService, client: OkHttpClient, moshi: Moshi) {
    // Without the interceptors of our own server: the sign-in token must never reach the route service.
    private val client = client.newBuilder().apply { interceptors().clear() }.build()
    private val adapter = moshi.adapter(RouteResponseDto::class.java)
    private val found = HashMap<String, MapPoint>()

    /** An order without a point on the map is looked up by its address, as in Pu. */
    suspend fun find(address: String): MapPoint? {
        val text = address.trim()
        if (text.isEmpty()) return null
        COORDINATES.matchEntire(text)?.let { match ->
            return point(match.groupValues[1].toDouble(), match.groupValues[2].toDouble())
        }
        found[text]?.let { return it }
        return quietly { api.searchLocations(text).body()?.suggestions?.firstOrNull() }
            ?.let { point(it.lat, it.lng) }
            ?.also { found[text] = it }
    }

    /** The road from [from] to [to], or null when the route service has no answer. */
    suspend fun road(from: MapPoint, to: MapPoint): List<MapPoint>? = quietly {
        val url = "$ROUTES/${from.longitude},${from.latitude};${to.longitude},${to.latitude}?overview=full&geometries=geojson"
        val body = runInterruptible(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).build()).execute().use { if (it.isSuccessful) it.body?.string() else null }
        }
        body?.let(adapter::fromJson)?.routes?.firstOrNull()?.geometry?.coordinates
            ?.mapNotNull { if (it.size >= 2) point(it[1], it[0]) else null }
            ?.takeIf { it.size > 1 }
    }

    private fun point(latitude: Double, longitude: Double) =
        MapPoint(latitude, longitude).takeIf { latitude in -90.0..90.0 && longitude in -180.0..180.0 }

    private inline fun <T> quietly(task: () -> T): T? = try {
        task()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val ROUTES = "https://router.project-osrm.org/route/v1/driving"
        val COORDINATES = Regex("""(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)""")
    }
}

@JsonClass(generateAdapter = true)
data class RouteResponseDto(val routes: List<RouteDto> = emptyList())

@JsonClass(generateAdapter = true)
data class RouteDto(val geometry: RouteGeometryDto? = null)

/** Each point is longitude, then latitude. */
@JsonClass(generateAdapter = true)
data class RouteGeometryDto(val coordinates: List<List<Double>> = emptyList())
