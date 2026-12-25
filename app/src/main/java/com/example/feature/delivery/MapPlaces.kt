package com.example.feature.delivery

import com.example.data.repository.MapPoint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot

/** A place with a name on the map: a hall, an office, a school. */
data class NamedPlace(val name: String, val point: MapPoint)

/** A [NamedPlace] of the list, and how far it is from the person, if that is known. */
data class NearbyPlace(val place: NamedPlace, val meters: Int?)

/** The outline of one building and its height in metres. */
data class Building(val outline: List<MapPoint>, val height: Double)

object MapPlaces {
    /** Kinds of places on the map where nobody holds an event. */
    val leftOut = listOf(
        "bus", "shop", "grocery", "fast_food", "post", "police", "railway", "atm", "parking", "bank", "cafe",
        "restaurant", "fuel", "toilets", "ice_cream", "alcohol_shop", "clothing_store", "bicycle_parking", "gate",
        "recycling", "waste_basket", "telephone", "drinking_water", "bollard", "lift_gate", "entrance",
    )

    fun meters(from: MapPoint, to: MapPoint): Double =
        hypot(
            (to.longitude - from.longitude) * cos(Math.toRadians(from.latitude)),
            to.latitude - from.latitude,
        ) * METERS_IN_DEGREE

    /** The nearest places to [around]. [person] is where the phone is; without it no distance is said. */
    fun nearest(places: List<NamedPlace>, around: MapPoint, person: MapPoint?): List<NearbyPlace> =
        places.sortedBy { meters(around, it.point) }
            .distinctBy { it.name.lowercase() }
            .filter { meters(around, it.point) <= NEAR_METERS }
            .take(MOST_NEARBY)
            .map { NearbyPlace(it, person?.let { me -> roundTen(meters(me, it.point)) }) }

    /** A map place is one point: it names the building it stands in, or what is a few steps away. */
    fun nameAt(point: MapPoint, building: Building?, places: List<NamedPlace>): String? {
        val inside = building?.let { house -> places.filter { house.contains(it.point) } }.orEmpty()
        return inside.minByOrNull { meters(point, it.point) }?.name
            ?: places.minByOrNull { meters(point, it.point) }?.takeIf { meters(point, it.point) <= STEPS_AWAY_METERS }?.name
    }

    fun Building.contains(point: MapPoint): Boolean {
        var isInside = false
        var before = outline.lastOrNull() ?: return false
        for (corner in outline) {
            val crosses = (corner.latitude > point.latitude) != (before.latitude > point.latitude)
            if (crosses) {
                val part = (point.latitude - corner.latitude) / (before.latitude - corner.latitude)
                if (point.longitude < corner.longitude + part * (before.longitude - corner.longitude)) isInside = !isInside
            }
            before = corner
        }
        return isInside
    }

    /** The first part of an address, with the number of the house if that is all it is: "24, Jalan P9". */
    fun shortName(address: String): String {
        val parts = address.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return if (parts.firstOrNull()?.any { it.isLetter() } == true && parts[0].length > 3) parts[0] else parts.take(2).joinToString(", ")
    }

    /** Moves marks that would cover one another at least [gap] apart, up or down. */
    fun spread(marks: List<Pair<Float, Float>>, gap: Float): List<Pair<Float, Float>> {
        val placed = mutableListOf<Pair<Float, Float>>()
        for ((x, y) in marks) {
            val free = (0..marks.size * 2).asSequence()
                .flatMap { step -> sequenceOf(y + step * gap / 2, y - step * gap / 2) }
                .firstOrNull { at -> placed.none { abs(it.first - x) < gap && abs(it.second - at) < gap } }
            placed += x to (free ?: y)
        }
        return placed
    }

    private fun roundTen(meters: Double) = (Math.round(meters / 10) * 10).toInt()

    private const val METERS_IN_DEGREE = 111_320.0
    private const val MOST_NEARBY = 5
    private const val NEAR_METERS = 1500.0
    private const val STEPS_AWAY_METERS = 25.0
}
