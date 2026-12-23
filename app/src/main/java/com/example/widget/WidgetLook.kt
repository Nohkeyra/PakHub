package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Point
import kotlin.math.abs

/** What the grey line under an order shows on Order! Order! and Respond. */
enum class SecondLine { PLACE, MENU, COMPANY }

enum class WidgetStyle { SOLID, GLASS, FROSTED }

/**
 * The look of one placed widget, with the same choices as in Pu. The gold header never changes.
 * Glass has its own fixed see-through level, so [opacity] counts for the solid style only.
 * Frosted glass is of this app alone: the wallpaper blurred behind the orders.
 */
data class WidgetLook(
    val style: WidgetStyle = WidgetStyle.SOLID,
    val opacity: Int = 100,
    val secondLine: SecondLine = SecondLine.PLACE,
    val showTime: Boolean = true,
) {
    companion object {
        /** Below 70% the grey line cannot be read on a busy wallpaper. */
        val OPACITY_STEPS = listOf(100, 85, 70)

        fun default(kind: WidgetKind): WidgetLook = when (kind) {
            WidgetKind.UPCOMING -> WidgetLook()
            WidgetKind.RESPOND -> WidgetLook(secondLine = SecondLine.MENU, showTime = false)
            WidgetKind.SET_PRICE -> WidgetLook(showTime = false)
        }

        /** The second line of Set Price is the state of the price, so it has no choice there. */
        fun hasLineChoices(kind: WidgetKind): Boolean = kind != WidgetKind.SET_PRICE
    }
}

/** Keeps the look of every placed widget by its Android id. */
object WidgetLooks {
    private const val PREFERENCES = "wawasan_widget_look"

    private val receivers = mapOf(
        WidgetKind.UPCOMING to UpcomingOrdersWidgetReceiver::class.java,
        WidgetKind.RESPOND to RespondWidgetReceiver::class.java,
        WidgetKind.SET_PRICE to SetPriceWidgetReceiver::class.java,
    )

    private fun preferences(context: Context) = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun get(context: Context, id: Int, kind: WidgetKind): WidgetLook {
        val default = WidgetLook.default(kind)
        val saved = preferences(context)
        val opacity = saved.getInt("${id}_opacity", default.opacity)
        return WidgetLook(
            style = WidgetStyle.entries.find { it.name == saved.getString("${id}_style", null) } ?: default.style,
            opacity = WidgetLook.OPACITY_STEPS.minBy { abs(it - opacity) },
            secondLine = SecondLine.entries.find { it.name == saved.getString("${id}_line", null) } ?: default.secondLine,
            showTime = saved.getBoolean("${id}_time", default.showTime),
        )
    }

    fun save(context: Context, id: Int, look: WidgetLook) {
        preferences(context).edit()
            .putString("${id}_style", look.style.name)
            .putInt("${id}_opacity", look.opacity)
            .putString("${id}_line", look.secondLine.name)
            .putBoolean("${id}_time", look.showTime)
            .apply()
    }

    /** The style and opacity of [look] on every other placed widget; their other choices stay. */
    fun saveStyleForAll(context: Context, look: WidgetLook) {
        val manager = AppWidgetManager.getInstance(context)
        receivers.forEach { (kind, receiver) ->
            manager.getAppWidgetIds(ComponentName(context, receiver)).forEach { id ->
                save(context, id, get(context, id, kind).copy(style = look.style, opacity = look.opacity))
            }
        }
    }

    /** Where the widget lies on the screen, in pixels. Android tells it only when the widget is tapped. */
    fun savePosition(context: Context, id: Int, position: Point) {
        preferences(context).edit().putInt("${id}_left", position.x).putInt("${id}_top", position.y).apply()
    }

    fun position(context: Context, id: Int): Point? {
        val saved = preferences(context)
        return if (saved.contains("${id}_top")) Point(saved.getInt("${id}_left", 0), saved.getInt("${id}_top", 0)) else null
    }

    fun delete(context: Context, ids: IntArray) {
        val edit = preferences(context).edit()
        ids.forEach { id -> listOf("style", "opacity", "line", "time", "left", "top").forEach { edit.remove("${id}_$it") } }
        edit.apply()
    }

    /** Null when the id is not a widget of this app. */
    fun kindOf(context: Context, id: Int): WidgetKind? {
        val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.provider ?: return null
        if (provider.packageName != context.packageName) return null
        return receivers.entries.find { it.value.name == provider.className }?.key
    }
}
