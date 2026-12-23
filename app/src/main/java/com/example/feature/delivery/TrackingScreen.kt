package com.example.feature.delivery

import com.example.core.permissions.PermissionSettings
import com.example.core.permissions.PermissionNotice
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import com.example.core.designsystem.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.data.remote.RiderLocationResponseDto
import com.example.data.repository.AdminActionResult
import com.example.di.AppContainer
import com.example.domain.model.OrderRecord
import com.example.feature.home.OrderTracker
import com.example.feature.home.orderProgress
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import kotlinx.coroutines.delay

private const val POLL_MS = 5_000L

@Composable
fun TrackingScreen(
    order: OrderRecord,
    isAdmin: Boolean,
    container: AppContainer,
    onDelivered: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var tracking by remember { mutableStateOf<RiderLocationResponseDto?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    val sharing by RiderService.state.collectAsStateWithLifecycle()
    val isSharing = sharing.orderId == order.id

    LaunchedEffect(order.id) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                when (val result = container.authedCaller.call { container.operationsApi.riderLocation(order.id, it) }) {
                    is AdminActionResult.Success -> { tracking = result.value; loadError = null }
                    is AdminActionResult.Failure -> loadError = result.message
                }
                delay(POLL_MS)
            }
        }
    }

    var needsLocation by remember { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        needsLocation = granted[Manifest.permission.ACCESS_FINE_LOCATION] != true
        if (!needsLocation) RiderService.start(context, order.id)
    }
    LifecycleResumeEffect(Unit) {
        if (RiderService.hasLocationPermission(context)) needsLocation = false
        onPauseOrDispose {}
    }

    val rider = tracking?.riderLocation?.takeIf { tracking?.live == true }
    val restaurant = stringResource(R.string.tracking_restaurant)
    val venue = stringResource(R.string.tracking_venue)
    val riderTitle = stringResource(R.string.tracking_rider)
    val pins = listOfNotNull(
        MapPin(RESTAURANT_LATITUDE, RESTAURANT_LONGITUDE, restaurant),
        if (order.latitude != null && order.longitude != null) MapPin(order.latitude, order.longitude, venue) else null,
        rider?.let { MapPin(it.lat, it.lng, riderTitle) },
    )

    ToolScreen(
        title = stringResource(R.string.tracking_title),
        subtitle = order.displayClientTitle,
        onBack = onBack,
    ) {
        item {
            OrderMap(pins, Modifier.fillMaxWidth().height(340.dp).clip(MaterialTheme.shapes.large))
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
        loadError?.let { item { ToolMessage(it, isError = true) } }
        orderProgress(order)?.let { item { OrderTracker(it) } }
        item {
            WawasanSurfaceCard {
                Text(order.location, color = MaterialTheme.colorScheme.onSurface)
                if (order.locationDetails.isNotBlank()) ToolMessage(order.locationDetails)
            }
        }
        if (isAdmin && order.canUpdateDeliveryStage) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BusyButton(
                        text = stringResource(if (isSharing) R.string.rider_stop else R.string.rider_start),
                        enabled = isSharing || sharing.orderId == null,
                        onClick = {
                            if (isSharing) {
                                RiderService.stop(context)
                            } else {
                                permissions.launch(
                                    buildList {
                                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            add(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }.toTypedArray(),
                                )
                            }
                        },
                    )
                    // With only an approximate place, or after two refusals, Android asks nothing more.
                    if (needsLocation) PermissionNotice(stringResource(R.string.rider_permission)) { PermissionSettings.openApp(context) }
                    sharing.error?.let { ToolMessage(stringResource(R.string.rider_error, it), isError = true) }
                    OutlinedButton(
                        onClick = {
                            val destination = if (order.latitude != null && order.longitude != null) {
                                "${order.latitude},${order.longitude}"
                            } else {
                                order.location
                            }
                            val uri = Uri.parse("https://www.google.com/maps/dir/?api=1").buildUpon()
                                .appendQueryParameter("destination", destination).build()
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: ActivityNotFoundException) {
                                loadError = context.getString(R.string.tracking_no_maps)
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(stringResource(R.string.tracking_navigate)) }
                    OutlinedButton(
                        onClick = {
                            if (isSharing) RiderService.stop(context)
                            onDelivered()
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(stringResource(R.string.admin_action_delivered)) }
                }
            }
        }
    }
}
