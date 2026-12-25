package com.example.feature.delivery

import com.example.data.repository.MapPoint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** A place with a name on the map: a hall, an office, a school. */
data class NamedPlace(val name: String, val point: MapPoint)

/** A [NamedPlace] of the list, and how far it is from the person, if that is known. */
data class NearbyPlace(val place: NamedPlace, val meters: Int?)

/** One piece of a building as the map draws it, such as a hall, a dome or a tower: its outline, then its holes; metres above ground. */
data class BuildingPart(val rings: List<List<MapPoint>>, val base: Double, val top: Double) {
    val outline get() = rings.first()
}

/** A whole building. A large one is drawn in many parts. */
data class Building(val parts: List<BuildingPart>)

/** How the map is looked at. [width] and [height] are those of the map on the screen, in dp. */
data class MapView3d(val zoom: Double, val tilt: Double, val bearing: Double, val width: Double, val height: Double)

object MapPlaces {
    /** Kinds of places on the map where people come together and food is brought. A stop, a shop or a signboard is not one. */
    val venues = listOf(
        "town_hall", "office", "place_of_worship", "school", "college", "library", "hospital", "fire_station", "police",
        "lodging", "sports_centre", "stadium", "pitch", "park", "museum", "art_gallery", "theatre", "cinema", "castle",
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

    fun Building.contains(point: MapPoint) = parts.any { it.outline.surrounds(point) }

    private fun List<MapPoint>.surrounds(point: MapPoint): Boolean {
        var isInside = false
        var before = lastOrNull() ?: return false
        for (corner in this) {
            val crosses = (corner.latitude > point.latitude) != (before.latitude > point.latitude)
            if (crosses) {
                val part = (point.latitude - corner.latitude) / (before.latitude - corner.latitude)
                if (point.longitude < corner.longitude + part * (before.longitude - corner.longitude)) isInside = !isInside
            }
            before = corner
        }
        return isInside
    }

    /**
     * The whole building at [point]. The map does not say which parts belong together, but they stand in or on one another,
     * while neighbours only share a wall. A slender tower a few steps away, such as a minaret, belongs to it as well.
     */
    fun buildingAt(point: MapPoint, parts: List<BuildingPart>): Building? {
        val near = parts.filter { part -> part.outline.any { meters(point, it) <= LARGEST_BUILDING_METERS } }
        val shapes = near.map { Shape(it) }
        val (found, others) = shapes.partition { it.part.outline.surrounds(point) }
        if (found.isEmpty()) return null
        val whole = found.toMutableList()
        val left = others.toMutableList()
        var next = 0
        while (next < whole.size) {
            val one = whole[next++]
            val joined = left.filter { it.standsIn(one) || (it.isTower && it.metersTo(one) <= TOWER_AWAY_METERS) }
            left.removeAll(joined.toSet())
            whole += joined
        }
        return Building(whole.map { it.part })
    }

    /** A part with its corners drawn in a little, so that a shared wall does not count as standing in one another. */
    private class Shape(val part: BuildingPart) {
        private val south = part.outline.minOf { it.latitude }
        private val north = part.outline.maxOf { it.latitude }
        private val west = part.outline.minOf { it.longitude }
        private val east = part.outline.maxOf { it.longitude }
        private val corners by lazy {
            val middle = part.outline.middle()
            part.outline.map { it.moved(middle, -min(WALL_METERS, meters(middle, it) * 0.4)) }
        }

        val isTower by lazy {
            val width = meters(MapPoint(south, west), MapPoint(north, east))
            width <= TOWER_METERS && part.top >= width * 3
        }

        fun metersTo(other: Shape): Double = part.outline.minOf { corner ->
            other.part.outline.zipWithNext().minOfOrNull { (from, to) -> metersToWall(corner, from, to) } ?: Double.MAX_VALUE
        }

        private fun metersToWall(point: MapPoint, from: MapPoint, to: MapPoint): Double {
            val narrow = cos(Math.toRadians(point.latitude))
            val (x, y) = (to.longitude - from.longitude) * narrow to to.latitude - from.latitude
            val (px, py) = (point.longitude - from.longitude) * narrow to point.latitude - from.latitude
            val length = x * x + y * y
            val part = if (length == 0.0) 0.0 else ((px * x + py * y) / length).coerceIn(0.0, 1.0)
            return hypot(px - part * x, py - part * y) * METERS_IN_DEGREE
        }

        fun standsIn(other: Shape): Boolean =
            south <= other.north && other.south <= north && west <= other.east && other.west <= east &&
                (corners.any { other.part.outline.surrounds(it) } || other.corners.any { part.outline.surrounds(it) })
    }

    fun List<MapPoint>.middle() = MapPoint(sumOf { it.latitude } / size, sumOf { it.longitude } / size)

    /** This point [meters] further from [middle], or nearer when negative. */
    fun MapPoint.moved(middle: MapPoint, meters: Double): MapPoint {
        val far = meters(middle, this)
        if (far == 0.0) return this
        val scale = (far + meters) / far
        return MapPoint(
            middle.latitude + (latitude - middle.latitude) * scale,
            middle.longitude + (longitude - middle.longitude) * scale,
        )
    }

    /** How far the highest roof reaches above [point] on the screen, in dp, when the point is in the middle of the map. */
    fun roofAbove(point: MapPoint, building: Building, view: MapView3d): Double = reach(point, building, view).second

    /** How far the building reaches to the farther side and up, in dp. */
    private fun reach(point: MapPoint, building: Building, view: MapView3d): Pair<Double, Double> {
        val metersInDp = EARTH_METERS * cos(Math.toRadians(point.latitude)) / (TILE_DP * 2.0.pow(view.zoom))
        val eye = view.height * EYE_DISTANCE
        val (tilt, bearing) = Math.toRadians(view.tilt) to Math.toRadians(view.bearing)
        var side = 0.0
        var above = Double.NEGATIVE_INFINITY
        for (part in building.parts) for (corner in part.outline) {
            val north = (corner.latitude - point.latitude) * METERS_IN_DEGREE / metersInDp
            val east = (corner.longitude - point.longitude) * METERS_IN_DEGREE * cos(Math.toRadians(point.latitude)) / metersInDp
            val away = north * cos(bearing) + east * sin(bearing)
            val right = east * cos(bearing) - north * sin(bearing)
            val up = part.top / metersInDp
            // What is high is nearer to the eye, and so looks larger.
            val larger = eye / max(eye + away * sin(tilt) - up * cos(tilt), eye * 0.1)
            side = max(side, abs(right) * larger)
            above = max(above, (away * cos(tilt) + up * sin(tilt)) * larger)
        }
        return side to above
    }

    /** The zoom, no nearer than now, at which the building is seen from side to side and its roof stays within [space] dp above [point]. */
    fun zoomFor(point: MapPoint, building: Building, view: MapView3d, space: Double): Double =
        generateSequence(view.zoom) { it - 0.1 }
            .takeWhile { it > view.zoom - MOST_BACK }
            .firstOrNull { zoom ->
                val (side, above) = reach(point, building, view.copy(zoom = zoom))
                side <= view.width / 2 - EDGE_DP && above <= space
            }
            ?: (view.zoom - MOST_BACK)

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
    private const val EARTH_METERS = 40_075_016.0
    private const val TILE_DP = 512.0

    /** The eye of the map library is one and a half times the height of the map away. */
    private const val EYE_DISTANCE = 1.5
    private const val LARGEST_BUILDING_METERS = 250.0
    private const val WALL_METERS = 1.5

    /** From corner to corner. */
    private const val TOWER_METERS = 20.0
    private const val TOWER_AWAY_METERS = 10.0
    private const val MOST_BACK = 2.0
    private const val EDGE_DP = 8.0
    private const val MOST_NEARBY = 5
    private const val NEAR_METERS = 1500.0
    private const val STEPS_AWAY_METERS = 25.0
}
