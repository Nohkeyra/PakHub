package com.example.feature.delivery

import java.io.File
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.feature.more.BusyButton
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker

data class MapPin(val latitude: Double, val longitude: Double, val title: String)

/** The restaurant in Presint 2, as in `src/lib/riderTracking.ts`. */
const val RESTAURANT_LATITUDE = 2.92841
const val RESTAURANT_LONGITUDE = 101.68728

@Composable
private fun rememberMapView(): MapView {
    val context = LocalContext.current
    val map = remember {
        // OpenStreetMap asks every app to identify itself.
        Configuration.getInstance().apply {
            userAgentValue = BuildConfig.APPLICATION_ID
            // Otherwise the map keeps its pictures in the phone's shared storage once the app may write there.
            osmdroidBasePath = File(context.cacheDir, "map")
            osmdroidTileCache = File(osmdroidBasePath, "tiles")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            overlays.add(CopyrightOverlay(context))
            controller.setZoom(15.0)
            controller.setCenter(GeoPoint(RESTAURANT_LATITUDE, RESTAURANT_LONGITUDE))
        }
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

@Composable
fun OrderMap(pins: List<MapPin>, modifier: Modifier = Modifier) {
    val map = rememberMapView()
    AndroidView(factory = { map }, modifier = modifier.clipToBounds())
    // Zoom to fit when a pin appears or disappears, not on every movement: the user may be looking around.
    LaunchedEffect(pins.map { it.title }) {
        if (pins.size == 1) {
            map.controller.setCenter(GeoPoint(pins[0].latitude, pins[0].longitude))
        } else if (pins.size > 1) {
            val box = BoundingBox.fromGeoPoints(pins.map { GeoPoint(it.latitude, it.longitude) })
            map.post { map.zoomToBoundingBox(box.increaseByScale(1.4f), false) }
        }
    }
    LaunchedEffect(pins) {
        map.overlays.removeAll { it is Marker }
        pins.forEach { pin ->
            map.overlays.add(
                Marker(map).apply {
                    position = GeoPoint(pin.latitude, pin.longitude)
                    title = pin.title
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                },
            )
        }
        map.invalidate()
    }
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
                    AndroidView(factory = { map }, modifier = Modifier.fillMaxSize().clipToBounds())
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
