package com.example.feature.delivery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.repository.MapPoint
import com.example.feature.more.BusyButton
import com.example.ui.theme.WawasanTheme
import java.io.File
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.modules.SqlTileWriter
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/** Whose place a pin marks. The rider is on top. */
enum class MapPinKind(@param:DrawableRes val icon: Int) {
    RESTAURANT(R.drawable.ic_restaurant), VENUE(R.drawable.ic_flag), RIDER(R.drawable.ic_rider)
}

data class MapPin(val kind: MapPinKind, val point: MapPoint, val title: String)

/** The restaurant in Presint 2, as in `src/lib/riderTracking.ts`. */
const val RESTAURANT_LATITUDE = 2.92841
const val RESTAURANT_LONGITUDE = 101.68728

object MapFiles {
    private fun folder(context: Context) = File(context.cacheDir, "map")

    fun prepare(context: Context) {
        // OpenStreetMap asks every app to identify itself.
        Configuration.getInstance().apply {
            userAgentValue = BuildConfig.APPLICATION_ID
            // Otherwise the map keeps its pictures in the phone's shared storage once the app may write there.
            osmdroidBasePath = folder(context)
            osmdroidTileCache = File(osmdroidBasePath, "tiles")
        }
    }

    /** The map keeps its database open for as long as the app lives, so that is closed first. */
    fun clear(context: Context) {
        if (!folder(context).exists()) return
        prepare(context)
        SqlTileWriter().refreshDb()
        folder(context).deleteRecursively()
    }
}

@Composable
private fun rememberMapView(): MapView {
    val context = LocalContext.current
    val isDark = WawasanTheme.colors.isDark
    val map = remember {
        MapFiles.prepare(context)
        MapView(context).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            // One dot of the map would be one dot of the screen, and street names too small to read.
            tilesScaleFactor = (resources.displayMetrics.density * 0.65f).coerceAtLeast(1f)
            controller.setZoom(15.0)
            controller.setCenter(GeoPoint(RESTAURANT_LATITUDE, RESTAURANT_LONGITUDE))
        }
    }
    val empty = MaterialTheme.colorScheme.surfaceVariant.toArgb()
    LaunchedEffect(isDark) {
        map.setTileSource(if (isDark) DarkMapTiles else TileSourceFactory.MAPNIK)
        // Until a part of the map has arrived: a calm ground instead of a pale grid.
        map.overlayManager.tilesOverlay.loadingBackgroundColor = empty
        map.overlayManager.tilesOverlay.loadingLineColor = empty
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose {
            map.onPause()
            map.onDetach()
        }
    }
    return map
}

/** The map with the name of its makers, which OpenStreetMap asks for. */
@Composable
private fun MapSheet(map: MapView, modifier: Modifier) {
    Box(modifier = modifier) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxSize().clipToBounds())
        Text(
            stringResource(R.string.map_credit),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), RoundedCornerShape(topStart = 8.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** The [road] is drawn under the pins. */
@Composable
fun OrderMap(pins: List<MapPin>, road: List<MapPoint>, modifier: Modifier = Modifier) {
    val map = rememberMapView()
    val context = LocalContext.current
    val colors = WawasanTheme.colors
    val markers = remember(map) { HashMap<MapPinKind, Marker>() }
    val line = remember(map) {
        Polyline(map).apply {
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
            isGeodesic = false
            infoWindow = null
        }
    }
    MapSheet(map, modifier)
    // Zoom to fit when a pin appears or disappears, not on every movement: the user may be looking around.
    LaunchedEffect(pins.map { it.kind }) {
        if (pins.size == 1) {
            map.controller.setCenter(pins[0].point.onMap())
        } else if (pins.size > 1) {
            val box = BoundingBox.fromGeoPoints(pins.map { it.point.onMap() })
            map.post { map.zoomToBoundingBox(box.increaseByScale(1.5f), false) }
        }
    }
    LaunchedEffect(road, colors) {
        map.overlays.remove(line)
        if (road.size > 1) {
            line.outlinePaint.color = colors.accentFill.toArgb()
            line.outlinePaint.strokeWidth = 5 * context.resources.displayMetrics.density
            line.setPoints(road.map { it.onMap() })
            map.overlays.add(0, line)
        }
        map.invalidate()
    }
    LaunchedEffect(pins, colors) {
        for (kind in markers.keys - pins.map { it.kind }.toSet()) map.overlays.remove(markers.remove(kind))
        for (pin in pins.sortedBy { it.kind }) {
            val fill = when (pin.kind) {
                MapPinKind.RIDER -> colors.accentFill to colors.onAccentFill
                MapPinKind.VENUE -> VENUE to Color.White
                MapPinKind.RESTAURANT -> RESTAURANT to Color.White
            }
            val marker = markers.getOrPut(pin.kind) {
                Marker(map).apply {
                    position = pin.point.onMap()
                    map.overlays.add(this)
                }
            }
            marker.title = pin.title
            marker.icon = pinPicture(context, pin.kind, fill.first.toArgb(), fill.second.toArgb())
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        }
        map.invalidate()
        // The rider rides to the new place instead of jumping there.
        pins.forEach { pin ->
            val marker = markers.getValue(pin.kind)
            val from = marker.position
            val to = pin.point.onMap()
            if (from == to) return@forEach
            animate(0f, 1f, animationSpec = tween(1_200)) { part, _ ->
                marker.position = GeoPoint(
                    from.latitude + (to.latitude - from.latitude) * part, from.longitude + (to.longitude - from.longitude) * part,
                )
                map.invalidate()
            }
        }
    }
}

private val VENUE = Color(0xFFC62828)
private val RESTAURANT = Color(0xFF4A342A)

private fun MapPoint.onMap() = GeoPoint(latitude, longitude)

/** A round pin with a point below it. The rider is a little larger. */
internal fun pinPicture(context: Context, kind: MapPinKind, fill: Int, ink: Int): Drawable {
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

/** Move the map under a fixed pin, then confirm. */
@Composable
fun MapPickerDialog(latitude: Double?, longitude: Double?, onPick: (Double, Double) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val map = rememberMapView()
            LaunchedEffect(Unit) {
                if (latitude != null && longitude != null) map.controller.setCenter(GeoPoint(latitude, longitude))
            }
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MapSheet(map, Modifier.fillMaxSize())
                    Icon(
                        Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        // The tip of the pin, not its middle, marks the place.
                        modifier = Modifier.size(48.dp).offset(y = (-22).dp),
                    )
                }
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.map_pick_hint), color = MaterialTheme.colorScheme.onBackground)
                    BusyButton(
                        stringResource(R.string.map_pick_confirm),
                        onClick = { map.mapCenter.let { onPick(it.latitude, it.longitude) } },
                    )
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.booking_picker_cancel)) }
                }
            }
        }
    }
}
