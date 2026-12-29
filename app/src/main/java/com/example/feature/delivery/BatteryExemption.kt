package com.example.feature.delivery

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import com.example.core.open

/**
 * Battery saving on some phones ends the sharing of a position. Android asks the rider once, on the
 * first share, whatever the brand. The sharing goes on whatever the answer.
 */
object BatteryExemption {
    private const val PREFERENCES = "wawasan_device"
    private const val KEY = "asked_battery"

    @SuppressLint("BatteryLife")
    fun askOnce(context: Context) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.getBoolean(KEY, false)) return
        if (context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)) return
        val isAsked = context.open(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        )
        // A phone without this question is tried again next time, which costs nothing.
        if (isAsked) preferences.edit().putBoolean(KEY, true).apply()
    }
}
