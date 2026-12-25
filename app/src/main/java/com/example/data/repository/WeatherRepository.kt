package com.example.data.repository

import com.example.domain.delivery.DeliveryWeather
import com.example.domain.delivery.ForecastHour
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * The forecast of the Norwegian Meteorological Institute (`api.met.no`): the whole world, nine days,
 * free for a business too. It asks every app to say its name and not to ask again within the hour.
 */
class WeatherRepository(
    private val client: OkHttpClient,
    moshi: Moshi,
    private val userAgent: String,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val adapter = moshi.adapter(ForecastDto::class.java)
    private val kept = HashMap<String, Pair<Long, List<ForecastHour>>>()

    /** A forecast looks some days ahead and never back. */
    fun knows(millis: Long): Boolean = millis in now() - HOUR..now() + DAYS_AHEAD * 24 * HOUR

    /** The weather at [place] at [millis], or null when the service has no answer. */
    suspend fun at(place: MapPoint, millis: Long): DeliveryWeather? {
        if (!knows(millis)) return null
        // About a kilometre: enough for the weather, and the address of the customer stays with us.
        val area = String.format(Locale.ROOT, "lat=%.2f&lon=%.2f", place.latitude, place.longitude)
        val hours = kept[area]?.takeIf { now() - it.first < HOUR }?.second
            ?: ask(area)?.also { kept[area] = now() to it }
        return hours?.let { DeliveryWeather.at(it, millis) }
    }

    private suspend fun ask(area: String): List<ForecastHour>? = try {
        val request = Request.Builder().url("$FORECAST?$area").header("User-Agent", userAgent).build()
        val body = runInterruptible(Dispatchers.IO) {
            client.newCall(request).execute().use { if (it.isSuccessful) it.body?.string() else null }
        }
        body?.let(adapter::fromJson)?.properties?.timeseries?.mapNotNull { it.hour() }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun ForecastStepDto.hour(): ForecastHour? {
        val start = try {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(time)?.time
        } catch (_: ParseException) {
            null
        } ?: return null
        val (length, period) = data.nextHour?.let { 1 to it } ?: data.nextSixHours?.let { 6 to it } ?: return null
        return ForecastHour(start, start + length * HOUR, period.summary?.symbol ?: return null, data.instant?.details?.temperature)
    }

    private companion object {
        const val FORECAST = "https://api.met.no/weatherapi/locationforecast/2.0/compact"
        const val HOUR = 3_600_000L
        const val DAYS_AHEAD = 10
    }
}

@JsonClass(generateAdapter = true)
data class ForecastDto(val properties: ForecastPropertiesDto? = null)

@JsonClass(generateAdapter = true)
data class ForecastPropertiesDto(val timeseries: List<ForecastStepDto> = emptyList())

@JsonClass(generateAdapter = true)
data class ForecastStepDto(val time: String, val data: ForecastDataDto)

@JsonClass(generateAdapter = true)
data class ForecastDataDto(
    val instant: ForecastInstantDto? = null,
    @param:Json(name = "next_1_hours") val nextHour: ForecastPeriodDto? = null,
    @param:Json(name = "next_6_hours") val nextSixHours: ForecastPeriodDto? = null,
)

@JsonClass(generateAdapter = true)
data class ForecastInstantDto(val details: ForecastDetailsDto? = null)

@JsonClass(generateAdapter = true)
data class ForecastDetailsDto(@param:Json(name = "air_temperature") val temperature: Double? = null)

@JsonClass(generateAdapter = true)
data class ForecastPeriodDto(val summary: ForecastSummaryDto? = null)

@JsonClass(generateAdapter = true)
data class ForecastSummaryDto(@param:Json(name = "symbol_code") val symbol: String? = null)
