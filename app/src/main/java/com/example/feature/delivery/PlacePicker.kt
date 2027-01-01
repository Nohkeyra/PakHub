package com.example.feature.delivery

import android.content.Context
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import android.view.WindowManager
import com.example.R
import com.example.core.designsystem.BusyMark
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.RoundIconButton
import com.example.core.designsystem.WawasanField
import com.example.core.permissions.PermissionNotice
import com.example.core.permissions.PermissionSettings
import com.example.data.repository.MapPoint
import com.example.domain.model.PickedPlace
import com.example.feature.more.BusyButton
import com.example.ui.theme.WawasanTheme
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.MultiPolygon
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

/** The map of the library behind the few questions the choice asks. */
private class LivePlaceMap(private val sheet: MapSheetState) : PlaceMap {
    /** Counts the movements, so that what lies over the map follows it. */
    var moves by mutableIntStateOf(0)
    private var lit: Building? = null

    override val middle get() = sheet.map?.takeIf { sheet.style != null }?.cameraPosition?.target?.let { MapPoint(it.latitude, it.longitude) }

    override fun places(): List<NamedPlace>? {
        if (sheet.style?.isFullyLoaded != true) return null
        val source = tiles() ?: return null
        val found = source.querySourceFeatures(arrayOf("poi"), null).mapNotNull { feature ->
            val at = feature.geometry() as? Point ?: return@mapNotNull null
            if (feature.text("class") !in MapPlaces.venues) return@mapNotNull null
            val name = feature.text("name:latin") ?: feature.text("name") ?: return@mapNotNull null
            NamedPlace(name, MapPoint(at.latitude(), at.longitude()))
        }
        // No place and no road either: the map has not arrived.
        return found.ifEmpty { if (source.querySourceFeatures(arrayOf("transportation"), null).isEmpty()) null else found }
    }

    override fun buildingAt(point: MapPoint): Building? {
        // Putrajaya has buildings of its own, in their true shapes; the map leaves the plain ones out there.
        val parts = partsNear(point, tiles("putrajaya")).ifEmpty { partsNear(point, tiles()) }
        return MapPlaces.buildingAt(point, parts)
    }

    private fun partsNear(point: MapPoint, source: VectorSource?): List<BuildingPart> =
        // One feature holds hundreds of houses of the same height, so each outline is looked at.
        source?.querySourceFeatures(arrayOf("building"), null).orEmpty().flatMap { feature ->
            // The outline of a building that is drawn in parts is not a part of it, as in the style.
            if (feature.hasProperty("hide_3d") && feature.getBooleanProperty("hide_3d") == true) return@flatMap emptyList()
            val houses = when (val shape = feature.geometry()) {
                is Polygon -> listOf(shape.coordinates())
                is MultiPolygon -> shape.coordinates()
                else -> emptyList()
            }
            // As the layer "buildings" of the style draws them.
            val top = (feature.getNumberProperty("render_height") ?: UNKNOWN_HEIGHT).toDouble()
            val base = (feature.getNumberProperty("render_min_height") ?: 0).toDouble()
            houses.mapNotNull { rings ->
                val first = rings.firstOrNull()?.firstOrNull() ?: return@mapNotNull null
                if (MapPlaces.meters(point, MapPoint(first.latitude(), first.longitude())) > AROUND_METERS) return@mapNotNull null
                BuildingPart(rings.map { ring -> ring.map { MapPoint(it.latitude(), it.longitude()) } }, base, top)
            }
        }

    override fun light(building: Building?) {
        val style = sheet.style
        if (lit == building || style == null) return
        lit = building
        style.show(CHOSEN, building?.asFeatures().orEmpty())
    }

    /** New colours or a second try: the style is another one, with nothing on it. */
    fun styleChanged() {
        lit = null
    }

    override fun moveTo(point: MapPoint) {
        val map = sheet.map ?: return
        val zoom = max(map.cameraPosition.zoom, NEAR_ZOOM)
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(point.onMap(), zoom))
    }

    override fun fit(point: MapPoint, building: Building) {
        val map = sheet.map ?: return
        val view = view3d() ?: return
        val zoom = MapPlaces.zoomFor(point, building, view, space = view.height / 2 - SIGN_ROOM)
        if (zoom < view.zoom) map.animateCamera(CameraUpdateFactory.newLatLngZoom(point.onMap(), zoom))
    }

    fun roofAbove(point: MapPoint, building: Building): Dp? {
        moves
        return view3d()?.let { MapPlaces.roofAbove(point, building, it).dp }
    }

    private fun view3d(): MapView3d? {
        val view = sheet.view?.takeIf { it.height > 0 } ?: return null
        val camera = sheet.map?.cameraPosition ?: return null
        val density = view.resources.displayMetrics.density.toDouble()
        return MapView3d(camera.zoom, camera.tilt, camera.bearing, view.width / density, view.height / density)
    }

    fun onScreen(point: MapPoint): Offset? {
        moves
        return sheet.map?.projection?.toScreenLocation(point.onMap())?.let { Offset(it.x, it.y) }
    }

    private fun tiles(name: String = "o") = sheet.style?.takeIf { it.isFullyLoaded }?.getSourceAs<VectorSource>(name)

    private fun Feature.text(key: String) =
        if (hasNonNullValueForProperty(key)) getStringProperty(key)?.takeIf { it.isNotBlank() } else null

    private companion object {
        const val UNKNOWN_HEIGHT = 5.0
        const val AROUND_METERS = 500.0

        /** For the board over the roof, in dp. */
        const val SIGN_ROOM = 88.0
    }
}

internal const val CHOSEN = "chosen"

/** A little larger than the building, so that its walls do not flicker through. */
internal fun Building.asFeatures(): List<Feature> = parts.map { part ->
    val rings = part.rings.mapIndexed { index, ring ->
        val middle = with(MapPlaces) { ring.middle() }
        // A hole gets smaller where the outline gets larger.
        ring.map { corner -> with(MapPlaces) { corner.moved(middle, if (index == 0) SKIN_METERS else -SKIN_METERS) } }
            .map { Point.fromLngLat(it.longitude, it.latitude) }
    }
    Feature.fromGeometry(Polygon.fromLngLats(rings)).apply {
        addNumberProperty("base", part.base)
        addNumberProperty("height", part.top + SKIN_METERS)
    }
}

private const val SKIN_METERS = 0.6

/** The buildings that were lit, for the small picture in the form. Forgotten when Android ends the app. */
internal object LitBuildings {
    private val known = LinkedHashMap<MapPoint, Building?>()

    operator fun get(point: MapPoint): Building? = known[point]

    fun remember(point: MapPoint, building: Building?) {
        known[point] = building
        if (known.size > 20) known.remove(known.keys.first())
    }
}

/** The choice as it is, kept when the phone is turned or Android ends the app behind it. */
private val chooserSaver = listSaver<PickerMemory, Any?>(
    save = { listOf(it.place?.point?.latitude, it.place?.point?.longitude, it.place?.name, it.place?.address, it.isList, it.isNamed) },
    restore = {
        val place = (it[0] as Double?)?.let { latitude -> PickedPlace(MapPoint(latitude, it[1] as Double), it[2] as String?, it[3] as String?) }
        PickerMemory(place, it[4] as Boolean, it[5] as Boolean)
    },
)

private data class PickerMemory(val place: PickedPlace?, val isList: Boolean = true, val isNamed: Boolean = false)

/** Where the event is: from the list of places near by, or by moving the map under the sign. */
@Composable
fun PlacePickerDialog(
    start: PickedPlace?,
    addressAt: suspend (Double, Double) -> String?,
    onPick: (PickedPlace) -> Unit,
    onSearch: () -> Unit,
    onDismiss: () -> Unit,
    findPlace: suspend (Context) -> CurrentPlace.Answer = CurrentPlace::find,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        ThemedDialogBars()
        var memory by rememberSaveable(stateSaver = chooserSaver) { mutableStateOf(PickerMemory(start)) }
        val opened = remember { memory }
        val begin = opened.place?.point ?: MapPoint(RESTAURANT_LATITUDE, RESTAURANT_LONGITUDE)
        val sheet = rememberMapSheet(begin, tilt = PICKER_TILT, zoom = NEAR_ZOOM)
        val map = remember { LivePlaceMap(sheet) }
        val scope = rememberCoroutineScope()
        val chooser = remember { PlaceChooser(map, scope, addressAt, opened.place, opened.isList, opened.isNamed) }
        LaunchedEffect(chooser.picked, chooser.isList, chooser.isNamed) {
            memory = PickerMemory(chooser.picked ?: memory.place.takeIf { chooser.isMoving }, chooser.isList, chooser.isNamed)
        }
        FollowMap(sheet, map, chooser)
        PlacePickerPage(
            chooser = chooser,
            isReady = sheet.map != null,
            here = rememberHere(findPlace, isQuietStart = opened.place == null, onFound = chooser::found),
            onScreen = map::onScreen,
            roofAbove = map::roofAbove,
            onRetry = { sheet.tries++ },
            onConfirm = {
                chooser.picked?.let {
                    LitBuildings.remember(it.point, map.buildingAt(it.point))
                    onPick(it)
                }
            },
            onSearch = onSearch,
            onClose = onDismiss,
        ) { modifier -> MapSheet(sheet, modifier, creditAt = Alignment.BottomStart) }
    }
}

/** A dialog is a window of its own: without this its system bars are grey or black, whatever the theme. */
@Composable
private fun ThemedDialogBars() {
    val view = LocalView.current
    val isDark = WawasanTheme.colors.isDark
    val background = MaterialTheme.colorScheme.background.toArgb()
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        window.setDimAmount(0f)
        // Without this flag the window has no bar colours of its own and Android paints them black.
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        @Suppress("DEPRECATION") // Android 15 ignores these; older versions need them.
        run {
            window.statusBarColor = background
            window.navigationBarColor = background
        }
        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }
}

/** Tells the choice when a finger moves the map and when the map stands still. */
@Composable
private fun FollowMap(sheet: MapSheetState, map: LivePlaceMap, chooser: PlaceChooser) {
    val view = sheet.view ?: return
    val live = sheet.map ?: return
    DisposableEffect(view, live) {
        live.uiSettings.isTiltGesturesEnabled = false
        val started = MapLibreMap.OnCameraMoveStartedListener { reason ->
            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) chooser.dragged()
        }
        val moved = MapLibreMap.OnCameraMoveListener { map.moves++ }
        val stopped = MapLibreMap.OnCameraIdleListener { map.moves++; chooser.settled(isWhole = false) }
        // The tiles of a new place arrive after the camera has stopped.
        val drawn = MapView.OnDidBecomeIdleListener { chooser.settled(isWhole = true) }
        live.addOnCameraMoveStartedListener(started)
        live.addOnCameraMoveListener(moved)
        live.addOnCameraIdleListener(stopped)
        view.addOnDidBecomeIdleListener(drawn)
        onDispose {
            live.removeOnCameraMoveStartedListener(started)
            live.removeOnCameraMoveListener(moved)
            live.removeOnCameraIdleListener(stopped)
            view.removeOnDidBecomeIdleListener(drawn)
        }
    }
    val style = sheet.style
    LaunchedEffect(style) {
        map.styleChanged()
        if (style?.isFullyLoaded == true) chooser.settled(isWhole = false)
    }
    LaunchedEffect(style, chooser.isList, chooser.name) {
        if (style?.isFullyLoaded != true) return@LaunchedEffect
        style.getLayerAs<SymbolLayer>("halls")?.apply {
            setFilter(
                Expression.all(
                    Expression.`in`(Expression.get("class"), Expression.literal(MapPlaces.venues.toTypedArray())),
                    // The sign says that name already.
                    Expression.neq(
                        Expression.coalesce(Expression.get("name:latin"), Expression.get("name"), Expression.literal("")),
                        Expression.literal(chooser.name.orEmpty()),
                    ),
                ),
            )
            setProperties(PropertyFactory.visibility(if (chooser.isList) Property.NONE else Property.VISIBLE))
        }
    }
}

/** The page around the map, which tests draw without one. */
@Composable
internal fun PlacePickerPage(
    chooser: PlaceChooser,
    isReady: Boolean,
    here: Here,
    onScreen: (MapPoint) -> Offset?,
    roofAbove: (MapPoint, Building) -> Dp?,
    onRetry: () -> Unit,
    onConfirm: () -> Unit,
    onSearch: () -> Unit,
    onClose: () -> Unit,
    map: @Composable (Modifier) -> Unit,
) {
    var isRenaming by rememberSaveable { mutableStateOf(false) }
    var tries by remember { mutableIntStateOf(0) }
    var isMissing by remember { mutableStateOf(false) }
    LaunchedEffect(chooser.nearby == null, tries) {
        isMissing = false
        if (chooser.nearby != null) return@LaunchedEffect
        delay(MAP_WAIT_MS)
        isMissing = true
    }
    if (isRenaming) {
        RenameDialog(chooser.name.orEmpty(), onRename = { chooser.rename(it); isRenaming = false }, onDismiss = { isRenaming = false })
    }
    val retry = { tries++; onRetry() }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.safeDrawingPadding()) {
            // Held sideways the list stands beside the map.
            val isBeside = chooser.isList && maxWidth > maxHeight
            val isBelow = chooser.isList && !isBeside
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.weight(if (isBelow) LIST_MAP_PART else 1f)) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        map(Modifier.fillMaxSize())
                        if (chooser.isList) NearbyNumbers(chooser, onScreen)
                        if (chooser.hasSign) EventSign(chooser, roofAbove, onRename = { isRenaming = true }, Modifier.align(Alignment.Center))
                        RoundIconButton(
                            Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onClose,
                            Modifier.align(Alignment.TopStart).padding(16.dp).testTag("map_close"),
                        )
                        RoundIconButton(
                            Icons.Outlined.Search, stringResource(R.string.map_search), onSearch,
                            Modifier.align(Alignment.TopEnd).padding(16.dp).testTag("map_search"),
                        )
                        RoundIconButton(
                            Icons.Rounded.MyLocation, stringResource(R.string.map_here), here.find,
                            Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("map_here"), isBusy = here.isBusy,
                        )
                    }
                    if (isBeside) NearbyList(chooser, isMissing, retry, Modifier.weight(1f))
                }
                if (isBelow) NearbyList(chooser, isMissing, retry, Modifier.weight(1f - LIST_MAP_PART))
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (here.problem) {
                        HereProblem.NOT_ALLOWED ->
                            PermissionNotice(stringResource(R.string.map_here_not_allowed)) { PermissionSettings.openApp(here.context) }
                        HereProblem.SWITCHED_OFF -> ErrorNotice(stringResource(R.string.rider_no_gps), onRetry = here.find)
                        HereProblem.NOT_FOUND -> ErrorNotice(stringResource(R.string.map_here_not_found), onRetry = here.find)
                        null -> if (isMissing && !chooser.isList) ErrorNotice(stringResource(R.string.map_missing), onRetry = retry)
                    }
                    // The button is grey until there is a place: say how to get one.
                    if (isReady && chooser.picked == null && !chooser.isMoving) {
                        Text(
                            stringResource(R.string.map_pick_hint),
                            style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted,
                            modifier = Modifier.testTag("map_hint"),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!chooser.isList) {
                            RoundIconButton(
                                Icons.AutoMirrored.Rounded.FormatListBulleted, stringResource(R.string.map_list), chooser::showList,
                                Modifier.testTag("map_list"),
                            )
                        }
                        BusyButton(
                            stringResource(R.string.map_pick_confirm),
                            // Without a name the kitchen would not know where to go.
                            onClick = { if (chooser.picked?.text == null) isRenaming = true else onConfirm() },
                            modifier = Modifier.weight(1f).testTag("map_confirm"),
                            enabled = isReady && chooser.picked != null,
                            isBusy = chooser.isNaming && chooser.picked != null,
                        )
                    }
                }
            }
        }
    }
}

/** A sign as at the entrance of an event, planted in the middle of the map. */
@Composable
private fun EventSign(chooser: PlaceChooser, roofAbove: (MapPoint, Building) -> Dp?, onRename: () -> Unit, modifier: Modifier) {
    val colors = WawasanTheme.colors
    val isLarge = !chooser.isList
    // Lifted while the map moves, planted when it stands still.
    val lift by animateDpAsState(if (chooser.isMoving) 12.dp else 0.dp, label = "lift")
    // The board stands over the roof, so that the building is seen under it.
    val roof = chooser.building?.let { building -> chooser.point?.let { roofAbove(it, building) } } ?: 0.dp
    val pole = max(if (isLarge) 56.dp else 28.dp, roof + 8.dp)
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.offset(y = 4.dp).size(20.dp, 8.dp).background(Color.Black.copy(alpha = 0.4f), CircleShape))
        Column(
            // The foot of the pole, and not the middle of the sign, stands on the place.
            Modifier.raised().offset(y = -lift).testTag("map_sign"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val shape = MaterialTheme.shapes.small
            Row(
                Modifier
                    .padding(horizontal = 72.dp * if (isLarge) 0.5f else 1f)
                    .widthIn(max = if (isLarge) 300.dp else 220.dp)
                    .shadow(8.dp, shape)
                    .background(colors.accentFill, shape)
                    .padding(4.dp)
                    .border(1.5.dp, colors.onAccentFill, shape)
                    .padding(start = 12.dp, end = if (isLarge) 0.dp else 12.dp)
                    .padding(vertical = if (isLarge) 4.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    chooser.name?.let(MapPlaces::shortName) ?: stringResource(if (chooser.isMoving || chooser.isNaming) R.string.map_name_wait else R.string.map_name_none),
                    style = if (isLarge) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onAccentFill,
                    // Small, the list beside it has the whole name.
                    maxLines = if (isLarge) 4 else if (LocalDensity.current.fontScale > 1.5f) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isLarge) {
                    IconButton(onClick = onRename, Modifier.testTag("map_rename")) {
                        Icon(Icons.Outlined.Edit, stringResource(R.string.map_rename), tint = colors.onAccentFill)
                    }
                }
            }
            // The edge keeps it visible on a dark map.
            Box(Modifier.weight(1f, fill = false).size(8.dp, pole).background(colors.onAccentFill).border(1.5.dp, colors.accentFill))
        }
    }
}

/** The lower edge stands where the middle would be, and the upper edge stays on the map. */
private fun Modifier.raised() = layout { measurable, constraints ->
    val room = constraints.maxHeight / 2 - 8.dp.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = room.coerceAtLeast(0)))
    layout(placeable.width, 0) { placeable.place(0, -placeable.height) }
}

/** The numbers of the list on the map, and where the person is. */
@Composable
private fun NearbyNumbers(chooser: PlaceChooser, onScreen: (MapPoint) -> Offset?) {
    val density = LocalDensity.current
    val size = tileSize()
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val (width, height) = with(density) { maxWidth.toPx() to maxHeight.toPx() }
        // A place on the map keeps its whole tile inside it, and above the names of the map makers in the lower left.
        val half = with(density) { size.toPx() / 2 }
        val (creditWidth, creditHeight) = with(density) { CREDIT_WIDTH.toPx() to CREDIT_HEIGHT.toPx() }
        fun Offset.isInside() = x in half..width - half && y in half..height - half
        fun Offset.isOnCredit() = x - half <= creditWidth && y + half >= height - creditHeight
        fun Offset.isSeen() = isInside() && !isOnCredit()
        fun Offset.isOnMap() = x in 0f..width && y in 0f..height
        fun Offset.keptInside() = Offset(x.coerceIn(half, max(half, width - half)), y.coerceIn(half, max(half, height - half)))
            .let { if (it.isOnCredit()) it.copy(y = height - creditHeight - half - 1f) else it }
        chooser.person?.let(onScreen)?.takeIf { it.isSeen() }?.let { at ->
            Box(
                Modifier
                    .at(at, 24.dp)
                    .background(WawasanTheme.colors.surfaceElevated, CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(12.dp).background(MaterialTheme.colorScheme.onSurface, CircleShape)) }
        }
        val spots = chooser.nearby.orEmpty().withIndex()
            // The sign itself stands there.
            .filter { (_, near) -> near.place.point != chooser.point }
            .mapNotNull { (index, near) -> onScreen(near.place.point)?.takeIf { it.isOnMap() }?.let { index to it.keptInside() } }
        val apart = MapPlaces.spread(spots.map { it.second.x to it.second.y }, with(density) { (size + 4.dp).toPx() })
        spots.forEachIndexed { order, (index, _) ->
            val (x, y) = apart[order]
            // Moving tiles apart can push one off the map again; the list still names it.
            if (!Offset(x, y).isSeen()) return@forEachIndexed
            NumberTile(index + 1, isChosen = false, Modifier.at(Offset(x, y), size).shadow(4.dp, MaterialTheme.shapes.small).clearAndSetSemantics {})
        }
    }
}

private val CREDIT_WIDTH = 280.dp
private val CREDIT_HEIGHT = 32.dp

@Composable
private fun Modifier.at(middle: Offset, size: Dp): Modifier {
    val half = with(LocalDensity.current) { size.toPx() / 2 }
    return offset { IntOffset((middle.x - half).roundToInt(), (middle.y - half).roundToInt()) }.size(size)
}

/** Grows with the text, so that a number never leaves its tile. */
@Composable
private fun tileSize(): Dp = 28.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.75f)

@Composable
private fun NumberTile(number: Int, isChosen: Boolean, modifier: Modifier = Modifier) {
    val colors = WawasanTheme.colors
    Box(
        modifier.background(if (isChosen) colors.accentFill else colors.surfaceElevated, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            number.toString(),
            style = MaterialTheme.typography.titleSmall,
            color = if (isChosen) colors.onAccentFill else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun NearbyList(chooser: PlaceChooser, isMissing: Boolean, onRetry: () -> Unit, modifier: Modifier) {
    val nearby = chooser.nearby
    LazyColumn(modifier.fillMaxWidth().selectableGroup(), contentPadding = PaddingValues(horizontal = 8.dp)) {
        item {
            Text(
                stringResource(if (chooser.isNearPerson) R.string.map_near_you else R.string.map_near),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
            )
        }
        when {
            nearby == null -> item {
                Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                    if (isMissing) ErrorNotice(stringResource(R.string.map_missing), onRetry = onRetry)
                    else BusyMark(stringResource(R.string.map_near_wait))
                }
            }
            nearby.isEmpty() -> item {
                Text(
                    stringResource(R.string.map_near_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WawasanTheme.colors.textMuted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
        itemsIndexed(nearby.orEmpty()) { index, near ->
            val isChosen = near.place.point == chooser.point
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(if (isChosen) WawasanTheme.colors.accentSoft else Color.Transparent)
                    .selectable(isChosen, role = Role.RadioButton) { chooser.choose(near.place) }
                    .testTag("map_near_${index + 1}")
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val ink = if (isChosen) WawasanTheme.colors.accentSoftContent else MaterialTheme.colorScheme.onBackground
                NumberTile(index + 1, isChosen, Modifier.size(tileSize()))
                Text(near.place.name, style = MaterialTheme.typography.titleSmall, color = ink, modifier = Modifier.weight(1f))
                near.meters?.let {
                    Text(
                        stringResource(R.string.map_meters, it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isChosen) ink else WawasanTheme.colors.textMuted,
                    )
                }
            }
        }
    }
}

/** Another name for the place. The pin stays where it is. */
@Composable
private fun RenameDialog(name: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.map_rename)) },
        text = { RenameForm(text) { text = it } },
        confirmButton = {
            TextButton(onClick = { onRename(text) }, enabled = text.isNotBlank(), modifier = Modifier.testTag("map_rename_save")) {
                Text(stringResource(R.string.location_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun RenameForm(text: String, onChange: (String) -> Unit) = WawasanField(
    text, { onChange(it.take(MAX_NAME)) }, Modifier.fillMaxWidth().testTag("map_rename_field"),
    label = stringResource(R.string.map_name),
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
)

private const val MAX_NAME = 200
private const val NEAR_ZOOM = 16.6
private const val PICKER_TILT = 45.0
private const val LIST_MAP_PART = 0.44f
private const val MAP_WAIT_MS = 8_000L
