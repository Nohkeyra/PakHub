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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class RiderMapTest {
    @Test
    fun `every colour of the map has a value`() {
        val style = File("src/main/assets/map/style.json").readText()
        val named = Regex("\"@(\\w+)\"").findAll(style).map { it.groupValues[1] }.toSet()
        val code = File("src/main/java/com/example/feature/delivery/OrderMap.kt").readText()
        named.forEach { name -> assertEquals(name, 2, Regex("\"$name\" to \"#[0-9A-F]{6}\"").findAll(code).count()) }
        assertTrue(named.size > 8)
    }

    @Test
    fun `a building drawn in parts is not drawn once more as one block`() {
        val style = File("src/main/assets/map/style.json").readText()
        val buildings = style.substringAfter("\"id\": \"buildings\"").substringBefore("\"id\": \"chosen\"")
        assertTrue("hide_3d" in buildings)
    }

    @Test
    fun `Putrajaya has its own buildings and the plain ones stay out`() {
        val style = File("src/main/assets/map/style.json").readText()
        val plain = style.substringAfter("\"id\": \"buildings\"").substringBefore("\"id\": \"putrajaya\"")
        assertTrue("distance" in plain)
        assertTrue("https://wawasanhub.vercel.app/map/{z}/{x}/{y}.pbf?v=2" in style)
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
            val ground = if (dark) 0xFF1F2123.toInt() else 0xFFF6EFE3.toInt()
            canvas.drawRect(half * 450f, 0f, half * 450f + 450, 300f, Paint().apply { color = ground })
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
