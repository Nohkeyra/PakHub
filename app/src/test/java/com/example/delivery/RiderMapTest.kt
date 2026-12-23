package com.example.feature.delivery

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.RouteResponseDto
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class RiderMapTest {
    /** The answers of `toneAt` in `src/lib/riderMapTone.ts` of Pu, with the colours of its tokens. */
    @Test
    fun `the dark map has the colours of Pu`() {
        val answers = listOf(
            0f to intArrayOf(255, 248, 236), 0.2f to intArrayOf(255, 248, 236), 0.35f to intArrayOf(255, 248, 236),
            0.45f to intArrayOf(194, 167, 156), 0.6f to intArrayOf(102, 46, 36), 0.7f to intArrayOf(84, 44, 37),
            0.8f to intArrayOf(65, 41, 37), 0.88f to intArrayOf(65, 41, 37), 0.91f to intArrayOf(52, 35, 32),
            0.925f to intArrayOf(33, 26, 25), 0.94f to intArrayOf(33, 26, 25), 0.98f to intArrayOf(68, 36, 31),
            1f to intArrayOf(102, 46, 36),
        )
        for ((brightness, wanted) in answers) {
            val tone = MapTone.toneAt(brightness)
            for ((index, shift) in listOf(16, 8, 0).withIndex()) {
                assertTrue("$brightness", abs((tone shr shift and 255) - wanted[index]) <= 1)
            }
        }
    }

    @Test
    fun `big roads turn orange and the land dark`() {
        // The land, a main road and a motorway of OpenStreetMap.
        val pixels = intArrayOf(0xFFF2EFE9.toInt(), 0xFFFCD6A4.toInt(), 0xFFE892A2.toInt())
        MapTone.dress(pixels)
        assertTrue(Color.red(pixels[0]) < 45)
        assertTrue(Color.red(pixels[1]) > Color.red(pixels[0]) && Color.red(pixels[2]) > 90)
        assertTrue(pixels.all { Color.alpha(it) == 255 })
    }

    @Test
    fun `the road is read as longitude and then latitude`() {
        val json = """{"code":"Ok","routes":[{"geometry":{"type":"LineString","coordinates":[[101.69,2.92],[101.7,2.93]]},"distance":1}]}"""
        val road = Moshi.Builder().build().adapter(RouteResponseDto::class.java).fromJson(json)!!
        assertEquals(listOf(101.69, 2.92), road.routes.single().geometry!!.coordinates.first())
    }

    @Test
    fun pins() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val sheet = Bitmap.createBitmap(900, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        for ((half, dark) in listOf(false, true).withIndex()) {
            val ground = intArrayOf(0xFFF2EFE9.toInt()).also { if (dark) MapTone.dress(it) }
            canvas.drawRect(half * 450f, 0f, half * 450f + 450, 300f, Paint().apply { color = ground[0] })
            MapPinKind.entries.forEachIndexed { index, kind ->
                val picture = pinPicture(context, kind, listOf(0xFF4A342A, 0xFFC62828, 0xFFFFB02E)[index].toInt(), if (index == 2) 0xFF211A19.toInt() else -1)
                val left = half * 450 + 40 + index * 135
                picture.setBounds(left, 80, left + picture.intrinsicWidth, 80 + picture.intrinsicHeight)
                picture.draw(canvas)
            }
        }
        File("build/screens").mkdirs()
        File("build/screens/14-pin.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(Color.red(sheet.getPixel(40 + 270 + 10, 130)) > 0)
    }
}
