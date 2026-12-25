package com.example.feature.delivery

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.repository.MapPoint
import com.example.domain.model.PickedPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What the choice of a place needs from the map, so that it can be tested without one. */
interface PlaceMap {
    /** The ground in the middle, or null while there is no map. */
    val middle: MapPoint?

    /** Null while nothing of the map has arrived. */
    fun places(): List<NamedPlace>?
    fun buildingAt(point: MapPoint): Building?
    fun light(building: Building?)
    fun moveTo(point: MapPoint)

    /** Steps back until all of a high building is seen under the sign. */
    fun fit(point: MapPoint, building: Building)
}

/**
 * Where the event is. Small, the place comes from the list; large, from the middle of the map.
 * Nothing reaches the form before the person confirms.
 */
@Stable
class PlaceChooser(
    private val map: PlaceMap,
    private val scope: CoroutineScope,
    private val addressAt: suspend (Double, Double) -> String?,
    start: PickedPlace? = null,
    isList: Boolean = true,
    /** The name was typed by the person, so nothing the map says replaces it. */
    isNamed: Boolean = false,
) {
    var isList by mutableStateOf(isList)
        private set

    /** Null until there is a choice, and while the map moves under the sign. */
    var point by mutableStateOf(start?.point)
        private set
    var name by mutableStateOf(start?.name)
        private set
    var isNamed by mutableStateOf(isNamed)
        private set
    var isNaming by mutableStateOf(false)
        private set
    var isMoving by mutableStateOf(false)
        private set

    /** Null while the map is on its way. */
    var nearby by mutableStateOf<List<NearbyPlace>?>(null)
        private set

    /** Where the phone is, once it said so. */
    var person by mutableStateOf<MapPoint?>(null)
        private set

    /** The list is about the surroundings of the person, and not of another place. */
    var isNearPerson by mutableStateOf(false)
        private set

    /** The building the sign stands on. */
    var building by mutableStateOf<Building?>(null)
        private set
    private var fitted: MapPoint? = null

    private var address: String? = start?.address
    private var addressJob: Job? = null
    private var asked: MapPoint? = null

    /** Chosen in the list or before the map opened: its own point and name count, not the middle of the map. */
    private var fromList: NamedPlace? = start?.let { NamedPlace(it.name.orEmpty(), it.point) }

    val hasSign get() = point != null || !isList
    val picked: PickedPlace? get() = point?.takeUnless { isMoving }?.let { PickedPlace(it, name, address) }

    /** The map stands still. [isWhole] once all of it that is seen has arrived. */
    fun settled(isWhole: Boolean) {
        val middle = map.middle ?: return
        isMoving = false
        val places = map.places()
        if (isWhole && nearby == null && places != null) {
            val around = point ?: person ?: middle
            isNearPerson = person?.let { MapPlaces.meters(it, around) < SAME_PLACE_METERS } == true
            nearby = MapPlaces.nearest(places, around, person.takeIf { isNearPerson })
        }
        if (!isList && fromList == null) point = middle
        val here = point ?: return
        val building = map.buildingAt(here)
        light(building)
        if (isWhole && isList && building != null && fitted != here) {
            fitted = here
            map.fit(here, building)
        }
        if (!isNamed && fromList == null && places != null) {
            val found = MapPlaces.nameAt(here, building, places)
            if (found != null) name = found
        }
        findAddress(here)
    }

    /** A finger moves the map: from here on the person places the sign. */
    fun dragged() {
        isList = false
        isMoving = true
        point = null
        forgetPlace()
        light(null)
    }

    fun choose(place: NamedPlace) {
        forgetPlace()
        isNamed = false
        fromList = place
        point = place.point
        name = place.name
        isMoving = false
        light(null)
        map.moveTo(place.point)
    }

    /** [isAsked] when the person pressed the button: then this is also the choice. */
    fun found(here: MapPoint, isAsked: Boolean) {
        person = here
        if (!isAsked && point != null) return
        nearby = null
        if (isAsked) {
            forgetPlace()
            isNamed = false
            name = null
            point = here
            light(null)
        }
        map.moveTo(here)
    }

    /** Renames the place. The pin stays. */
    fun rename(text: String) {
        val typed = text.trim()
        if (typed.isEmpty()) return
        // The address began with the old name: the new one takes its place.
        val old = name
        if (old != null && address?.startsWith(old, ignoreCase = true) == true) address = address?.drop(old.length)?.trimStart(',', ' ')
        name = typed
        isNamed = true
        isNaming = false
    }

    fun showList() {
        isList = true
        nearby = null
        settled(isWhole = true)
    }

    private fun light(building: Building?) {
        this.building = building
        map.light(building)
    }

    private fun forgetPlace() {
        fitted = null
        fromList = null
        address = null
        asked = null
        addressJob?.cancel()
        isNaming = false
        if (!isNamed) name = null
    }

    /** The server answers few of these a minute, so only a place where the map stays is asked for. */
    private fun findAddress(here: MapPoint) {
        if (asked == here || address != null) return
        asked = here
        isNaming = name == null
        addressJob?.cancel()
        addressJob = scope.launch {
            delay(STAY_MS)
            val found = withTimeoutOrNull(ANSWER_MS) { addressAt(here.latitude, here.longitude) }
            // Asked again when the map settles here once more, such as when the network is back.
            if (found == null) asked = null
            address = found
            if (name == null && found != null) name = MapPlaces.shortName(found)
            isNaming = false
        }
    }

    private companion object {
        const val STAY_MS = 1_000L
        const val ANSWER_MS = 8_000L
        const val SAME_PLACE_METERS = 100.0
    }
}
