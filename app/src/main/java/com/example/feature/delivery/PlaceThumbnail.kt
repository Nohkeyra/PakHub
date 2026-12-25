package com.example.feature.delivery

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.repository.MapPoint
import com.example.ui.theme.WawasanTheme
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.maps.Style
import org.maplibre.geojson.FeatureCollection
import org.maplibre.android.snapshotter.MapSnapshotter

/** A small picture of the chosen place. Without the network the pin stands on plain ground. */
@Composable
fun PlaceThumbnail(point: MapPoint, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = if (WawasanTheme.colors.isDark) MapColors.DARK else MapColors.LIGHT
    var picture by remember(point, colors) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(point, colors) { if (hasMaps(context)) picture = takePicture(context, point, colors) }
    Box(modifier.background(colors.ground), contentAlignment = Alignment.Center) {
        picture?.let { Image(it.asImageBitmap(), contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        // The point of the pin, and not its middle, is on the place.
        Icon(Icons.Rounded.Place, contentDescription = null, Modifier.offset(y = (-12).dp).size(28.dp), tint = MaterialTheme.colorScheme.error)
    }
}

private suspend fun takePicture(context: Context, point: MapPoint, colors: MapColors): Bitmap? {
    MapLibre.getInstance(context)
    val lit = LitBuildings[point]
    val near = MapView3d(zoom = 16.6, tilt = 45.0, bearing = 0.0, width = SIDE.toDouble(), height = SIDE.toDouble())
    val zoom = if (lit == null) near.zoom else MapPlaces.zoomFor(point, lit, near, space = SIDE / 2.0).coerceAtLeast(FARTHEST)
    val camera = CameraPosition.Builder().target(point.onMap()).zoom(zoom).tilt(near.tilt).build()
    val options = MapSnapshotter.Options(SIDE, SIDE)
        .withPixelRatio(context.resources.displayMetrics.density)
        .withStyleBuilder(Style.Builder().fromJson(quietStyle(colors.style(context), lit)))
        .withCameraPosition(camera)
        .withLogo(false)
        .withAttribution(false)
    return suspendCancellableCoroutine { answer ->
        val photographer = MapSnapshotter(context, options)
        answer.invokeOnCancellation { photographer.cancel() }
        photographer.start({ if (answer.isActive) answer.resume(it.bitmap) }, { if (answer.isActive) answer.resume(null) })
    }
}

/** Names would be cut off at this size. */
internal fun quietStyle(style: String, lit: Building?): String {
    val json = JSONObject(style)
    val layers = json.getJSONArray("layers")
    json.put("layers", JSONArray((0 until layers.length()).map(layers::getJSONObject).filter { it.getString("type") != "symbol" }))
    if (lit != null) json.getJSONObject("sources").getJSONObject(CHOSEN).put("data", JSONObject(FeatureCollection.fromFeatures(lit.asFeatures()).toJson()))
    return json.toString()
}

private const val SIDE = 80
private const val FARTHEST = 15.0
