package com.example.opener

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.media.AudioManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.feature.opener.isSoundWanted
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
    fun `it is drawn, goes into the icon, and the page underneath starts only once`() {
        open(isDue = true)
        waitForDrawing()
        assertEquals(1, seen)
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("opener").assertIsDisplayed()
        compose.onNodeWithText("covered").assertExists()
        // Going into the icon: the page is not in view until the way is done, so a locked app does not ask too early.
        compose.mainClock.advanceTimeBy(2_350)
        compose.onNodeWithTag("opener").assertIsDisplayed()
        compose.onNodeWithText("covered").assertExists()
        compose.mainClock.advanceTimeBy(600)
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

    @Test
    fun `silent when switched off, and on a phone set to silent or vibrate`() {
        val audio = context.getSystemService(AudioManager::class.java)
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        assertTrue(isSoundWanted(context, isOn = true))
        assertFalse("switched off in Settings", isSoundWanted(context, isOn = false))
        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        assertFalse(isSoundWanted(context, isOn = true))
        audio.ringerMode = AudioManager.RINGER_MODE_SILENT
        assertFalse(isSoundWanted(context, isOn = true))
    }

    /** The icon that was drawn must be the icon on the home screen. */
    @Test
    fun `it begins empty and ends as the app's icon`() {
        val side = 576
        val icon = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        Canvas(icon).apply {
            drawCircle(side / 2f, side / 2f, side / 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.launcher_ground) })
            ResourcesCompat.getDrawable(context.resources, R.drawable.ic_launcher_foreground, null)!!.apply { setBounds(0, 0, side, side) }.draw(this)
        }
        val drawing = IconDrawing.read(context.resources, context.getColor(R.color.launcher_ground))
        fun at(time: Float) = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).also {
            drawing.draw(Canvas(it).apply { scale(side / IconDrawing.SHEET, side / IconDrawing.SHEET) }, time)
        }
        val start = at(0f)
        assertTrue((0 until side * side).all { start.getPixel(it % side, it / side) == 0 })
        val end = at(IconDrawing.DONE_MS + 1)
        val far = (0 until side * side).count { i ->
            val a = icon.getPixel(i % side, i / side)
            val b = end.getPixel(i % side, i / side)
            listOf(0, 8, 16, 24).any { kotlin.math.abs((a shr it and 255) - (b shr it and 255)) > 90 }
        }
        assertTrue("$far pixels differ", far < 30)
    }

    @Test
    fun moments() {
        val drawing = IconDrawing.read(context.resources, context.getColor(R.color.launcher_ground))
        val time = mutableFloatStateOf(0f)
        val zoom = mutableFloatStateOf(0f)
        compose.setContent {
            val night = colorResource(R.color.wawasan_dark_bg)
            // White stands for the page underneath, so that the way through the icon can be seen.
            Canvas(Modifier.fillMaxSize().background(Color.White)) { drawOpener(drawing, time.floatValue, night, zoom.floatValue) }
        }
        val moments = listOf(
            Triple("00A-pembuka-bulatan", 500f, 0f),
            Triple("00B-pembuka-huruf", 1_700f, 0f),
            Triple("00C-pembuka-siap", 3_000f, 0f),
            Triple("00D-pembuka-zum", 3_100f, 0.45f),
        )
        for ((name, at, way) in moments) {
            time.floatValue = at
            zoom.floatValue = way
            compose.waitForIdle()
            compose.runOnUiThread {
                val view = compose.activity.window.decorView
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }.keep(name)
            }
        }
    }
}
