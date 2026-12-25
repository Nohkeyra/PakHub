package com.example.delivery

import com.example.data.repository.MapPoint
import com.example.domain.model.PickedPlace
import com.example.feature.delivery.Building
import com.example.feature.delivery.BuildingPart
import com.example.feature.delivery.MapView3d
import com.example.feature.delivery.MapPlaces
import com.example.feature.delivery.NamedPlace
import com.example.feature.delivery.PlaceChooser
import com.example.feature.delivery.PlaceMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The choice of a place, also without network, with late answers and with another press in between. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class) // for org.json
class PlaceChooserTest {
    private val hall = NamedPlace("Dewan Seri", MapPoint(2.9200, 101.6800))
    private val office = NamedPlace("Pejabat Tanah", MapPoint(2.9210, 101.6800))
    private val far = MapPoint(2.95, 101.70)

    private inner class FakeMap(override var middle: MapPoint? = MapPoint(2.9205, 101.6800)) : PlaceMap {
        var arrived: List<NamedPlace>? = listOf(office, hall)
        var building: Building? = null
        val lit = mutableListOf<Building?>()
        override fun places() = arrived
        override fun buildingAt(point: MapPoint) = building
        override fun light(building: Building?) { lit += building }
        override fun moveTo(point: MapPoint) { middle = point }
        val fitted = mutableListOf<MapPoint>()
        override fun fit(point: MapPoint, building: Building) { fitted += point }
    }

    private fun TestScope.chooser(map: PlaceMap, start: PickedPlace? = null, answer: suspend () -> String? = { null }) =
        PlaceChooser(map, this, { _, _ -> answer() }, start)

    @Test fun `nothing is chosen until the person does it`() = runTest {
        val choice = chooser(FakeMap())
        choice.settled(isWhole = true)
        assertEquals(2, choice.nearby!!.size)
        assertNull(choice.picked)
        assertFalse(choice.hasSign)
        assertFalse(choice.isNearPerson)
        assertNull(choice.nearby!!.first().meters)
    }

    @Test fun `the list waits for the whole map and stays when a row is pressed`() = runTest {
        val map = FakeMap().apply { arrived = null }
        val choice = chooser(map) { "Dewan Seri, Presint 3, Putrajaya" }
        choice.settled(isWhole = true)
        assertNull(choice.nearby)
        map.arrived = listOf(hall, office)
        choice.settled(isWhole = false)
        assertNull(choice.nearby)
        choice.settled(isWhole = true)
        val list = choice.nearby
        choice.choose(office)
        choice.settled(isWhole = true)
        assertEquals(list, choice.nearby)
        choice.choose(hall)
        choice.settled(isWhole = true)
        advanceUntilIdle()
        assertEquals("Dewan Seri, Presint 3, Putrajaya", choice.picked!!.text)
        assertEquals(hall.point, choice.picked!!.point)
    }

    @Test fun `a finger takes over and nothing can be sent while the map moves`() = runTest {
        val map = FakeMap()
        val choice = chooser(map) { "24, Jalan P9, Putrajaya" }
        choice.choose(hall)
        choice.dragged()
        assertFalse(choice.isList)
        assertNull(choice.picked)
        map.middle = far
        map.arrived = emptyList()
        choice.settled(isWhole = false)
        assertTrue(choice.isNaming)
        advanceUntilIdle()
        assertEquals(far, choice.picked!!.point)
        assertEquals("24, Jalan P9", choice.name)
        assertEquals("24, Jalan P9, Putrajaya", choice.picked!!.text)
    }

    @Test fun `a late answer about the place before does not name the new one`() = runTest {
        val map = FakeMap(far).apply { arrived = emptyList() }
        val answers = ArrayDeque(listOf(CompletableDeferred<String?>(), CompletableDeferred<String?>("Jalan Baharu, Putrajaya")))
        val first = answers.first()
        val choice = chooser(map) { answers.removeFirst().await() }
        choice.dragged()
        choice.settled(isWhole = true)
        advanceTimeBy(1_500)
        choice.dragged()
        map.middle = hall.point
        choice.settled(isWhole = true)
        first.complete("Jalan Lama, Putrajaya")
        advanceUntilIdle()
        assertEquals("Jalan Baharu, Putrajaya", choice.picked!!.text)
    }

    @Test fun `a server that stays silent leaves the name to the person`() = runTest {
        val map = FakeMap(far).apply { arrived = emptyList() }
        val choice = chooser(map) { awaitCancellation() }
        choice.dragged()
        choice.settled(isWhole = true)
        advanceTimeBy(9_100)
        assertFalse(choice.isNaming)
        assertNull(choice.picked!!.text)
        choice.rename("  Rumah Pak Ali ")
        assertEquals(PickedPlace(far, "Rumah Pak Ali", null), choice.picked)
        coroutineContext[kotlinx.coroutines.Job]!!.children.forEach { it.cancel() }
    }

    @Test fun `a new name keeps the pin and is not replaced`() = runTest {
        val map = FakeMap()
        val choice = chooser(map) { "Dewan Seri, Presint 3" }
        choice.choose(hall)
        choice.settled(isWhole = true)
        advanceUntilIdle()
        choice.rename("Dewan Besar")
        assertEquals(hall.point, choice.point)
        assertEquals("Dewan Besar, Presint 3", choice.picked!!.text)
        choice.dragged()
        choice.settled(isWhole = true)
        advanceUntilIdle()
        assertEquals("Dewan Besar", choice.name)
        choice.choose(office)
        assertEquals("Pejabat Tanah", choice.name)
    }

    @Test fun `a chosen place that is opened again stays exactly where it was`() = runTest {
        val start = PickedPlace(far, "Dewan Lama", "Dewan Lama, Presint 5")
        val map = FakeMap(MapPoint(2.95001, 101.70001))
        val choice = chooser(map, start) { error("the address is known") }
        choice.settled(isWhole = true)
        choice.found(hall.point, isAsked = false)
        advanceUntilIdle()
        assertEquals(start, choice.picked)
    }

    @Test fun `distances are told only from the place of the person`() = runTest {
        val map = FakeMap()
        val choice = chooser(map)
        choice.settled(isWhole = true)
        choice.found(MapPoint(2.9201, 101.6800), isAsked = false)
        assertNull(choice.picked)
        choice.settled(isWhole = true)
        assertTrue(choice.isNearPerson)
        assertEquals(listOf(10, 100), choice.nearby!!.map { it.meters })
        choice.dragged()
        map.middle = MapPoint(2.9300, 101.6800)
        choice.settled(isWhole = true)
        choice.showList()
        assertFalse(choice.isNearPerson)
        assertNull(choice.nearby!!.firstOrNull()?.meters)
        assertNotNull(choice.picked)
        coroutineContext[kotlinx.coroutines.Job]!!.children.forEach { it.cancel() }
    }

    @Test fun `a building names itself after the place inside it`() {
        val square = listOf(MapPoint(0.0, 0.0), MapPoint(0.0, 0.001), MapPoint(0.001, 0.001), MapPoint(0.001, 0.0))
        val house = Building(listOf(BuildingPart(listOf(square), 0.0, 10.0)))
        val inside = NamedPlace("Dalam", MapPoint(0.0009, 0.0009))
        val beside = NamedPlace("Sebelah", MapPoint(0.0001, -0.0001))
        assertTrue(with(MapPlaces) { house.contains(MapPoint(0.0005, 0.0005)) })
        assertFalse(with(MapPlaces) { house.contains(MapPoint(0.0005, 0.0015)) })
        assertEquals("Dalam", MapPlaces.nameAt(MapPoint(0.0001, 0.0001), house, listOf(beside, inside)))
        assertEquals("Sebelah", MapPlaces.nameAt(MapPoint(0.0001, 0.0), null, listOf(beside, inside)))
        assertNull(MapPlaces.nameAt(MapPoint(0.0005, 0.0005), null, listOf(beside, inside)))
    }

    private fun box(west: Int, south: Int, side: Int, base: Double = 0.0, top: Double = 10.0): BuildingPart {
        fun at(x: Int, y: Int) = MapPoint(y / 111_320.0, x / 111_320.0)
        return BuildingPart(listOf(listOf(at(west, south), at(west + side, south), at(west + side, south + side), at(west, south + side), at(west, south))), base, top)
    }

    @Test fun `a building is all of its parts and none of its neighbours`() {
        val hall = box(0, 0, 40)
        val dome = box(10, 10, 10, base = 10.0, top = 25.0)
        val tower = box(35, 35, 10, top = 60.0) // reaches out of the hall
        val terrace = box(40, 0, 30) // shares the wall
        val minaret = box(-14, 10, 6, top = 50.0)
        val hut = box(-14, 30, 6, top = 8.0)
        val found = MapPlaces.buildingAt(MapPoint(5 / 111_320.0, 5 / 111_320.0), listOf(terrace, tower, dome, hall, minaret, hut))!!
        assertEquals(setOf(hall, dome, tower, minaret), found.parts.toSet())
        assertEquals(10.0, found.parts.first { it == dome }.base, 0.0)
        assertNull(MapPlaces.buildingAt(MapPoint(-0.001, 0.0), listOf(hall)))
    }

    @Test fun `all of Masjid Putra is found, across the edge of two map tiles`() {
        val json = org.json.JSONArray(javaClass.getResource("/masjid_putra.json")!!.readText())
        val parts = (0 until json.length()).map(json::getJSONObject).map { part ->
            val rings = part.getJSONArray("rings")
            BuildingPart(
                (0 until rings.length()).map(rings::getJSONArray).map { ring ->
                    (0 until ring.length()).map(ring::getJSONArray).map { MapPoint(it.getDouble(0), it.getDouble(1)) }
                },
                part.getDouble("base"), part.getDouble("top"),
            )
        }
        val point = MapPoint(2.93577, 101.68895)
        val whole = MapPlaces.buildingAt(point, parts)!!
        // The minaret, the dome and the corner domes that hang in the air.
        for (top in listOf(116.0, 65.0, 63.0, 60.0, 35.0, 19.0)) assertEquals("$top", parts.count { it.top == top }, whole.parts.count { it.top == top })
        // On a small map the board still fits over the minaret.
        val view = MapView3d(16.6, 45.0, 0.0, width = 411.0, height = 365.0)
        assertTrue(MapPlaces.roofAbove(point, whole, view) > 95)
        val zoom = MapPlaces.zoomFor(point, whole, view, space = 95.0)
        assertTrue(MapPlaces.roofAbove(point, whole, view.copy(zoom = zoom)) <= 95)
        // The map's own point stands at the west end, so the width asks for a further step back.
        val pin = MapPoint(2.936076, 101.688681)
        fun zoomOn(width: Double) = MapPlaces.zoomFor(pin, MapPlaces.buildingAt(pin, parts)!!, view.copy(width = width), space = 95.0)
        assertTrue(zoomOn(411.0) < zoomOn(2000.0))
        assertTrue(zoomOn(320.0) < zoomOn(411.0))
    }

    @Test fun `the map steps back once for a building, and not while the person moves it`() = runTest {
        val map = FakeMap().apply { building = Building(listOf(box(0, 0, 10))) }
        val choice = chooser(map)
        choice.choose(hall)
        repeat(3) { choice.settled(isWhole = true) }
        assertEquals(listOf(hall.point), map.fitted)
        assertNotNull(choice.building)
        choice.dragged()
        assertNull(choice.building)
        choice.settled(isWhole = true)
        assertEquals(1, map.fitted.size)
        coroutineContext[kotlinx.coroutines.Job]!!.children.forEach { it.cancel() }
    }

    @Test fun `names, numbers and words`() {
        assertEquals("24, Jalan P9", MapPlaces.shortName("24, Jalan P9, Putrajaya"))
        assertEquals("Dewan Seri", MapPlaces.shortName("Dewan Seri, Presint 3"))
        assertEquals("Dewan, Presint 3", PickedPlace(far, "Dewan", "Presint 3").text)
        assertNull(PickedPlace(far, " ", "").text)
        val marks = MapPlaces.spread(List(5) { 10f to 10f }, 20f)
        for (a in marks.indices) for (b in 0 until a) assertTrue(kotlin.math.abs(marks[a].second - marks[b].second) >= 20f)
        val twins = listOf(hall, hall.copy(point = office.point), office)
        assertEquals(listOf("Dewan Seri", "Pejabat Tanah"), MapPlaces.nearest(twins, hall.point, null).map { it.place.name })
    }
}
