package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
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
import com.example.feature.lock.AppLock
import com.example.ui.theme.WawasanDarkAccent
import com.example.ui.theme.WawasanDarkBackground
import com.example.ui.theme.WawasanDarkText
import com.example.ui.theme.WawasanDarkTextMuted
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

private const val LOAD_TIMEOUT_MS = 15_000L
private const val MAX_ROWS = 20

internal sealed interface WidgetContent {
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
        val loadedFor = changes.value
        val first = load(context)
        provideContent {
            // For about a minute after an update Glance keeps this session and does not run
            // provideGlance again, so a change in that time has to be loaded here.
            val change by changes.collectAsState()
            var content by remember { mutableStateOf(first) }
            LaunchedEffect(change) { if (change != loadedFor) content = load(context) }
            WidgetBody(content, showNames = !AppLock.isEnabled(context))
        }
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
        private val changes = MutableStateFlow(0)

        suspend fun refresh(context: Context) {
            changes.update { it + 1 }
            UpcomingOrdersWidget().updateAll(context)
        }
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
internal fun WidgetBody(content: WidgetContent, showNames: Boolean) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WawasanDarkBackground)
            .cornerRadius(20.dp)
            .padding(16.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                context.getString(R.string.widget_title),
                maxLines = 1,
                style = style(WawasanDarkAccent, 16, bold = true),
                modifier = GlanceModifier.defaultWeight(),
            )
            Image(ImageProvider(R.drawable.batik_widget), contentDescription = null, modifier = GlanceModifier.width(96.dp).height(42.dp))
        }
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
                items(content.orders, itemId = { it.id.hashCode().toLong() }) { order ->
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clickable(
                                actionStartActivity(
                                    Intent(context, MainActivity::class.java)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        .putExtra(MainActivity.EXTRA_ORDER_ID, order.id),
                                ),
                            ),
                    ) {
                        // Anyone can see the home screen; with the app lock on, it must not name clients.
                        val title = if (showNames) order.displayClientTitle else context.getString(R.string.widget_order)
                        Text(title, maxLines = 1, style = style(WawasanDarkText, 14, bold = true))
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
