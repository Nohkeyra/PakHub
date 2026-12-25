package com.example.core.time

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.domain.calendar.CalendarMonth

/** Today's date key, read again when the app comes back: a screen left open overnight must not say "tomorrow" of today. */
@Composable
fun rememberToday(now: () -> Long = System::currentTimeMillis): String {
    var today by remember { mutableStateOf(CalendarMonth.todayKey(now())) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = CalendarMonth.todayKey(now()) }
    return today
}
