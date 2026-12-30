package com.example.feature.delivery

import android.Manifest
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.core.designsystem.BottomBar
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.RollingText
import com.example.core.designsystem.RoundIconButton
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.ThemeSwitch
import com.example.core.designsystem.failureText
import com.example.core.chatWith
import com.example.core.chatWithRestaurant
import com.example.core.dial
import com.example.core.open
import com.example.core.permissions.PermissionSettings
import com.example.data.remote.RiderLocationDto
import com.example.data.remote.RiderLocationResponseDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.MapPoint
import com.example.data.repository.Road
import com.example.data.repository.asChange
import com.example.di.AppContainer
import com.example.domain.delivery.OtwGroup
import com.example.domain.model.OrderRecord
import com.example.feature.home.OrderTracker
import com.example.feature.home.orderProgress
import com.example.feature.more.ToolMessage
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.FigureSize
import com.example.ui.theme.figure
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
        if (!needsLocation) {
            RiderService.start(context, order)
            BatteryExemption.askOnce(context)
        }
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
    var road by remember { mutableStateOf<Road?>(null) }
    var recentre by remember { mutableIntStateOf(0) }
    // The road from the restaurant, to know how much of it is already ridden.
    var wholeSeconds by remember { mutableStateOf<Double?>(null) }
    val isFinished = order.effectiveDeliveryStage == "delivered"
    val latestRider by rememberUpdatedState(riderPoint)
    LaunchedEffect(venuePoint, isFinished, riderPoint == null) {
        val goal = venuePoint
        if (goal == null || isFinished) {
            road = null
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val from = latestRider
                if (from == null || wholeSeconds == null) {
                    val whole = container.routeRepository.road(Restaurant, goal)
                    wholeSeconds = whole?.seconds
                    if (from == null) road = whole
                }
                if (from != null) road = container.routeRepository.road(from, goal)
                delay(ROAD_MS)
            }
        }
    }

    TrackingPage(
        order = order,
        minutes = road?.minutes?.takeIf { rider != null && !isFinished },
        ridden = ridden(road?.seconds?.takeIf { rider != null }, wholeSeconds),
        message = stringResource(
            when {
                rider != null -> R.string.tracking_live
                isFinished -> R.string.tracking_delivered
                else -> R.string.tracking_waiting
            },
        ),
        failure = loadFailure,
        onBack = onBack,
        onRecentre = { recentre++ },
        map = {
            OrderMap(
                pins, road?.points.orEmpty(), it, foot = MAP_UNDER_SHEET, recentre = recentre,
                moreCredit = "openrouteservice.org by HeiGIT".takeIf { road?.isFromOpenRouteService == true },
            )
        },
    ) {
        if (!isAdmin) {
            val text = stringResource(R.string.tracking_whatsapp_text)
            SoftButton(
                onClick = { noApp = R.string.rider_no_app.takeUnless { context.chatWithRestaurant(text) } },
                modifier = Modifier.fillMaxWidth().testTag("tracking_whatsapp"),
            ) { Text(stringResource(R.string.tracking_whatsapp)) }
            noApp?.let { ErrorNotice(stringResource(it)) }
        }
        if (isAdmin && order.canUpdateDeliveryStage) {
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
                        val text = context.getString(R.string.rider_nearby_text)
                        noApp = R.string.rider_no_app.takeUnless { context.chatWith(whatsappNumber(order.contact), text) }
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

private val MAP_UNDER_SHEET = 28.dp

/** The part of the road that lies behind the rider, from 0 to 1. Half of it while nobody can tell. */
internal fun ridden(left: Double?, whole: Double?): Float =
    if (left == null || whole == null || whole <= 0) 0.5f else (1 - left / whole).toFloat().coerceIn(0f, 1f)

/** The map fills the page; a sheet over its foot says when the food arrives. */
@Composable
internal fun TrackingPage(
    order: OrderRecord,
    minutes: Int?,
    ridden: Float,
    message: String,
    failure: AdminActionResult.Failure?,
    onBack: () -> Unit,
    onRecentre: () -> Unit = {},
    map: @Composable (Modifier) -> Unit,
    controls: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val tallest = maxHeight * 0.62f
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                map(Modifier.fillMaxSize())
                // Above the sheet and the names of the map makers.
                RoundIconButton(
                    Icons.Rounded.MyLocation, stringResource(R.string.tracking_recentre), onRecentre,
                    Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = MAP_UNDER_SHEET + 44.dp).testTag("tracking_recentre"),
                )
            }
            // The map goes on under the round corners of the sheet.
            BottomBar(
                Modifier.layout { measurable, constraints ->
                    val sheet = measurable.measure(constraints)
                    val over = MAP_UNDER_SHEET.roundToPx()
                    layout(sheet.width, sheet.height - over) { sheet.place(0, -over) }
                },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = tallest).verticalScroll(rememberScrollState()).testTag("tracking_sheet"),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (minutes != null) Arrival(minutes) else TrackingState(message)
                    failure?.let { ErrorNotice(failureText(it)) }
                    orderProgress(order)?.let { OrderTracker(it, ridden = ridden) }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Icon(Icons.Outlined.Place, contentDescription = null, tint = WawasanTheme.colors.textMuted)
                        Column(Modifier.weight(1f)) {
                            Text(order.location, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            if (order.locationDetails.isNotBlank()) ToolMessage(order.locationDetails)
                            ToolMessage(order.documentReferenceLabel + " · " + stringResource(R.string.documents_detail_pax_format, order.quantity))
                        }
                    }
                    controls()
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.booking_back), onBack)
            ThemeSwitch()
        }
    }
}

@Composable
private fun TrackingState(message: String) =
    Text(message, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)

@Composable
private fun Arrival(minutes: Int) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    Text(stringResource(R.string.tracking_about), style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RollingText("$minutes", figure(FigureSize.HERO), MaterialTheme.colorScheme.primary, Modifier.alignByBaseline())
        Text(
            pluralStringResource(R.plurals.tracking_minutes, minutes),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.alignByBaseline(),
        )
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
