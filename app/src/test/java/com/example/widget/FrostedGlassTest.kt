package com.example.widget

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.example.ui.theme.WawasanDarkError
import com.example.ui.theme.WawasanDarkTextMuted
import com.example.ui.theme.WawasanLightError
import com.example.ui.theme.WawasanLightTextMuted
import java.io.File
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A Pixel 7 screen with a widget over the whole width. The pictures go to `build/screens/frost-*`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class)
class FrostedGlassTest {
    private val place = RectF(40f, 300f, 1040f, 1000f)

    private fun glass(wallpaper: Bitmap, isDark: Boolean) =
        FrostedGlass.paint(WidgetWallpaper.sceneOf(wallpaper, 1080, 2400), 1080, 2400, place, 2.625f, isDark)

    private fun save(name: String, picture: Bitmap) {
        File("build/screens").mkdirs()
        File("build/screens/frost-$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun plain(color: Int) = Bitmap.createBitmap(540, 1200, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    @Test
    fun `words stay readable on every wallpaper`() {
        val wallpapers = mapOf("busy" to busyWallpaper()) +
            listOf(Color.WHITE, Color.BLACK, Color.YELLOW, Color.CYAN, Color.RED, Color.GRAY).associate { "$it" to plain(it) }
        val failures = mutableListOf<String>()
        for ((name, wallpaper) in wallpapers) {
            for (isDark in listOf(true, false)) {
                val glass = glass(wallpaper, isDark)
                if (name == "busy") save(if (isDark) "gelap" else "cerah", glass)
                val words = if (isDark) listOf(WawasanDarkTextMuted, WawasanDarkError) else listOf(WawasanLightTextMuted, WawasanLightError)
                // The middle of the glass, without the rim; one pixel in fifty may shine a little more.
                val contrasts = (20 until glass.height - 20 step 7).flatMap { y ->
                    (20 until glass.width - 20 step 7).map { x ->
                        words.minOf { ColorUtils.calculateContrast(it.toArgb(), glass.getPixel(x, y) or 0xFF000000.toInt()) }
                    }
                }.sorted()
                val worst = contrasts[contrasts.size / 50]
                if (worst < 4.5) failures += "$name dark=$isDark: $worst"
            }
        }
        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `corners are clear and the picture is small enough for a widget`() {
        val glass = glass(plain(Color.BLUE), isDark = true)
        assertEquals(0, Color.alpha(glass.getPixel(0, 0)))
        assertEquals(255, Color.alpha(glass.getPixel(glass.width / 2, glass.height / 2)))
        assertTrue(glass.width * glass.height < 425_000)
    }

    @Test
    fun `the wallpaper fills the screen from its middle`() {
        // A wide picture: only its green middle fits a tall screen.
        val wide = Bitmap.createBitmap(1200, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(wide)
        canvas.drawColor(Color.RED)
        canvas.drawRect(450f, 0f, 750f, 400f, Paint().apply { color = Color.GREEN })
        val scene = WidgetWallpaper.sceneOf(wide, 1080, 2400)
        assertEquals(180 to 400, scene.width to scene.height)
        assertTrue(scene.pixels.all { it == Color.GREEN })
    }
}

/** A bright photo-like picture with hard edges. */
internal fun busyWallpaper(): Bitmap {
    val picture = Bitmap.createBitmap(540, 1200, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(picture)
    canvas.drawColor(0xFFC87B2E.toInt())
    val random = Random(9)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val colors = listOf(0xFF1B120C, 0xFF3A1C0B, 0xFFE8A24A, 0xFFFBE6B4, 0xFFA84A1C, 0xFF2F5A3A, 0xFFD9762B).map { it.toInt() }
    repeat(60) {
        paint.color = colors[random.nextInt(colors.size)]
        canvas.drawCircle(random.nextInt(540).toFloat(), random.nextInt(1200).toFloat(), 15f + random.nextInt(75), paint)
    }
    return picture
}
