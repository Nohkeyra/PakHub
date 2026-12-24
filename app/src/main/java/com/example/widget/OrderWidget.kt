package com.example.widget

import android.appwidget.AppWidgetManager
import android.graphics.RectF
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.navigation.AppPlace
import com.example.R
import com.example.core.localization.localized
import com.example.domain.calendar.CalendarMonth
import com.example.ui.theme.WawasanDarkAccent
import com.example.ui.theme.WawasanDarkBackground
import com.example.ui.theme.WawasanDarkBorder
import com.example.ui.theme.WawasanDarkError
import com.example.ui.theme.WawasanDarkText
import com.example.ui.theme.WawasanDarkTextMuted
import com.example.ui.theme.WawasanLightAccent
import com.example.ui.theme.WawasanLightBorder
import com.example.ui.theme.WawasanLightError
import com.example.ui.theme.WawasanLightText
import com.example.ui.theme.WawasanLightTextMuted

abstract class OrderWidget(private val kind: WidgetKind) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // With nothing known yet, the widget keeps its last picture until the orders are read.
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val first = OrderWidgets.current(context) ?: OrderWidgets.load(context)
        val firstScene = sceneFor(context, WidgetLooks.get(context, widgetId, kind))
        provideContent {
            // For about a minute after an update Glance keeps this session and does not run
            // provideGlance again, so a change in that time has to be loaded here.
            val change by OrderWidgets.changes.collectAsState()
            val isLoading by OrderWidgets.isLoading.collectAsState()
            var view by remember { mutableStateOf(first) }
            var look by remember { mutableStateOf(WidgetLooks.get(context, widgetId, kind)) }
            var scene by remember { mutableStateOf(firstScene) }
            LaunchedEffect(change) {
                look = WidgetLooks.get(context, widgetId, kind)
                scene = sceneFor(context, look)
                OrderWidgets.current(context)?.let { view = it }
                view = OrderWidgets.load(context)
            }
            WidgetScreen(kind, view, look, isLoading, CalendarMonth.todayKey(), scene, widgetId)
        }
    }

    private suspend fun sceneFor(context: Context, look: WidgetLook): WallpaperScene? =
        if (look.style == WidgetStyle.FROSTED) WidgetWallpaper.scene(context) else null
}

class UpcomingOrdersWidget : OrderWidget(WidgetKind.UPCOMING)
class RespondWidget : OrderWidget(WidgetKind.RESPOND)
class SetPriceWidget : OrderWidget(WidgetKind.SET_PRICE)

abstract class OrderWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        WidgetLooks.delete(context, appWidgetIds)
    }
}

class UpcomingOrdersWidgetReceiver : OrderWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UpcomingOrdersWidget()
}

class RespondWidgetReceiver : OrderWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RespondWidget()
}

class SetPriceWidgetReceiver : OrderWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SetPriceWidget()
}

class RefreshWidgets : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        OrderWidgets.refresh(context)
}

private class WidgetColors(
    val text: Color,
    val muted: Color,
    val accent: Color,
    val late: Color,
    val line: Color,
    /** By opacity. */
    val shells: Map<Int, Int>,
    val panels: Map<Int, Int>,
    @DrawableRes val glassShell: Int,
    @DrawableRes val glassPanel: Int,
    @DrawableRes val mark: Int,
    @DrawableRes val header: Int,
)

private val Dark = WidgetColors(
    WawasanDarkText, WawasanDarkTextMuted, WawasanDarkAccent, WawasanDarkError, WawasanDarkBorder,
    mapOf(100 to R.drawable.widget_shell_dark, 85 to R.drawable.widget_shell_dark_85, 70 to R.drawable.widget_shell_dark_70),
    mapOf(100 to R.drawable.widget_panel_dark, 85 to R.drawable.widget_panel_dark_85, 70 to R.drawable.widget_panel_dark_70),
    R.drawable.widget_glass_shell_dark, R.drawable.widget_glass_panel_dark, R.drawable.widget_rm_dark, R.drawable.widget_header_dark,
)
private val Light = WidgetColors(
    WawasanLightText, WawasanLightTextMuted, WawasanLightAccent, WawasanLightError, WawasanLightBorder,
    mapOf(100 to R.drawable.widget_shell_light, 85 to R.drawable.widget_shell_light_85, 70 to R.drawable.widget_shell_light_70),
    mapOf(100 to R.drawable.widget_panel_light, 85 to R.drawable.widget_panel_light_85, 70 to R.drawable.widget_panel_light_70),
    R.drawable.widget_glass_shell_light, R.drawable.widget_glass_panel_light, R.drawable.widget_rm_light, R.drawable.widget_header_light,
)

/** The gold header ends in embers at night, as the panels of the app do. The ink on it is the same in both themes. */
private val HeaderInk = WawasanDarkBackground

/** Below this width there is room for one order only. */
private val COMPACT = 200.dp
private val SHORT_TITLE = 260.dp

private fun style(color: Color, size: Int, bold: Boolean = false, align: TextAlign? = null) = TextStyle(
    color = ColorProvider(color),
    fontSize = size.sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    textAlign = align,
)

/** Between the edge of the widget and its header. */
internal const val WidgetPadding = 12

@Composable
private fun GlanceModifier.shell(
    colors: WidgetColors, look: WidgetLook, scene: WallpaperScene?, widgetId: Int, isDark: Boolean,
): GlanceModifier {
    val picture = when {
        look.style == WidgetStyle.FROSTED && scene != null -> frosted(scene, widgetId, isDark)
        look.style == WidgetStyle.SOLID -> ImageProvider(colors.shells.getValue(look.opacity))
        else -> ImageProvider(colors.glassShell)
    }
    return background(picture).cornerRadius(24.dp)
}

@Composable
private fun frosted(scene: WallpaperScene, widgetId: Int, isDark: Boolean): ImageProvider {
    val context = LocalContext.current
    val size = LocalSize.current
    val position = WidgetLooks.position(context, widgetId)
    return remember(scene, size, position, isDark) {
        val density = context.resources.displayMetrics.density
        val screenWidth = context.resources.displayMetrics.widthPixels
        // The scene has the shape of the whole screen, system bars included.
        val screenHeight = screenWidth * scene.height / scene.width
        val width = size.width.value * density
        val height = size.height.value * density
        val left = position?.x?.toFloat() ?: ((screenWidth - width) / 2)
        val top = position?.y?.toFloat() ?: ((screenHeight - height) / 2)
        ImageProvider(FrostedGlass.paint(scene, screenWidth, screenHeight, RectF(left, top, left + width, top + height), density, isDark))
    }
}

private fun GlanceModifier.panel(colors: WidgetColors, look: WidgetLook) = when (look.style) {
    WidgetStyle.SOLID -> background(ImageProvider(colors.panels.getValue(look.opacity))).cornerRadius(12.dp)
    WidgetStyle.GLASS -> background(ImageProvider(colors.glassPanel)).cornerRadius(12.dp)
    // One sheet of glass; a second layer would only hide it.
    WidgetStyle.FROSTED -> this
}

private fun open(context: Context, change: Intent.() -> Unit = {}) =
    actionStartActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).apply(change))

private fun openOrder(context: Context, id: String) = open(context) { putExtra(MainActivity.EXTRA_ORDER_ID, id) }

@Composable
internal fun WidgetScreen(
    kind: WidgetKind,
    view: WidgetView,
    chosen: WidgetLook,
    isLoading: Boolean,
    today: String,
    scene: WallpaperScene? = null,
    widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
) {
    // Without a picture of the wallpaper the frosted glass is plain glass.
    val look = if (chosen.style == WidgetStyle.FROSTED && scene == null) chosen.copy(style = WidgetStyle.GLASS) else chosen
    val base = LocalContext.current
    val context = base.localized(view.language)
    val colors = if (view.isDark) Dark else Light
    val content = view.content
    val isAllowed = content is WidgetContent.Orders && (kind == WidgetKind.UPCOMING || content.isAdmin)
    val list = if (isAllowed) {
        widgetList(context, kind, (content as WidgetContent.Orders).orders, today, view.isPrivate, look, LocalSize.current.width < SHORT_TITLE)
    } else {
        null
    }
    Column(
        modifier = GlanceModifier.fillMaxSize().shell(colors, look, scene, widgetId, view.isDark).padding(WidgetPadding.dp),
    ) {
        WidgetHeader(
            context = context,
            colors = colors,
            widgetId = widgetId,
            kind = kind,
            count = list?.total?.takeIf { kind != WidgetKind.UPCOMING } ?: 0,
            note = when {
                isLoading -> R.string.widget_loading
                (content as? WidgetContent.Orders)?.isOld == true -> R.string.widget_old
                else -> null
            },
        )
        Spacer(GlanceModifier.height(8.dp))
        when {
            list == null -> WidgetMessage(
                context,
                colors,
                look,
                when (content) {
                    WidgetContent.SignedOut -> R.string.widget_signed_out
                    WidgetContent.Failed -> R.string.widget_failed
                    is WidgetContent.Orders -> R.string.widget_admin_only
                },
            )
            list.rows.isEmpty() -> WidgetMessage(
                context,
                colors,
                look,
                when (kind) {
                    WidgetKind.UPCOMING -> R.string.widget_empty
                    WidgetKind.RESPOND -> R.string.widget_respond_empty
                    WidgetKind.SET_PRICE -> R.string.widget_price_empty
                },
                canBook = kind == WidgetKind.UPCOMING && content is WidgetContent.Orders && !content.isAdmin,
            )
            LocalSize.current.width < COMPACT -> OneOrder(context, kind, colors, look, list)
            else -> Box(GlanceModifier.fillMaxSize().panel(colors, look)) {
                LazyColumn(GlanceModifier.fillMaxSize()) {
                    itemsIndexed(list.rows, itemId = { _, row -> row.orderId.hashCode().toLong() }) { index, row ->
                        Column(GlanceModifier.fillMaxWidth()) {
                            if (index > 0) {
                                Divider(colors, start = if (row.isSameDay && kind != WidgetKind.SET_PRICE) 68.dp else 12.dp)
                            }
                            OrderRow(context, kind, colors, look, row, isFirst = index == 0)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetHeader(context: Context, colors: WidgetColors, widgetId: Int, kind: WidgetKind, count: Int, note: Int?) {
    val width = LocalSize.current.width
    val title = when (kind) {
        WidgetKind.UPCOMING -> if (width < SHORT_TITLE) R.string.widget_upcoming_short else R.string.widget_upcoming
        WidgetKind.RESPOND -> R.string.widget_respond
        WidgetKind.SET_PRICE -> R.string.widget_price
    }
    Box(
        modifier = GlanceModifier.fillMaxWidth().height(48.dp).background(ImageProvider(colors.header)).cornerRadius(12.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        // The batik fades out towards the title by itself.
        Image(
            ImageProvider(R.drawable.widget_header_batik),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.width(minOf(200.dp, width - 24.dp)).height(48.dp),
        )
        Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                GlanceModifier.defaultWeight().fillMaxHeight().padding(start = 8.dp)
                    .clickable(open(context) { putExtra(MainActivity.EXTRA_WIDGET_ID, widgetId) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (width >= COMPACT) {
                    Image(ImageProvider(R.drawable.widget_header_logo), contentDescription = null, modifier = GlanceModifier.size(40.dp))
                }
                Spacer(GlanceModifier.width(8.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(context.getString(title), maxLines = 1, style = style(HeaderInk, if (note == null) 16 else 14, bold = true))
                        if (count > 0 && width >= COMPACT) {
                            Spacer(GlanceModifier.width(8.dp))
                            Box(
                                GlanceModifier.height(20.dp).background(ImageProvider(R.drawable.widget_count)).padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(if (count > 99) "99+" else "$count", style = style(WawasanDarkAccent, 12, bold = true))
                            }
                        }
                    }
                    if (note != null) Text(context.getString(note), maxLines = 1, style = style(HeaderInk, 12))
                }
            }
            Box(GlanceModifier.size(48.dp).clickable(actionRunCallback<RefreshWidgets>()), contentAlignment = Alignment.Center) {
                Image(
                    ImageProvider(R.drawable.widget_refresh),
                    contentDescription = context.getString(R.string.widget_refresh),
                    modifier = GlanceModifier.size(36.dp),
                )
            }
        }
    }
}

@Composable
private fun OrderRow(context: Context, kind: WidgetKind, colors: WidgetColors, look: WidgetLook, row: WidgetRow, isFirst: Boolean) {
    // Without the time the day alone is the figure to read.
    val hasTime = kind != WidgetKind.SET_PRICE && look.showTime
    val isBigDay = kind != WidgetKind.SET_PRICE && !look.showTime
    val topColor = when {
        row.isLate -> colors.late
        kind == WidgetKind.UPCOMING && isFirst -> colors.accent
        hasTime -> colors.muted
        else -> colors.text
    }
    val bottomColor = when {
        row.isLate -> colors.late
        hasTime -> colors.text
        else -> colors.muted
    }
    Row(
        GlanceModifier.fillMaxWidth().height(56.dp).clickable(openOrder(context, row.orderId)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(GlanceModifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (row.top.isNotEmpty()) {
                Text(row.top, maxLines = 1, style = style(topColor, if (isBigDay) 16 else 12, bold = true, align = TextAlign.Center))
            }
            if (row.bottom.isNotEmpty()) {
                Text(row.bottom, maxLines = 1, style = style(bottomColor, 12, bold = hasTime, align = TextAlign.Center))
            }
        }
        Spacer(GlanceModifier.width(8.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(row.title, maxLines = 1, style = style(colors.text, 14, bold = true))
            if (row.detail.isNotEmpty()) {
                Text(row.detail, maxLines = 1, style = style(if (row.isLate) colors.late else colors.muted, 12))
            }
        }
        if (kind == WidgetKind.SET_PRICE) {
            Spacer(GlanceModifier.width(8.dp))
            Box(GlanceModifier.size(32.dp).background(ImageProvider(colors.mark)), contentAlignment = Alignment.Center) {
                Text("RM", style = style(colors.accent, 12, bold = true))
            }
        }
    }
}

@Composable
private fun Divider(colors: WidgetColors, start: Dp) {
    Box(GlanceModifier.fillMaxWidth().padding(start = start, end = 12.dp)) {
        Spacer(GlanceModifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

/** The smallest size: the next order, then how many follow. */
@Composable
private fun OneOrder(context: Context, kind: WidgetKind, colors: WidgetColors, look: WidgetLook, list: WidgetList) {
    val row = list.rows.first()
    Column(
        GlanceModifier.fillMaxWidth().panel(colors, look)
            .clickable(openOrder(context, row.orderId)).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        val day = listOf(row.top, row.bottom).filter { it.isNotEmpty() }
        Text(
            day.joinToString(if (kind != WidgetKind.SET_PRICE && look.showTime) " · " else " "),
            maxLines = 1,
            style = style(if (row.isLate) colors.late else colors.accent, 12, bold = true),
        )
        Text(row.title, maxLines = 2, style = style(colors.text, 14, bold = true))
    }
    if (list.total > 1) {
        Text(
            context.getString(R.string.widget_more, list.total - 1),
            modifier = GlanceModifier.padding(start = 12.dp, top = 8.dp).clickable(open(context)),
            style = style(colors.accent, 12, bold = true),
        )
    }
}

@Composable
private fun WidgetMessage(context: Context, colors: WidgetColors, look: WidgetLook, text: Int, canBook: Boolean = false) {
    Column(
        GlanceModifier.fillMaxSize().panel(colors, look).clickable(open(context)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(context.getString(text), maxLines = 2, style = style(colors.muted, 14, align = TextAlign.Center))
        if (canBook) {
            Spacer(GlanceModifier.height(12.dp))
            Box(
                GlanceModifier.height(48.dp).background(ImageProvider(R.drawable.widget_button)).cornerRadius(20.dp)
                    .clickable(open(context) { putExtra(MainActivity.EXTRA_PLACE, AppPlace.BOOKING.key) }).padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(context.getString(R.string.home_book), maxLines = 1, style = style(HeaderInk, 14, bold = true))
            }
        }
    }
}
