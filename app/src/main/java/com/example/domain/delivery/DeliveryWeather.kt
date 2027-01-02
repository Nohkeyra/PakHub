package com.example.domain.delivery

import com.example.domain.model.OrderRecord
import com.example.domain.model.isRemovedByRestaurant
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

enum class Sky { CLEAR, CLOUDY, FOG, LIGHT_RAIN, RAIN, HEAVY_RAIN, THUNDER }

/** One step of a forecast: an hour in the next days, six hours after that. */
data class ForecastHour(val start: Long, val end: Long, val symbol: String, val temperature: Double?)

/** What the sky does when the food arrives. */
data class DeliveryWeather(val sky: Sky, val temperature: Int?) {
    companion object {
        fun at(hours: List<ForecastHour>, millis: Long): DeliveryWeather? =
            hours.lastOrNull { millis >= it.start && millis < it.end }?.let { DeliveryWeather(sky(it.symbol), it.temperature?.roundToInt()) }

        /** The names of MET Norway, such as `lightrainshowers_day` and `heavyrainandthunder`. */
        internal fun sky(symbol: String): Sky = when {
            "thunder" in symbol -> Sky.THUNDER
            "heavyrain" in symbol -> Sky.HEAVY_RAIN
            "lightrain" in symbol -> Sky.LIGHT_RAIN
            "rain" in symbol -> Sky.RAIN
            "fog" in symbol -> Sky.FOG
            symbol.startsWith("clearsky") || symbol.startsWith("fair") -> Sky.CLEAR
            else -> Sky.CLOUDY
        }
    }
}

/** When the food must be there, or null when nothing is on its way any more: only then the weather matters. */
val OrderRecord.arrivesAt: Long?
    get() {
        if (isStopped || isRemovedByRestaurant || isPickup || effectiveDeliveryStage == "delivered" || eventDateKey.isBlank() || time.isBlank()) return null
        return try {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT)
                .apply { timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur") }
                .parse("$eventDateKey $time")?.time
        } catch (_: ParseException) {
            null
        }
    }
