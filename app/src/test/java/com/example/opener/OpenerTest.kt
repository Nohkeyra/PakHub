package com.example.opener

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.feature.opener.IconDrawing
import com.example.feature.opener.Opener
import com.example.feature.opener.drawOpener
import com.example.feature.opener.isOpenerDue
import com.example.looks.keep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w412dp-h892dp-xhdpi")
class OpenerTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val byIcon = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    private fun isDue(intent: Intent = byIcon, isNewStart: Boolean = true, lastSeen: String? = "2026-12-23") =
        isOpenerDue(context, intent, isNewStart, lastSeen, "2026-12-24")

    @Test
    fun `once a day, and only for who opens the app by its icon`() {
        assertTrue(isDue())
        assertTrue(isDue(lastSeen = null))
        assertFalse(isDue(lastSeen = "2026-12-24"))
        assertFalse("the phone was turned or Android restored the app", isDue(isNewStart = false))
        assertFalse("a notification, a widget or a long press on the icon", isDue(Intent(Intent.ACTION_VIEW).putExtra("orderId", "a")))
        assertFalse(isDue(Intent()))
    }

    @Test
    fun `not on a phone with animations switched off`() {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertFalse(isDue())
    }

    private var ready = 0
    private var seen = 0
    private var starts = 0

    private fun open(isDue: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Opener(isDue, onReady = { ready++ }, onSeen = { seen++ }) { isInView ->
                LaunchedEffect(Unit) { starts++ }
                Text(if (isInView) "open" else "covered")
            }
        }
    }

    private fun waitForDrawing() {
        val until = System.currentTimeMillis() + 20_000
        while (ready == 0 && System.currentTimeMillis() < until) {
            compose.mainClock.advanceTimeByFrame()
            Thread.sleep(5)
        }
        assertEquals(1, ready)
    }

    @Test
    fun `it is drawn, then it leaves, and the page underneath starts only once`() {
        open(isDue = true)
        waitForDrawing()
        assertEquals(1, seen)
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("opener").assertIsDisplayed()
        compose.onNodeWithText("covered").assertExists()
        compose.mainClock.advanceTimeBy(1_200)
        compose.onNodeWithTag("opener").assertDoesNotExist()
        compose.onNodeWithText("open").assertIsDisplayed()
        assertEquals(1, starts)
    }

    @Test
    fun `a tap ends it at once`() {
        open(isDue = true)
        waitForDrawing()
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithTag("opener").performClick()
        compose.mainClock.advanceTimeBy(450)
        compose.onNodeWithTag("opener").assertDoesNotExist()
        compose.onNodeWithText("open").assertIsDisplayed()
    }

    @Test
    fun `the second time of the day the page is simply there`() {
        open(isDue = false)
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("opener").assertDoesNotExist()
        compose.onNodeWithText("open").assertIsDisplayed()
        assertEquals(1, ready)
        assertEquals(0, seen)
    }

    /** Android shows its own opening picture first. If ours did not lie exactly on it, the icon would jump. */
    @Test
    fun `it begins and ends as the picture that Android shows`() {
        val side = 576
        val android = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        ResourcesCompat.getDrawable(context.resources, R.drawable.splash_icon, null)!!.apply { setBounds(0, 0, side, side) }.draw(Canvas(android))
        for (time in listOf(-1f, IconDrawing.DONE_MS + 1)) {
            val ours = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(ours).apply { scale(side / IconDrawing.SHEET, side / IconDrawing.SHEET) }
            IconDrawing.read(context.resources, context.getColor(R.color.launcher_ground)).draw(canvas, time, overIcon = true)
            val far = (0 until side * side).count { i ->
                val a = android.getPixel(i % side, i / side)
                val b = ours.getPixel(i % side, i / side)
                listOf(0, 8, 16, 24).any { kotlin.math.abs((a shr it and 255) - (b shr it and 255)) > 90 }
            }
            assertTrue("$far pixels differ at $time", far < 30)
        }
    }

    @Test
    fun moments() {
        val drawing = IconDrawing.read(context.resources, context.getColor(R.color.launcher_ground))
        val time = mutableFloatStateOf(0f)
        compose.setContent {
            val night = colorResource(R.color.wawasan_dark_bg)
            Canvas(Modifier.fillMaxSize().background(night)) { drawOpener(drawing, time.floatValue) }
        }
        for ((name, at) in listOf("00A-pembuka-berus" to 300f, "00B-pembuka-huruf" to 900f, "00C-pembuka-siap" to 1_700f)) {
            time.floatValue = at
            compose.waitForIdle()
            compose.runOnUiThread {
                val view = compose.activity.window.decorView
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }.keep(name)
            }
        }
    }
}
