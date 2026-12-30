package com.example.data.repository

import com.example.data.remote.WawasanApiService
import com.squareup.moshi.JsonClass
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException

data class MapPoint(val latitude: Double, val longitude: Double)

/** [seconds] is the time on an empty road; null when the route service does not say. */
data class Road(val points: List<MapPoint>, val seconds: Double?, val isFromOpenRouteService: Boolean = false) {
    /** What to tell a customer: with room for traffic, in whole minutes. */
    val minutes: Int? get() = seconds?.let { ceil(it * TRAFFIC / 60).toInt().coerceAtLeast(1) }

    private companion object {
        const val TRAFFIC = 1.3
    }
}

/** What the map of a delivery needs besides the rider: where the event is, and the road to it. */
class RouteRepository(private val api: WawasanApiService) {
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

    /** The road from [from] to [to] and the time it takes, or null when the server has no answer. It is asked there, as in Pu. */
    suspend fun road(from: MapPoint, to: MapPoint): Road? = quietly {
        val body = api.route("${from.latitude},${from.longitude}", "${to.latitude},${to.longitude}").body()
        val route = body?.routes?.firstOrNull()
        route?.geometry?.coordinates
            ?.mapNotNull { if (it.size >= 2) point(it[1], it[0]) else null }
            ?.takeIf { it.size > 1 }
            ?.let { Road(it, route.duration, body?.provider == "openrouteservice") }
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
        val COORDINATES = Regex("""(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)""")
    }
}

@JsonClass(generateAdapter = true)
data class RouteResponseDto(val routes: List<RouteDto> = emptyList(), val provider: String? = null)

@JsonClass(generateAdapter = true)
data class RouteDto(val geometry: RouteGeometryDto? = null, val duration: Double? = null)

/** Each point is longitude, then latitude. */
@JsonClass(generateAdapter = true)
data class RouteGeometryDto(val coordinates: List<List<Double>> = emptyList())
