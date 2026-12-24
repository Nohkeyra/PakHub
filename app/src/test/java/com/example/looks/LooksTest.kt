package com.example.looks

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The checks of the screens must themselves notice what is wrong. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class LooksTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun picture(word: String, ink: Int = Color.WHITE) = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).also {
        val canvas = Canvas(it)
        canvas.drawColor(Color.BLACK)
        canvas.drawText(word, 20f, 50f, Paint().apply { color = ink; textSize = 14f })
    }

    @Test
    fun `one other word or another colour is a change`() {
        assertEquals(0, changedBlocks(picture("Simpan"), picture("Simpan")).size)
        assertTrue(changedBlocks(picture("Simpan"), picture("Padam")).isNotEmpty())
        assertTrue(changedBlocks(picture("Simpan"), picture("Simpan", Color.RED)).isNotEmpty())
        assertEquals(1, changedBlocks(picture("Simpan"), Bitmap.createBitmap(200, 120, Bitmap.Config.ARGB_8888)).size)
    }

    @Test
    fun `what TalkBack cannot say and what is cut is found`() {
        compose.setContent {
            Column {
                Box(Modifier.size(48.dp).clickable {})
                Box(Modifier.size(20.dp).clickable {}) { Text("x") }
                Text("Pilihan", Modifier.selectable(true) {})
                Text("Penghantaran", Modifier.width(40.dp))
            }
        }
        val found = runCatching { compose.assertReadable("page") }.exceptionOrNull()?.message.orEmpty()
        listOf("has no name", "is too small to press", "does not say what it is", "is cut inside a word").forEach { assertTrue("$it in $found", it in found) }
    }
}
