package com.example.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.WawasanApplication
import com.example.data.repository.OrderStreamResult
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.ui.theme.WawasanDarkAccent
import com.example.ui.theme.WawasanDarkBackground
import com.example.ui.theme.WawasanDarkText
import com.example.ui.theme.WawasanDarkTextMuted
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

private const val LOAD_TIMEOUT_MS = 15_000L
private const val MAX_ROWS = 20

private sealed interface WidgetContent {
    data object SignedOut : WidgetContent
    data object Failed : WidgetContent
    data class Orders(val orders: List<OrderRecord>) : WidgetContent
}

/** Orders still to come: every order for an admin, the customer's own orders otherwise. */
fun upcomingOrders(orders: List<OrderRecord>, today: String): List<OrderRecord> = orders
    .filter { it.eventDateKey >= today && it.status !in FINISHED && it.effectiveDeliveryStage != "delivered" }
    .sortedWith(compareBy({ it.eventDateKey }, { it.time }))
    .take(MAX_ROWS)

private val FINISHED = setOf(
    OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.CANCEL_REQUESTED, OrderStatus.DELIVERED, OrderStatus.COMPLETED,
)

class UpcomingOrdersWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val content = load(context)
        provideContent { WidgetBody(content) }
    }

    private suspend fun load(context: Context): WidgetContent {
        val user = Firebase.auth.currentUser ?: return WidgetContent.SignedOut
        return try {
            withTimeout(LOAD_TIMEOUT_MS) {
                val isAdmin = user.getIdToken(false).await().claims["admin"] == true
                val repository = (context.applicationContext as WawasanApplication).appContainer.orderRepository
                when (val result = repository.observeOrders(user.uid, isAdmin).first()) {
                    is OrderStreamResult.Success -> {
                        WidgetContent.Orders(upcomingOrders(result.orders, CalendarMonth.todayKey()))
                    }
                    is OrderStreamResult.Failure -> WidgetContent.Failed
                }
            }
        } catch (_: TimeoutCancellationException) {
            WidgetContent.Failed
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            WidgetContent.Failed
        }
    }

    companion object {
        suspend fun refresh(context: Context) = UpcomingOrdersWidget().updateAll(context)
    }
}

class UpcomingOrdersWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UpcomingOrdersWidget()
}

private fun style(color: Color, size: Int, bold: Boolean = false) = TextStyle(
    color = ColorProvider(color),
    fontSize = size.sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
)

@Composable
private fun WidgetBody(content: WidgetContent) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WawasanDarkBackground)
            .cornerRadius(20.dp)
            .padding(16.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Text(context.getString(R.string.widget_title), style = style(WawasanDarkAccent, 16, bold = true))
        Spacer(GlanceModifier.height(8.dp))
        val message = when (content) {
            WidgetContent.SignedOut -> R.string.widget_signed_out
            WidgetContent.Failed -> R.string.widget_failed
            is WidgetContent.Orders -> if (content.orders.isEmpty()) R.string.widget_empty else null
        }
        if (message != null) {
            Text(context.getString(message), style = style(WawasanDarkTextMuted, 14))
        } else if (content is WidgetContent.Orders) {
            LazyColumn {
                items(content.orders) { order ->
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clickable(actionStartActivity<MainActivity>()),
                    ) {
                        Text(order.displayClientTitle, maxLines = 1, style = style(WawasanDarkText, 14, bold = true))
                        Text(
                            "${order.displayEventDate} ${order.time} · ${order.quantity} pax",
                            maxLines = 1,
                            style = style(WawasanDarkTextMuted, 13),
                        )
                    }
                }
            }
        }
    }
}
