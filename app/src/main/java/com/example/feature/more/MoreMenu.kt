package com.example.feature.more

import android.content.Context
import android.content.Intent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.chatWithRestaurant
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.LinkRow
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.OrderRecord
import com.example.domain.model.ordersToCsv
import com.example.ui.theme.WawasanTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MoreMenu(
    isAdmin: Boolean,
    onProfile: () -> Unit,
    onConsolidated: () -> Unit,
    onPaymentAdvice: () -> Unit,
    onClients: () -> Unit,
    onMenuAdmin: () -> Unit,
    onDeletedOrders: () -> Unit,
    onExport: () -> Unit,
    onDiagnostics: () -> Unit,
    onSettings: () -> Unit,
    onHelp: () -> Unit,
) {
    val context = LocalContext.current
    val canAddWidgets = remember { WidgetPinning.isAvailable(context) }
    var hasNoApp by remember { mutableStateOf(false) }
    var isPickingWidget by remember { mutableStateOf(false) }
    if (isPickingWidget) WidgetPickerSheet(onDismiss = { isPickingWidget = false })
    WawasanSurfaceCard(contentPadding = RowCardPadding) {
        val rows = buildList {
            if (!isAdmin) add(R.string.profile_title to onProfile)
            if (isAdmin) {
                add(R.string.consolidated_title to onConsolidated)
                add(R.string.more_payment_advice to onPaymentAdvice)
                add(R.string.nav_clients to onClients)
                add(R.string.menu_admin_title to onMenuAdmin)
                add(R.string.deleted_title to onDeletedOrders)
                add(R.string.more_export to onExport)
                add(R.string.diagnostics_title to onDiagnostics)
            }
            if (canAddWidgets) {
                add(R.string.more_widgets to { if (isAdmin) isPickingWidget = true else WidgetPinning.request(context, HomeWidget.UPCOMING) })
            }
            add(R.string.settings_title to onSettings)
            if (!isAdmin) add(R.string.help_whatsapp to { hasNoApp = !context.chatWithRestaurant() })
            add(R.string.help_title to onHelp)
        }
        rows.forEachIndexed { index, (label, onClick) ->
            if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
            LinkRow(stringResource(label), onClick)
        }
        if (hasNoApp) ErrorNotice(stringResource(R.string.rider_no_app))
    }
}

/** Writes the file inside the app and opens Android's share sheet. */
suspend fun shareOrdersCsv(context: Context, orders: List<OrderRecord>) {
    val file = withContext(Dispatchers.IO) {
        File(File(context.cacheDir, "pdfs").apply { mkdirs() }, "Wawasan_Orders_${CalendarMonth.todayKey()}.csv")
            .apply { writeText(ordersToCsv(orders)) }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/csv")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
