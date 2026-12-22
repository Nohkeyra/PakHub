package com.example.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

sealed class WawasanDestination(val route: String) {
    data object Dashboard : WawasanDestination(ROUTE_DASHBOARD)
    data object Booking : WawasanDestination(ROUTE_BOOKING)
    data object Documents : WawasanDestination(ROUTE_DOCUMENTS)
    data object Clients : WawasanDestination(ROUTE_CLIENTS)
    data object Settings : WawasanDestination(ROUTE_SETTINGS)
    data object PaymentAdvice : WawasanDestination(ROUTE_PAYMENT_ADVICE)

    companion object {
        const val ROUTE_DASHBOARD = "dashboard"
        const val ROUTE_BOOKING = "booking"
        const val ROUTE_DOCUMENTS = "documents"
        const val ROUTE_CLIENTS = "clients"
        const val ROUTE_SETTINGS = "settings"
        const val ROUTE_PAYMENT_ADVICE = "payment_advice"
    }
}

data class TopLevelNavItem(
    val destination: WawasanDestination,
    @StringRes val labelResId: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

val topLevelNavItems: List<TopLevelNavItem> = listOf(
    TopLevelNavItem(
        destination = WawasanDestination.Dashboard,
        labelResId = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard",
    ),
    TopLevelNavItem(
        destination = WawasanDestination.Booking,
        labelResId = R.string.nav_booking,
        selectedIcon = Icons.Filled.RestaurantMenu,
        unselectedIcon = Icons.Outlined.RestaurantMenu,
        testTag = "nav_booking",
    ),
    TopLevelNavItem(
        destination = WawasanDestination.Documents,
        labelResId = R.string.nav_documents,
        selectedIcon = Icons.Filled.Description,
        unselectedIcon = Icons.Outlined.Description,
        testTag = "nav_documents",
    ),
    TopLevelNavItem(
        destination = WawasanDestination.Clients,
        labelResId = R.string.nav_clients,
        selectedIcon = Icons.Filled.Business,
        unselectedIcon = Icons.Outlined.Business,
        testTag = "nav_clients",
    ),
    TopLevelNavItem(
        destination = WawasanDestination.Settings,
        labelResId = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
    ),
)
