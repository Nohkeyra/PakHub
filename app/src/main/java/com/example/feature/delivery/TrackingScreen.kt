package com.example.feature.delivery

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.failureText
import com.example.core.dial
import com.example.core.open
import com.example.core.permissions.PermissionSettings
import com.example.data.remote.RiderLocationDto
import com.example.data.remote.RiderLocationResponseDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.MapPoint
import com.example.data.repository.asChange
import com.example.di.AppContainer
import com.example.domain.delivery.OtwGroup
import com.example.domain.model.OrderRecord
import com.example.feature.home.OrderTracker
import com.example.feature.home.orderProgress
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val POLL_MS = 5_000L
private const val ROAD_MS = 30_000L
private val Restaurant = MapPoint(RESTAURANT_LATITUDE, RESTAURANT_LONGITUDE)

@Composable
fun TrackingScreen(
    order: OrderRecord,
    orders: List<OrderRecord>,
    isAdmin: Boolean,
    container: AppContainer,
    onDelivered: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var tracking by remember { mutableStateOf<RiderLocationResponseDto?>(null) }
    var loadFailure by remember { mutableStateOf<AdminActionResult.Failure?>(null) }
    val sharing by RiderService.state.collectAsStateWithLifecycle()
    val isSharing = sharing.orderId == order.id

    var refresh by remember { mutableIntStateOf(0) }
    var isBusy by remember { mutableStateOf(false) }
    var actionFailure by remember { mutableStateOf<AdminActionResult.Failure?>(null) }
    var noApp by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(order.id, refresh) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                when (val result = container.authedCaller.call { container.operationsApi.riderLocation(order.id, it) }) {
                    is AdminActionResult.Success -> { tracking = result.value; loadFailure = null }
                    is AdminActionResult.Failure -> loadFailure = result
                }
                delay(POLL_MS)
            }
        }
    }

    var needsLocation by remember { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        needsLocation = granted[Manifest.permission.ACCESS_FINE_LOCATION] != true
        if (!needsLocation) RiderService.start(context, order)
    }
    LifecycleResumeEffect(Unit) {
        if (RiderService.hasLocationPermission(context)) needsLocation = false
        onPauseOrDispose {}
    }

    var isAutomatic by remember { mutableStateOf(AutoDelivered.isOn(context)) }
    fun share() = permissions.launch(
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray(),
    )

    val rider = tracking?.riderLocation?.takeIf { tracking?.live == true }
    val restaurant = stringResource(R.string.tracking_restaurant)
    val venue = stringResource(R.string.tracking_venue)
    val riderTitle = stringResource(R.string.tracking_rider)
    val riderPoint = rider?.let { MapPoint(it.lat, it.lng) }
    val venuePoint by produceState(
        if (order.latitude != null && order.longitude != null) MapPoint(order.latitude, order.longitude) else null, order.id,
    ) { if (value == null) value = container.routeRepository.find(order.location) }
    val pins = listOfNotNull(
        MapPin(MapPinKind.RESTAURANT, Restaurant, restaurant),
        venuePoint?.let { MapPin(MapPinKind.VENUE, it, venue) },
        riderPoint?.let { MapPin(MapPinKind.RIDER, it, riderTitle) },
    )
    var road by remember { mutableStateOf(emptyList<MapPoint>()) }
    val isFinished = order.effectiveDeliveryStage == "delivered"
    val latestRider by rememberUpdatedState(riderPoint)
    LaunchedEffect(venuePoint, isFinished, riderPoint == null) {
        val goal = venuePoint
        if (goal == null || isFinished) {
            road = emptyList()
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                road = container.routeRepository.road(latestRider ?: Restaurant, goal).orEmpty()
                delay(ROAD_MS)
            }
        }
    }

    ToolScreen(
        title = stringResource(R.string.tracking_title),
        subtitle = order.displayClientTitle,
        onBack = onBack,
    ) {
        item {
            OrderMap(pins, road, Modifier.fillMaxWidth().height(340.dp).clip(MaterialTheme.shapes.large))
        }
        item {
            ToolMessage(
                stringResource(
                    when {
                        rider != null -> R.string.tracking_live
                        order.effectiveDeliveryStage == "delivered" -> R.string.tracking_delivered
                        else -> R.string.tracking_waiting
                    },
                ),
            )
        }
        loadFailure?.let { item { ToolMessage(failureText(it), isError = true) } }
        orderProgress(order)?.let { item { OrderTracker(it) } }
        item {
            WawasanSurfaceCard {
                Text(order.location, color = MaterialTheme.colorScheme.onSurface)
                if (order.locationDetails.isNotBlank()) ToolMessage(order.locationDetails)
            }
        }
        if (isAdmin && order.canUpdateDeliveryStage) {
            item {
                fun run(task: suspend () -> AdminActionResult.Failure?) {
                    isBusy = true
                    actionFailure = null
                    noApp = null
                    scope.launch {
                        actionFailure = task()
                        isBusy = false
                        refresh++
                    }
                }
                val session = tracking?.session?.takeIf { it.active }
                RiderControls(
                    order = order,
                    state = RiderControlsState(
                        group = if (tracking?.otwBatchId == null) OtwGroup.of(order, orders) else emptyList(),
                        isSharing = isSharing,
                        isSharingOther = sharing.orderId != null && !isSharing,
                        endsAt = session?.let { RiderService.millis(it.expiresAt) },
                        needsLocation = needsLocation,
                        isNearby = rider != null && isNearby(rider, order),
                        isBusy = isBusy,
                        isAutomatic = isAutomatic,
                        failure = actionFailure ?: sharing.failure,
                        problem = noApp ?: R.string.rider_no_gps.takeIf { sharing.noGps },
                    ),
                    actions = RiderActions(
                        onLeave = {
                            run {
                                val result = container.authedCaller.call { container.operationsApi.startOtw(order.id, it) }
                                // The phone knows that it has arrived only while it shares its position.
                                if (result is AdminActionResult.Success && isAutomatic && order.latitude != null && !isSharing) share()
                                (result as? AdminActionResult.Failure)?.asChange()
                            }
                        },
                        onShare = ::share,
                        onStop = { RiderService.stop(context) },
                        onExtend = { session?.let { run { RiderService.extend(container, order.id, it.id) } } },
                        onNavigate = {
                            val destination = if (order.latitude != null && order.longitude != null) {
                                "${order.latitude},${order.longitude}"
                            } else {
                                order.location
                            }
                            val uri = Uri.parse("https://www.google.com/maps/dir/?api=1").buildUpon()
                                .appendQueryParameter("destination", destination).build()
                            noApp = R.string.tracking_no_maps.takeUnless { context.open(Intent.ACTION_VIEW, uri) }
                        },
                        onCall = {
                            noApp = R.string.rider_no_app.takeUnless { context.dial(order.contact) }
                        },
                        onNearby = {
                            val uri = Uri.parse("https://wa.me/${whatsappNumber(order.contact)}").buildUpon()
                                .appendQueryParameter("text", context.getString(R.string.rider_nearby_text)).build()
                            noApp = R.string.rider_no_app.takeUnless { context.open(Intent.ACTION_VIEW, uri) }
                        },
                        onDelivered = {
                            if (isSharing) RiderService.stop(context)
                            onDelivered()
                        },
                        onAutomatic = { on ->
                            AutoDelivered.set(context, on)
                            isAutomatic = on
                        },
                        onAllowLocation = { PermissionSettings.openApp(context) },
                    ),
                )
            }
        }
    }
}

private const val NEARBY_M = 200f

private fun isNearby(rider: RiderLocationDto, order: OrderRecord): Boolean {
    if (order.latitude == null || order.longitude == null) return false
    val distance = FloatArray(1)
    Location.distanceBetween(rider.lat, rider.lng, order.latitude, order.longitude, distance)
    return distance[0] <= NEARBY_M
}

/** Malaysian numbers are written with a leading 0; WhatsApp wants the country code. */
internal fun whatsappNumber(contact: String): String {
    val digits = contact.filter(Char::isDigit)
    return if (digits.startsWith("0")) "6$digits" else digits
}
