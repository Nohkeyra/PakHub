package com.example.delivery

import com.example.data.repository.MapPoint
import com.example.data.repository.WeatherRepository
import com.example.domain.delivery.DeliveryWeather
import com.example.domain.delivery.Sky
import com.example.domain.delivery.arrivesAt
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.squareup.moshi.Moshi
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The steps are a real answer of MET Norway for Putrajaya, 24 Dec 2026, cut short. */
class DeliveryWeatherTest {
    private val order = OrderRecord(id = "a", eventDateRaw = "2026-12-24", time = "14:30", status = OrderStatus.APPROVED)
    private val asked = mutableListOf<Request>()
    private var answer: String? = """{"type":"Feature","properties":{"meta":{},"timeseries":[
        {"time":"2026-12-24T06:00:00Z","data":{"instant":{"details":{"air_temperature":28.7,"wind_speed":2.3}},
         "next_1_hours":{"summary":{"symbol_code":"heavyrain"},"details":{"precipitation_amount":1.9}},
         "next_6_hours":{"summary":{"symbol_code":"rainshowers_day"},"details":{"precipitation_amount":5.4}}}},
        {"time":"2026-12-29T00:00:00Z","data":{"instant":{"details":{"air_temperature":24.4}},
         "next_6_hours":{"summary":{"symbol_code":"lightrainshowers_day"},"details":{"precipitation_amount":1.8}}}},
        {"time":"2026-12-29T06:00:00Z","data":{"instant":{"details":{"air_temperature":30.0}}}}]}}"""

    private val now = order.arrivesAt!! - 3_600_000

    private fun repository() = WeatherRepository(
        OkHttpClient.Builder().addInterceptor { chain ->
            asked += chain.request()
            val body = answer ?: throw IOException("offline")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK").body(body.toResponseBody()).build()
        }.build(),
        Moshi.Builder().build(), "PakHub/test", now = { now },
    )

    @Test
    fun `the hour of the delivery is read, and one answer serves every order nearby`() = runBlocking {
        val weather = repository()
        assertEquals(DeliveryWeather(Sky.HEAVY_RAIN, 29), weather.at(MapPoint(2.92841, 101.68728), order.arrivesAt!!))
        // Later days come in steps of six hours.
        val later = order.copy(eventDateRaw = "2026-12-29", time = "12:30").arrivesAt!!
        assertEquals(DeliveryWeather(Sky.LIGHT_RAIN, 24), weather.at(MapPoint(2.9311, 101.6899), later))
        assertEquals("lat=2.93&lon=101.69", asked.single().url.query)
        assertEquals("PakHub/test", asked.single().header("User-Agent"))
    }

    @Test
    fun `without an answer nothing is said`() = runBlocking {
        val weather = repository()
        assertNull(weather.at(MapPoint(2.93, 101.69), order.copy(eventDateRaw = "2027-02-01").arrivesAt!!))
        assertNull(weather.at(MapPoint(2.93, 101.69), order.copy(eventDateRaw = "2026-12-20").arrivesAt!!))
        assertEquals(0, asked.size)
        // The gap after the last step, a broken answer and no connection.
        assertNull(weather.at(MapPoint(2.93, 101.69), order.copy(eventDateRaw = "2026-12-29", time = "15:00").arrivesAt!!))
        answer = "<html>"
        assertNull(repository().at(MapPoint(2.93, 101.69), order.arrivesAt!!))
        answer = null
        assertNull(repository().at(MapPoint(2.93, 101.69), order.arrivesAt!!))
    }

    @Test
    fun `only a delivery that is still to come has weather`() {
        assertEquals(1_798_093_800_000, order.arrivesAt)
        assertNull(order.copy(isPickup = true).arrivesAt)
        assertNull(order.copy(status = OrderStatus.CANCELLED).arrivesAt)
        assertNull(order.copy(status = OrderStatus.COMPLETED).arrivesAt)
        assertNull(order.copy(deliveryStage = "delivered").arrivesAt)
        assertNull(order.copy(time = "").arrivesAt)
    }

    @Test
    fun `every kind of sky has its name`() {
        val names = mapOf(
            "clearsky_day" to Sky.CLEAR, "fair_night" to Sky.CLEAR, "partlycloudy_day" to Sky.CLOUDY, "cloudy" to Sky.CLOUDY,
            "fog" to Sky.FOG, "lightrain" to Sky.LIGHT_RAIN, "lightrainshowers_day" to Sky.LIGHT_RAIN, "rain" to Sky.RAIN,
            "rainshowers_night" to Sky.RAIN, "heavyrain" to Sky.HEAVY_RAIN, "heavyrainshowersandthunder_day" to Sky.THUNDER,
        )
        names.forEach { (symbol, sky) -> assertEquals(symbol, sky, DeliveryWeather.sky(symbol)) }
    }
}
