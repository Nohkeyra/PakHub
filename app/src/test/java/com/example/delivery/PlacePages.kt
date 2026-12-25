package com.example.delivery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.data.remote.LocationSuggestionDto
import com.example.data.repository.MapPoint
import com.example.domain.model.PickedPlace
import com.example.domain.model.SavedLocation
import com.example.feature.booking.PlaceChoices
import com.example.feature.delivery.Building
import com.example.feature.delivery.Here
import com.example.feature.delivery.HereProblem
import com.example.feature.delivery.MapColors
import com.example.feature.delivery.NamedPlace
import com.example.feature.delivery.PlaceChooser
import com.example.feature.delivery.PlaceMap
import com.example.feature.delivery.PlacePickerPage
import com.example.ui.PlaceActions
import com.example.ui.PlaceSearch
import com.example.ui.theme.WawasanTheme

/** The pages of the place without the network: plain ground where the map would be. */
object PlacePages {
    private val hall = NamedPlace("Dewan Persidangan Perbadanan Putrajaya", MapPoint(2.9170, 101.6838))
    private val places = listOf(
        hall,
        NamedPlace("Kementerian Tenaga dan Sumber Asli", MapPoint(2.9158, 101.6846)),
        NamedPlace("Mahkamah Syariah Putrajaya", MapPoint(2.9176, 101.6854)),
        NamedPlace("Istana Kehakiman", MapPoint(2.91765, 101.68545)),
        NamedPlace("Amanah Saham", MapPoint(2.9180, 101.6830)),
    )
    private val phone = MapPoint(2.9166, 101.6842)

    private class StillMap(private val at: MapPoint) : PlaceMap {
        override val middle: MapPoint? get() = at
        override fun places() = places
        override fun buildingAt(point: MapPoint): Building? = null
        override fun light(building: Building?) = Unit
        override fun moveTo(point: MapPoint) = Unit
        override fun fit(point: MapPoint, building: Building) = Unit
    }

    @Composable
    internal fun Page(problem: HereProblem? = null, onConfirm: (PickedPlace) -> Unit = {}, calls: MutableList<String> = mutableListOf(), prepare: PlaceChooser.() -> Unit) {
        val scope = rememberCoroutineScope()
        val chooser = remember { PlaceChooser(StillMap(hall.point), scope, { _, _ -> null }).apply(prepare) }
        val density = LocalDensity.current
        val ground = if (WawasanTheme.colors.isDark) MapColors.DARK.ground else MapColors.LIGHT.ground
        PlacePickerPage(
            chooser, isReady = true, Here(LocalContext.current, { calls += "here" }, isBusy = false, problem),
            onScreen = {
                val (east, north) = (it.longitude - hall.point.longitude) to (it.latitude - hall.point.latitude)
                with(density) { Offset((206 + east * 110_000).toFloat().dp.toPx(), (180 - north * 110_000).toFloat().dp.toPx()) }
            },
            roofAbove = { _, _ -> null },
            onRetry = { calls += "retry" }, onConfirm = { chooser.picked?.let(onConfirm) }, onSearch = { calls += "search" }, onClose = { calls += "close" },
        ) { modifier -> Box(modifier.background(ground)) }
    }

    @Composable
    fun List() = Page {
        found(phone, isAsked = false)
        settled(isWhole = true)
        choose(hall)
        rename(hall.name)
    }

    @Composable
    fun Large() = Page {
        dragged()
        rename(hall.name)
        settled(isWhole = true)
    }

    @Composable
    fun Sheet(typed: String = "") = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val found = LocationSuggestionDto(title = "Dewan Seri Selasih", subtitle = "Presint 16, Putrajaya", displayName = "Dewan Seri Selasih, Presint 16", lat = 2.9, lng = 101.6)
        PlaceChoices(
            typed, if (typed.isEmpty()) PlaceSearch() else PlaceSearch(listOf(found)),
            listOf(SavedLocation("1", "Pejabat, tingkat 5", "Menara Contoh, Presint 2"), SavedLocation("2", "Dewan Seri Selasih", "Presint 16, Putrajaya")),
            Nothing, onMap = {}, onDone = {},
        )
    }

    private object Nothing : PlaceActions {
        override fun searchLocation(text: String) = Unit
        override fun pickLocation(suggestion: LocationSuggestionDto) = Unit
        override fun pickSavedLocation(location: SavedLocation) = Unit
        override fun typeLocation(text: String) = Unit
        override fun pickOnMap(place: PickedPlace) = Unit
        override suspend fun addressAt(latitude: Double, longitude: Double): String? = null
    }
}
