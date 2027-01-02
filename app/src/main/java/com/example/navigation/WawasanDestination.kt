package com.example.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

sealed class WawasanDestination(val route: String) {
    data object Dashboard : WawasanDestination(ROUTE_DASHBOARD)
    data object Booking : WawasanDestination(ROUTE_BOOKING)
    data object Documents : WawasanDestination(ROUTE_DOCUMENTS)
    data object Calendar : WawasanDestination(ROUTE_CALENDAR)
    data object Profile : WawasanDestination(ROUTE_PROFILE)
    data object Consolidated : WawasanDestination(ROUTE_CONSOLIDATED)
    data object MenuAdmin : WawasanDestination(ROUTE_MENU_ADMIN)
    data object Diagnostics : WawasanDestination(ROUTE_DIAGNOSTICS)
    data object Clients : WawasanDestination(ROUTE_CLIENTS)
    data object More : WawasanDestination(ROUTE_MORE)
    data object Settings : WawasanDestination(ROUTE_SETTINGS)
    data object Conflicts : WawasanDestination(ROUTE_CONFLICTS)
    data object Inbox : WawasanDestination(ROUTE_INBOX)
    data object Help : WawasanDestination(ROUTE_HELP)
    data object Kitchen : WawasanDestination(ROUTE_KITCHEN)
    data object Debts : WawasanDestination(ROUTE_DEBTS)
    data object PaymentAdvice : WawasanDestination(ROUTE_PAYMENT_ADVICE)
    data object DeletedOrders : WawasanDestination(ROUTE_DELETED_ORDERS)
    data object SelfTest : WawasanDestination(ROUTE_SELF_TEST)

    companion object {
        const val ROUTE_DASHBOARD = "dashboard"
        const val ROUTE_BOOKING = "booking"
        const val ROUTE_DOCUMENTS = "documents"
        const val ROUTE_CALENDAR = "calendar"
        const val ROUTE_PROFILE = "profile"
        const val ROUTE_CONSOLIDATED = "consolidated"
        const val ROUTE_MENU_ADMIN = "menu_admin"
        const val ROUTE_DIAGNOSTICS = "diagnostics"
        const val ARG_ORDER_ID = "orderId"
        const val ROUTE_PRICING = "pricing"
        const val ROUTE_TRACKING = "tracking"
        const val ROUTE_REVISIONS = "revisions"
        const val ROUTE_MESSAGE = "message"
        const val ROUTE_CLIENTS = "clients"
        const val ROUTE_MORE = "more"
        const val ROUTE_SETTINGS = "settings"
        const val ROUTE_CONFLICTS = "conflicts"
        const val ROUTE_INBOX = "inbox"
        const val ROUTE_HELP = "help"
        const val ROUTE_KITCHEN = "kitchen"
        const val ROUTE_DEBTS = "debts"
        const val ROUTE_PAYMENT_ADVICE = "payment_advice"
        const val ROUTE_DELETED_ORDERS = "deleted_orders"
        const val ROUTE_SELF_TEST = "self_test"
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
        labelResId = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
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
        destination = WawasanDestination.Calendar,
        labelResId = R.string.nav_calendar,
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_calendar",
    ),
    TopLevelNavItem(
        destination = WawasanDestination.More,
        labelResId = R.string.nav_more,
        selectedIcon = Icons.Filled.Menu,
        unselectedIcon = Icons.Outlined.Menu,
        testTag = "nav_more",
    ),
)
