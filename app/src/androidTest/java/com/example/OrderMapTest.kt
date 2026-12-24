package com.example

import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.repository.MapPoint
import com.example.feature.delivery.MapPin
import com.example.feature.delivery.MapPinKind
import com.example.feature.delivery.OrderMap
import com.example.feature.delivery.RESTAURANT_LATITUDE
import com.example.feature.delivery.RESTAURANT_LONGITUDE
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rider's map is only for someone who signed in, so `emulator_smoke.py` cannot reach it. Everything here is made up. */
class OrderMapTest {
    @Test
    fun theRiderIsOnTheMapInBothThemes() {
        val road = listOf(
            MapPoint(2.9223, 101.6853), MapPoint(2.9221, 101.6885), MapPoint(2.9241, 101.6917),
            MapPoint(2.9213, 101.6950), MapPoint(2.9170, 101.6932), MapPoint(2.9168, 101.6965), MapPoint(2.9180, 101.6965),
        )
        var theme by mutableStateOf(AppThemeMode.DARK)
        var rider by mutableStateOf(MapPoint(2.9240, 101.6860))
        // No Compose test rule: it stops the clock, and the map and its rider move by themselves.
        val screen = ActivityScenario.launch(ComponentActivity::class.java)
        screen.onActivity { it.setContent {
            RestoranWawasanTheme(theme) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        val pins = listOf(
                            MapPin(MapPinKind.RESTAURANT, MapPoint(RESTAURANT_LATITUDE, RESTAURANT_LONGITUDE), "a"),
                            MapPin(MapPinKind.VENUE, road.last(), "b"),
                            MapPin(MapPinKind.RIDER, rider, "c"),
                        )
                        OrderMap(pins, road, Modifier.fillMaxWidth().height(340.dp).clip(MaterialTheme.shapes.large))
                    }
                }
            }
        } }
        // Without a graphics chip the houses take a while.
        Thread.sleep(25_000)
        screen.onActivity { rider = road.first() }
        Thread.sleep(6_000)
        check("dark", 0xFFFFB02E.toInt())
        screen.onActivity { theme = AppThemeMode.LIGHT }
        Thread.sleep(20_000)
        check("light", 0xFFFF6A00.toInt())
    }

    /** The colour of the rider is there: his pin and the road in front of him. */
    private fun check(name: String, color: Int) {
        val screen = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
        File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "map-$name.png").outputStream().use { screen.compress(Bitmap.CompressFormat.PNG, 100, it) }
        var seen = 0
        for (y in 0 until screen.height step 3) for (x in 0 until screen.width step 3) {
            val pixel = screen.getPixel(x, y)
            val difference = listOf<(Int) -> Int>(Color::red, Color::green, Color::blue).sumOf { kotlin.math.abs(it(pixel) - it(color)) }
            if (difference < 30) seen++
        }
        // The road alone gives about 480, and the emulator draws no pins. Without the road it is 0.
        assertTrue("$name: $seen", seen > 300)
    }
}
