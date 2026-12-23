package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import kotlin.math.abs

/** What the grey line under an order shows on Order! Order! and Respond. */
enum class SecondLine { PLACE, MENU, COMPANY }

/**
 * The look of one placed widget, with the same choices as in Pu. The gold header never changes.
 * Glass has its own fixed see-through level, so [opacity] counts for the solid style only.
 */
data class WidgetLook(
    val isGlass: Boolean = false,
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
            isGlass = saved.getBoolean("${id}_glass", default.isGlass),
            opacity = WidgetLook.OPACITY_STEPS.minBy { abs(it - opacity) },
            secondLine = SecondLine.entries.find { it.name == saved.getString("${id}_line", null) } ?: default.secondLine,
            showTime = saved.getBoolean("${id}_time", default.showTime),
        )
    }

    fun save(context: Context, id: Int, look: WidgetLook) {
        preferences(context).edit()
            .putBoolean("${id}_glass", look.isGlass)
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
                save(context, id, get(context, id, kind).copy(isGlass = look.isGlass, opacity = look.opacity))
            }
        }
    }

    fun delete(context: Context, ids: IntArray) {
        val edit = preferences(context).edit()
        ids.forEach { id -> listOf("glass", "opacity", "line", "time").forEach { edit.remove("${id}_$it") } }
        edit.apply()
    }

    /** Null when the id is not a widget of this app. */
    fun kindOf(context: Context, id: Int): WidgetKind? {
        val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.provider ?: return null
        if (provider.packageName != context.packageName) return null
        return receivers.entries.find { it.value.name == provider.className }?.key
    }
}
