package com.example.core.time

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** A yyyy-MM-dd day in words. Returns [dateKey] itself when it is not in that form. */
fun formatDay(dateKey: String, pattern: String, english: Boolean): String {
    val utc = TimeZone.getTimeZone("UTC")
    val date = runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = utc }.parse(dateKey)
    }.getOrNull() ?: return dateKey
    val locale = Locale.forLanguageTag(if (english) "en" else "ms")
    return SimpleDateFormat(pattern, locale).apply { timeZone = utc }.format(date)
}
