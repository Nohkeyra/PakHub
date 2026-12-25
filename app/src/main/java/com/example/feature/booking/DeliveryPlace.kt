package com.example.feature.booking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BusyMark
import com.example.core.designsystem.Button
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.FadingScroll
import com.example.core.designsystem.WawasanSearch
import com.example.core.designsystem.flushStart
import com.example.data.repository.MapPoint
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingField
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.BookingPolicy
import com.example.domain.model.PickedPlace
import com.example.domain.model.SavedLocation
import com.example.feature.delivery.MapPlaces
import com.example.feature.delivery.PlacePickerDialog
import com.example.feature.delivery.PlaceThumbnail
import com.example.feature.profile.SavedLocationActions
import com.example.feature.profile.SavedLocationDialog
import com.example.ui.PlaceActions
import com.example.ui.PlaceSearch
import com.example.ui.theme.WawasanTheme

private enum class Choosing { NOTHING, SHEET, MAP }

/** Where the food goes. Not asked of a customer who collects it. */
@Composable
internal fun DeliveryPlace(
    draft: BookingDraft,
    issue: BookingIssue?,
    search: PlaceSearch,
    onEdit: ((BookingDraft) -> BookingDraft) -> Unit,
    places: PlaceActions,
    savedLocations: SavedLocationActions?,
) {
    var choosing by rememberSaveable { mutableStateOf(Choosing.NOTHING) }
    val saved = savedLocations?.locations.orEmpty()
    PlaceField(draft, issue, onOpen = { choosing = Choosing.SHEET }, onOpenMap = { choosing = Choosing.MAP })
    when (choosing) {
        Choosing.NOTHING -> Unit
        Choosing.SHEET -> PlaceSheet(
            start = draft.location.takeIf { draft.latitude == null }.orEmpty(),
            search, saved, places,
            onMap = { choosing = Choosing.MAP },
            onDismiss = {
                if (choosing == Choosing.SHEET) choosing = Choosing.NOTHING
                places.searchLocation("")
            },
        )
        Choosing.MAP -> PlacePickerDialog(
            start = draft.pinned(),
            addressAt = places::addressAt,
            onPick = { choosing = Choosing.NOTHING; places.pickOnMap(it) },
            onSearch = { choosing = Choosing.SHEET },
            onDismiss = { choosing = Choosing.NOTHING },
        )
    }
    BookingTextField(
        value = draft.locationDetails,
        onValueChange = { text -> onEdit { it.copy(locationDetails = text) } },
        label = stringResource(R.string.booking_location_details),
        placeholder = stringResource(R.string.booking_location_details_hint),
        maxLength = BookingPolicy.MAX_LOCATION_DETAILS,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    )
    if (savedLocations != null && draft.location.isNotBlank() && saved.none { it.address == draft.location.trim() }) {
        var isSaving by rememberSaveable { mutableStateOf(false) }
        TextButton(modifier = Modifier.flushStart().testTag("location_save_this"), onClick = { isSaving = true }) {
            Text(stringResource(R.string.location_save_this))
        }
        if (isSaving) {
            val location = remember {
                SavedLocation(label = "", address = draft.location.trim(), details = draft.locationDetails.trim())
            }
            SavedLocationDialog(location, savedLocations, onDismiss = { isSaving = false })
        }
    }
}

private fun BookingDraft.pinned(): PickedPlace? {
    val point = MapPoint(latitude ?: return null, longitude ?: return null)
    val address = location.trim().ifEmpty { null }
    return PickedPlace(point, address?.let(MapPlaces::shortName), address)
}

/** The place in words. Under it a map to press, which shrinks beside the words once a place has a pin. */
@Composable
private fun PlaceField(draft: BookingDraft, issue: BookingIssue?, onOpen: () -> Unit, onOpenMap: () -> Unit) {
    val pin = draft.latitude?.let { latitude -> draft.longitude?.let { MapPoint(latitude, it) } }
    Column(Modifier.showsProblemOf(BookingField.LOCATION), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = WawasanTheme.colors.surfaceElevated,
            border = if (issue != null) BorderStroke(2.dp, MaterialTheme.colorScheme.error) else null,
        ) {
            Column {
                Row(Modifier.height(IntrinsicSize.Min)) {
                    Column(
                        Modifier
                            .weight(1f)
                            .clickable(role = Role.Button, onClick = onOpen)
                            .testTag("booking_location")
                            .heightIn(min = if (pin == null) 56.dp else 72.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val label = stringResource(R.string.booking_location)
                        if (draft.location.isBlank()) {
                            Text(label, style = MaterialTheme.typography.bodyLarge, color = WawasanTheme.colors.textMuted)
                        } else {
                            Text(label, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
                            Text(draft.location, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (pin != null) {
                        val change = stringResource(R.string.place_change_on_map)
                        PlaceThumbnail(
                            pin,
                            Modifier
                                .width(80.dp)
                                .fillMaxHeight()
                                .clickable(role = Role.Button, onClick = onOpenMap)
                                .semantics { contentDescription = change }
                                .testTag("map_change"),
                        )
                    }
                }
                if (pin == null) MapStrip(onOpenMap)
            }
        }
        if (issue != null) IssueText(issue)
    }
}

/** Looks like what it opens, so that nobody has to look for a button. */
@Composable
private fun MapStrip(onOpen: () -> Unit) {
    val colors = WawasanTheme.colors
    Box(
        Modifier.fillMaxWidth().heightIn(min = 104.dp).height(IntrinsicSize.Min).clickable(role = Role.Button, onClick = onOpen).testTag("map_pick"),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(if (colors.isDark) R.drawable.map_strip_dark else R.drawable.map_strip_light),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
        )
        Row(
            Modifier
                .padding(vertical = 28.dp, horizontal = 16.dp)
                .background(colors.accentFill, MaterialTheme.shapes.extraLarge)
                .heightIn(min = 48.dp)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Place, contentDescription = null, tint = colors.onAccentFill, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.map_pick), style = MaterialTheme.typography.labelLarge, color = colors.onAccentFill)
        }
        Text(
            stringResource(R.string.map_credit_short),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                .padding(horizontal = 8.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaceSheet(
    start: String,
    search: PlaceSearch,
    saved: List<SavedLocation>,
    places: PlaceActions,
    onMap: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        PlaceChoices(start, search, saved, places, onMap = { onMap(); places.searchLocation("") }, onDone = onDismiss, Modifier.imePadding())
    }
}

/** What the sheet holds, which tests press without the sheet around it. */
@Composable
internal fun PlaceChoices(
    start: String,
    search: PlaceSearch,
    saved: List<SavedLocation>,
    places: PlaceActions,
    onMap: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var typed by rememberSaveable { mutableStateOf(start) }
    val words = typed.trim()
    Column(modifier.fillMaxWidth()) {
        FadingScroll(Modifier.weight(1f, fill = false), MaterialTheme.colorScheme.background) {
            Text(
                stringResource(R.string.place_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            WawasanSearch(
                typed, { typed = it.take(MAX_LOCATION); places.searchLocation(typed) },
                stringResource(R.string.place_search_hint), Modifier.testTag("place_search"),
            )
            if (words.isNotEmpty()) {
                if (search.isBusy) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { BusyMark(stringResource(R.string.map_search)) }
                SuggestionList(
                    items = search.found.map { it.title.ifBlank { it.displayName } to it.subtitle },
                    onPick = { places.pickLocation(search.found[it]); onDone() },
                )
                if (search.isFailed) ErrorNotice(stringResource(R.string.place_search_failed), onRetry = { places.searchLocation(typed) })
                // Whatever the search says, the customer's own words are good enough.
                PlaceRow(stringResource(R.string.place_use_typed, words), "", "place_typed") { places.typeLocation(words); onDone() }
            } else if (saved.isNotEmpty()) {
                Text(
                    stringResource(R.string.location_saved_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = WawasanTheme.colors.textMuted,
                    modifier = Modifier.semantics { heading() },
                )
                saved.forEach { location ->
                    PlaceRow(location.label, location.address.takeIf { it != location.label }.orEmpty(), "saved_location_${location.id}") {
                        places.pickSavedLocation(location)
                        onDone()
                    }
                }
            }
        }
        Button(
            onClick = onMap,
            modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp, top = 8.dp).fillMaxWidth().heightIn(min = 56.dp).testTag("place_map"),
        ) {
            Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
            Text(stringResource(R.string.map_pick))
        }
    }
}

@Composable
private fun PlaceRow(title: String, detail: String, tag: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = WawasanTheme.colors.textMuted)
        }
    }
}

private const val MAX_LOCATION = 500
