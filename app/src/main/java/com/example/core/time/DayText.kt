package com.example.core.time

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** The one form of a date on screen, "14 Jan 27", the same as in Pu. A weekday may stand before it. */
const val SHORT_DAY = "dd MMM yy"

/** A yyyy-MM-dd day in words. Returns [dateKey] itself when it is not in that form. */
fun formatDay(dateKey: String, pattern: String, english: Boolean): String {
    val utc = TimeZone.getTimeZone("UTC")
    val date = runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = utc }.parse(dateKey)
    }.getOrNull() ?: return dateKey
    val locale = Locale.forLanguageTag(if (english) "en" else "ms")
    return SimpleDateFormat(pattern, locale).apply { timeZone = utc }.format(date)
}

private val CLOCK = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$")

/** "14:30" to "2:30 PM". Any other text, such as "9:15 AM", stays as it was written. */
fun formatTime(time: String): String {
    val (hourText, minutes) = CLOCK.find(time.trim())?.destructured ?: return time.trim()
    val hour = hourText.toInt()
    return "${if (hour % 12 == 0) 12 else hour % 12}:$minutes ${if (hour < 12) "AM" else "PM"}"
}

/** "2:30 PM" in Malaysia, for a moment on the clock of the phone. */
fun malaysiaClock(at: Long): String = formatTime(malaysiaForm("HH:mm").format(Date(at)))

/** "14 Jan 27 · 2:30 PM" in Malaysia, for a time of the server such as "2027-01-14T06:30:00.000Z". */
fun formatMoment(iso: String, english: Boolean): String {
    val text = iso.trim()
    val moment = runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(text)
    }.getOrNull() ?: return text.ifBlank { "—" }
    return formatDay(malaysiaForm("yyyy-MM-dd").format(moment), SHORT_DAY, english) + " · " + malaysiaClock(moment.time)
}

private fun malaysiaForm(pattern: String) = SimpleDateFormat(pattern, Locale.ROOT).apply {
    timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
}
