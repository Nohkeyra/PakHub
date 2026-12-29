package com.example.delivery

import android.app.Application
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.feature.delivery.BatteryExemption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class BatteryExemptionTest {
    private val context: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun `asks Android once, on the first share`() {
        BatteryExemption.askOnce(context)
        val asked = shadowOf(context).nextStartedActivity
        assertEquals(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, asked.action)
        assertEquals("package:${context.packageName}", asked.dataString)

        BatteryExemption.askOnce(context)
        assertNull(shadowOf(context).nextStartedActivity)
    }

    @Test
    fun `does not ask a phone that already allows it`() {
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        shadowOf(power).setIgnoringBatteryOptimizations(context.packageName, true)
        BatteryExemption.askOnce(context)
        assertNull(shadowOf(context).nextStartedActivity)
    }
}
