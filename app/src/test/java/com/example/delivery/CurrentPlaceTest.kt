package com.example.delivery

import android.Manifest
import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.repository.MapPoint
import com.example.feature.delivery.CurrentPlace
import com.example.feature.delivery.CurrentPlace.Answer
import com.example.feature.delivery.PlacePickerDialog
import com.example.ui.theme.RestoranWawasanTheme
import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The button "My location" on the map of a booking, also when the phone cannot or may not say where it is. */
@RunWith(RobolectricTestRunner::class)
class CurrentPlaceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val phone = shadowOf(app.getSystemService(LocationManager::class.java))

    private fun allow() = shadowOf(app).grantPermissions(*CurrentPlace.permissions)

    private fun show(answer: suspend (Context) -> Answer) = compose.setContent {
        RestoranWawasanTheme { PlacePickerDialog(null, { _, _ -> null }, {}, {}, {}, findPlace = answer) }
    }

    private fun text(id: Int) = compose.onNodeWithText(compose.activity.getString(id))

    @Test fun `no answer in time can be tried again`() {
        allow()
        var asked = 0
        show { asked++; if (asked < 3) Answer.NotFound else Answer.Found(MapPoint(2.9, 101.6)) }
        // The map asks by itself when it opens, and says nothing if that fails.
        text(R.string.map_here_not_found).assertDoesNotExist()
        compose.onNodeWithTag("map_here").performClick()
        text(R.string.map_here_not_found).assertExists()
        compose.onNodeWithTag("retry").performClick()
        text(R.string.map_here_not_found).assertDoesNotExist()
        assertEquals(3, asked)
    }

    @Test fun `location switched off is said`() {
        allow()
        show { Answer.SwitchedOff }
        compose.onNodeWithTag("map_here").performClick()
        text(R.string.rider_no_gps).assertExists()
    }

    @Test fun `one press asks once and the button waits for the answer`() {
        allow()
        val late = CompletableDeferred<Answer>()
        show { late.await() }
        compose.onNodeWithTag("map_here").performClick()
        compose.onNodeWithTag("map_here").assertIsNotEnabled()
        late.complete(Answer.Found(MapPoint(2.9, 101.6)))
        compose.waitForIdle()
        compose.onNodeWithTag("map_here").assertIsEnabled()
    }

    @Test fun `closing the map stops the search`() {
        allow()
        var isStopped = false
        var isOpen by mutableStateOf(true)
        compose.setContent {
            RestoranWawasanTheme {
                if (isOpen) {
                    PlacePickerDialog(null, { _, _ -> null }, {}, {}, {}, findPlace = {
                        try { awaitCancellation() } finally { isStopped = true }
                    })
                }
            }
        }
        compose.onNodeWithTag("map_here").performClick()
        isOpen = false
        compose.waitForIdle()
        assertTrue(isStopped)
    }

    @Test fun `the search is not started without permission`() {
        show { error("asked without permission") }
        compose.onNodeWithTag("map_here").performClick()
        compose.waitForIdle()
        assertEquals(
            CurrentPlace.permissions.toList(),
            shadowOf(compose.activity).lastRequestedPermission.requestedPermissions.toList(),
        )
        shadowOf(compose.activity).lastRequestedPermission.let {
            compose.runOnUiThread {
                compose.activity.onRequestPermissionsResult(it.requestCode, it.requestedPermissions, IntArray(2) { -1 })
            }
        }
        text(R.string.map_here_not_allowed).assertExists()
    }

    private fun find(during: () -> Unit = {}): Answer {
        val answer = CoroutineScope(Dispatchers.Main).async { CurrentPlace.find(app) }
        shadowOf(Looper.getMainLooper()).idle()
        during()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))
        return answer.getCompleted()
    }

    private fun place(provider: String, latitude: Double, meters: Float) = phone.simulateLocation(
        Location(provider).apply {
            this.latitude = latitude; longitude = 101.6; accuracy = meters
            time = System.currentTimeMillis(); elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos()
        },
    )

    @Test fun `the phone answers with the best place it has`() {
        allow()
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) phone.setProviderEnabled(provider, true)
        // Only the rough place of the network, while the satellites stay silent indoors.
        assertEquals(Answer.Found(MapPoint(2.5, 101.6)), find { place(LocationManager.NETWORK_PROVIDER, 2.5, 900f) })
        assertEquals(
            Answer.Found(MapPoint(2.9, 101.6)),
            find { place(LocationManager.NETWORK_PROVIDER, 2.5, 900f); place(LocationManager.GPS_PROVIDER, 2.9, 8f) },
        )
    }

    @Test fun `silence and a phone with location off are different answers`() {
        allow()
        phone.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        assertEquals(Answer.NotFound, find())
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) phone.setProviderEnabled(provider, false)
        phone.setLocationEnabled(false)
        assertEquals(Answer.SwitchedOff, find())
    }

    @Test fun `the rough place alone does not ask the satellites`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        phone.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        phone.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        assertEquals(Answer.Found(MapPoint(2.5, 101.6)), find { place(LocationManager.NETWORK_PROVIDER, 2.5, 900f) })
    }
}
