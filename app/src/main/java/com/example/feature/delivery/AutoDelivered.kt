package com.example.feature.delivery

import android.content.Context

/** The rider's choice on this phone: mark the order delivered on arrival, or only with the button. */
object AutoDelivered {
    private const val PREFERENCES = "wawasan_device"
    private const val KEY = "auto_delivered"

    private fun preferences(context: Context) = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun isOn(context: Context): Boolean = preferences(context).getBoolean(KEY, false)

    fun set(context: Context, on: Boolean) = preferences(context).edit().putBoolean(KEY, on).apply()
}
