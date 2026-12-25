package com.example.feature.delivery

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.RoundIconButton
import com.example.core.designsystem.WawasanMotion
import com.example.core.permissions.PermissionNotice
import com.example.core.permissions.PermissionSettings
import com.example.data.repository.MapPoint
import com.example.feature.more.BusyButton
import com.example.ui.theme.WawasanMapRestaurant
import com.example.ui.theme.WawasanMapVenue
import com.example.ui.theme.WawasanTheme
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.storage.FileSource
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Whose place a pin marks. The rider is on top. */
enum class MapPinKind(@param:DrawableRes val icon: Int) {
    RESTAURANT(R.drawable.ic_restaurant), VENUE(R.drawable.ic_flag), RIDER(R.drawable.ic_rider)
}

data class MapPin(val kind: MapPinKind, val point: MapPoint, val title: String)

/** The restaurant in Presint 2, as in `src/lib/riderTracking.ts`. */
const val RESTAURANT_LATITUDE = 2.92841
const val RESTAURANT_LONGITUDE = 101.68728

object MapFiles {
    /** The part of the map that was seen before, kept by the map library itself. */
    fun size(context: Context): Long =
        if (hasMaps(context)) File(FileSource.getResourcesCachePath(context), "mbgl-offline.db").length() else 0

    /** The map library wants to be called on the main thread and answers when it is done. */
    suspend fun clear(context: Context) {
        if (!hasMaps(context)) return
        withContext(Dispatchers.Main) {
            MapLibre.getInstance(context)
            suspendCancellableCoroutine { done ->
                OfflineManager.getInstance(context).clearAmbientCache(object : OfflineManager.FileSourceCallback {
                    override fun onSuccess() = done.resume(Unit)
                    override fun onError(message: String) = done.resume(Unit)
                })
            }
        }
    }
}

/** The map draws with OpenGL ES 3, which a few very old phones do not have. They see an empty ground. */
private fun hasMaps(context: Context): Boolean =
    (context.getSystemService(ActivityManager::class.java)?.deviceConfigurationInfo?.reqGlEsVersion ?: 0) >= 0x30000

/** The colours of the map: shades of one colour, so that only the rider and the road stand out. */
private enum class MapColors(vararg val colors: Pair<String, String>) {
    DARK(
        "land" to "#1F2123", "green" to "#26292B", "water" to "#141618", "path" to "#3A3D41", "small" to "#54585E",
        "mid" to "#9A9EA4", "big" to "#D5D7DA", "low" to "#303338", "high" to "#4B4F56", "text" to "#FFFFFF", "halo" to "#17181A",
    ),
    LIGHT(
        "land" to "#F6EFE3", "green" to "#EAE4D2", "water" to "#D9D3C7", "path" to "#E5DBCA", "small" to "#FFFFFF",
        "mid" to "#FFFFFF", "big" to "#FFFFFF", "low" to "#E6DAC8", "high" to "#CDBDA7", "text" to "#3A2C22", "halo" to "#FFFDF8",
    ),
    ;

    val ground get() = Color(android.graphics.Color.parseColor(colors.first().second))

    fun style(context: Context): String =
        colors.fold(context.assets.open("map/style.json").bufferedReader().use { it.readText() }) { text, (name, color) ->
            text.replace("\"@$name\"", "\"$color\"")
        }
}

private class MapSheetState(val view: MapView?) {
    var map by mutableStateOf<MapLibreMap?>(null)

    /** Null while the colours change: everything drawn on the map goes with its style. */
    var style by mutableStateOf<Style?>(null)
}

@Composable
private fun rememberMapSheet(start: MapPoint, tilt: Double): MapSheetState {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val colors = if (WawasanTheme.colors.isDark) MapColors.DARK else MapColors.LIGHT
    val state = remember {
        if (!hasMaps(context)) return@remember MapSheetState(null)
        MapLibre.getInstance(context)
        val options = MapLibreMapOptions.createFromAttributes(context)
            // Otherwise the map ignores the round corners and stays behind while the page scrolls.
            .textureMode(true)
            .logoEnabled(false)
            .attributionEnabled(false)
            .compassEnabled(false)
            .foregroundLoadColor(colors.ground.toArgb())
            .camera(CameraPosition.Builder().target(start.onMap()).zoom(START_ZOOM).tilt(tilt).build())
        val view = MapView(context, options)
        // A finger on the map moves the map and not the page around it.
        view.setOnTouchListener { touched, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) touched.parent?.requestDisallowInterceptTouchEvent(true)
            false
        }
        MapSheetState(view)
    }
    val view = state.view ?: return state
    DisposableEffect(view, lifecycle) {
        view.onCreate(null)
        view.getMapAsync { state.map = it }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            state.style = null
            state.map = null
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }
    val map = state.map
    LaunchedEffect(map, colors) {
        state.style = null
        map?.setStyle(Style.Builder().fromJson(colors.style(context))) { if (state.map != null) state.style = it }
    }
    return state
}

/** The map with the names of its makers, which they ask for. */
@Composable
private fun MapSheet(state: MapSheetState, modifier: Modifier, foot: Dp = 0.dp) {
    val ground = if (WawasanTheme.colors.isDark) MapColors.DARK.ground else MapColors.LIGHT.ground
    Box(modifier = modifier.background(ground)) {
        if (state.view != null) AndroidView(factory = { state.view }, modifier = Modifier.fillMaxSize().clipToBounds())
        Text(
            stringResource(R.string.map_credit),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = foot)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), MaterialTheme.shapes.extraSmall)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/**
 * The [road] is drawn under the names of the streets, the houses and the pins.
 * [foot] is the part of the map that something else covers.
 */
@Composable
fun OrderMap(pins: List<MapPin>, road: List<MapPoint>, modifier: Modifier = Modifier, foot: Dp = 0.dp) {
    val context = LocalContext.current
    val colors = WawasanTheme.colors
    val sheet = rememberMapSheet(MapPoint(RESTAURANT_LATITUDE, RESTAURANT_LONGITUDE), TILT)
    val style = sheet.style
    val seen = pins.joinToString { it.title }
    MapSheet(sheet, modifier.semantics { contentDescription = seen }, foot)

    // Everything that lies on the map, made again when its colours change.
    LaunchedEffect(style) {
        if (style?.isFullyLoaded != true) return@LaunchedEffect
        val line = colors.accentFill.toArgb()
        fun roadLine(id: String, width: Float) = LineLayer(id, ROAD).withProperties(
            PropertyFactory.lineColor(line), PropertyFactory.lineWidth(width),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        )
        style.addSource(GeoJsonSource(ROAD))
        style.addLayerBelow(roadLine("road-glow", 16f).withProperties(PropertyFactory.lineOpacity(0.25f), PropertyFactory.lineBlur(8f)), NAMES)
        style.addLayerBelow(roadLine("road-line", 6f), NAMES)
        MapPinKind.entries.forEach { kind ->
            val (fill, ink) = when (kind) {
                MapPinKind.RIDER -> colors.accentFill to colors.onAccentFill
                MapPinKind.VENUE -> WawasanMapVenue to Color.White
                MapPinKind.RESTAURANT -> WawasanMapRestaurant to Color.White
            }
            style.addImage(kind.name, pinPicture(context, kind, fill.toArgb(), ink.toArgb()).bitmap)
            style.addSource(GeoJsonSource(kind.name))
            // Later kinds lie on top, so the rider is never hidden.
            style.addLayer(
                SymbolLayer("pin-${kind.name}", kind.name).withProperties(
                    PropertyFactory.iconImage(kind.name), PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                    PropertyFactory.iconAllowOverlap(true), PropertyFactory.iconIgnorePlacement(true),
                ),
            )
        }
    }
    LaunchedEffect(style, road) {
        val points = road.map { Point.fromLngLat(it.longitude, it.latitude) }
        val shape = if (points.size > 1) listOf(Feature.fromGeometry(LineString.fromLngLats(points))) else emptyList()
        style?.show(ROAD, shape)
    }
    val shown = remember { HashMap<MapPinKind, MapPoint>() }
    LaunchedEffect(style, pins) {
        style ?: return@LaunchedEffect
        fun place(kind: MapPinKind, point: MapPoint?) {
            val shape = listOfNotNull(point?.let { Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)) })
            style.show(kind.name, shape)
            if (point == null) shown.remove(kind) else shown[kind] = point
        }
        for (kind in MapPinKind.entries) {
            val to = pins.find { it.kind == kind }?.point
            val from = shown[kind]
            if (to == null || from == null || from == to) {
                place(kind, to)
                continue
            }
            // The rider rides to the new place instead of jumping there.
            launch {
                animate(0f, 1f, animationSpec = tween(WawasanMotion.LOOP)) { part, _ ->
                    place(kind, MapPoint(from.latitude + (to.latitude - from.latitude) * part, from.longitude + (to.longitude - from.longitude) * part))
                }
            }
        }
    }
    // Zoom to fit when a pin appears or disappears, not on every movement: the user may be looking around.
    val map = sheet.map
    LaunchedEffect(map, pins.map { it.kind }) {
        if (map == null || pins.isEmpty()) return@LaunchedEffect
        val turned = CameraPosition.Builder().tilt(TILT).bearing(BEARING)
        val places = pins.map { it.point.onMap() }
        val target = if (places.distinct().size == 1) {
            turned.target(places[0]).zoom(START_ZOOM).build()
        } else {
            val density = context.resources.displayMetrics.density
            val (side, top, bottom) = listOf(48, 110, 64).map { (it * density).toInt() }
            val fit = map.getCameraForLatLngBounds(LatLngBounds.fromLatLngs(places), intArrayOf(side, top, side, bottom), BEARING, TILT)
            turned.target(fit?.target ?: places[0]).zoom((fit?.zoom ?: START_ZOOM).coerceAtMost(MAX_FIT_ZOOM)).build()
        }
        map.moveCamera(CameraUpdateFactory.newCameraPosition(target))
    }
}

/** Does nothing on a style that is already replaced or closed: the map throws at whoever touches one. */
private fun Style.show(source: String, shapes: List<Feature>) {
    if (isFullyLoaded) getSourceAs<GeoJsonSource>(source)?.setGeoJson(FeatureCollection.fromFeatures(shapes))
}

private const val ROAD = "road"

/** The layer of `map/style.json` with the names of the streets. */
private const val NAMES = "names"

private const val START_ZOOM = 14.5
private const val MAX_FIT_ZOOM = 16.0
private const val TILT = 50.0
private const val BEARING = -12.0

private fun MapPoint.onMap() = LatLng(latitude, longitude)

/** A round pin with a point below it. The rider is a little larger. */
internal fun pinPicture(context: Context, kind: MapPinKind, fill: Int, ink: Int): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val radius = (if (kind == MapPinKind.RIDER) 21 else 17) * density
    val edge = 2.5f * density
    val width = (2 * radius + 2 * edge).toInt()
    val height = (2 * radius + 2 * edge + 7 * density).toInt()
    val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(picture)
    val middle = width / 2f
    fun shape(size: Float, tip: Float) = Path().apply {
        addCircle(middle, middle, size, Path.Direction.CW)
        op(
            Path().apply {
                moveTo(middle - size * 0.6f, middle + size * 0.7f)
                lineTo(middle, tip)
                lineTo(middle + size * 0.6f, middle + size * 0.7f)
                close()
            },
            Path.Op.UNION,
        )
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = android.graphics.Color.WHITE
    canvas.drawPath(shape(radius + edge, height.toFloat()), paint)
    paint.color = fill
    canvas.drawPath(shape(radius, height - 1.6f * edge), paint)
    ContextCompat.getDrawable(context, kind.icon)?.mutate()?.apply {
        setTint(ink)
        val half = (radius * 0.62f).toInt()
        setBounds(middle.toInt() - half, middle.toInt() - half, middle.toInt() + half, middle.toInt() + half)
        draw(canvas)
    }
    return BitmapDrawable(context.resources, picture)
}

/** Move the map under a fixed pin, or let the phone say where it is, then confirm. */
@Composable
fun MapPickerDialog(
    latitude: Double?,
    longitude: Double?,
    onPick: (Double, Double) -> Unit,
    onDismiss: () -> Unit,
    findPlace: suspend (Context) -> CurrentPlace.Answer = CurrentPlace::find,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            // Flat, so that the tip of the pin is exactly the middle of the map.
            val sheet = rememberMapSheet(MapPoint(latitude ?: RESTAURANT_LATITUDE, longitude ?: RESTAURANT_LONGITUDE), tilt = 0.0)
            LaunchedEffect(sheet.map) { sheet.map?.uiSettings?.isTiltGesturesEnabled = false }
            val here = rememberHere(findPlace) {
                sheet.map?.animateCamera(CameraUpdateFactory.newLatLngZoom(it.onMap(), HERE_ZOOM))
            }
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MapSheet(sheet, Modifier.fillMaxSize())
                    Icon(
                        Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        // The tip of the pin, not its middle, marks the place.
                        modifier = Modifier.size(48.dp).offset(y = (-22).dp),
                    )
                    // Above the names of the makers of the map.
                    RoundIconButton(
                        Icons.Rounded.MyLocation, stringResource(R.string.map_here), here.find,
                        Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 40.dp).testTag("map_here"), isBusy = here.isBusy,
                    )
                }
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (here.problem) {
                        HereProblem.NOT_ALLOWED ->
                            PermissionNotice(stringResource(R.string.map_here_not_allowed)) { PermissionSettings.openApp(here.context) }
                        HereProblem.SWITCHED_OFF -> ErrorNotice(stringResource(R.string.rider_no_gps), onRetry = here.find)
                        HereProblem.NOT_FOUND -> ErrorNotice(stringResource(R.string.map_here_not_found), onRetry = here.find)
                        null -> Text(stringResource(R.string.map_pick_hint), color = MaterialTheme.colorScheme.onBackground)
                    }
                    BusyButton(
                        stringResource(R.string.map_pick_confirm),
                        enabled = sheet.map != null,
                        onClick = { sheet.map?.cameraPosition?.target?.let { onPick(it.latitude, it.longitude) } },
                    )
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.booking_picker_cancel)) }
                }
            }
        }
    }
}

private enum class HereProblem { NOT_ALLOWED, SWITCHED_OFF, NOT_FOUND }

private class Here(val context: Context, val find: () -> Unit, val isBusy: Boolean, val problem: HereProblem?)

/** Asks for the permission when it is needed, then for the place. Closing the map stops the search. */
@Composable
private fun rememberHere(findPlace: suspend (Context) -> CurrentPlace.Answer, onFound: (MapPoint) -> Unit): Here {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val show by rememberUpdatedState(onFound)
    var isBusy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<HereProblem?>(null) }
    fun look() {
        if (isBusy) return
        isBusy = true
        problem = null
        scope.launch {
            when (val answer = findPlace(context)) {
                is CurrentPlace.Answer.Found -> show(answer.point)
                CurrentPlace.Answer.SwitchedOff -> problem = HereProblem.SWITCHED_OFF
                CurrentPlace.Answer.NotFound -> problem = HereProblem.NOT_FOUND
            }
            isBusy = false
        }
    }
    val asking = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { given ->
        if (given.values.any { it }) look() else problem = HereProblem.NOT_ALLOWED
    }
    // Back from the settings of Android with the permission given.
    LifecycleResumeEffect(Unit) {
        if (problem == HereProblem.NOT_ALLOWED && CurrentPlace.isAllowed(context)) problem = null
        onPauseOrDispose {}
    }
    return Here(context, { if (CurrentPlace.isAllowed(context)) look() else asking.launch(CurrentPlace.permissions) }, isBusy, problem)
}

/** Near enough to see which building it is. */
private const val HERE_ZOOM = 17.0
