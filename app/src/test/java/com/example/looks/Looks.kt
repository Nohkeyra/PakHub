package com.example.looks

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.ui.test.junit4.ComposeTestRule
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs

/**
 * Keeps this picture in `build/screens` and compares it with the approved one in `src/test/screens`.
 * A screen that looks different gives a warning and leaves "approved | now | what changed" in `build/screens-changed`.
 * It holds no test and no release (Noh, 25 Dec 2026); every other check of the screen still does.
 * How a new look is approved, and by whom, is written in docs/STANDARD-REKA-BENTUK.md.
 */
fun Bitmap.keep(name: String) {
    save(File("build/screens/$name.jpg"), 70)
    // Both pictures go through the same compression, so an unchanged screen is equal to the last pixel.
    val small = ByteArrayOutputStream()
    Bitmap.createScaledBitmap(this, width / 2, height / 2, true).compress(Bitmap.CompressFormat.JPEG, 80, small)
    val now = BitmapFactory.decodeByteArray(small.toByteArray(), 0, small.size())
    val approved = File("src/test/screens/$name.jpg")
    val isApproving = System.getProperty("screens") == "approve"
    if (!approved.exists()) {
        if (!isApproving) {
            now.save(File("build/screens-changed/$name.jpg"), 85)
            return warn("No approved picture of $name yet")
        }
        approved.parentFile?.mkdirs()
        return approved.writeBytes(small.toByteArray())
    }
    val before = BitmapFactory.decodeFile(approved.path)
    val changed = changedBlocks(before, now)
    if (changed.isEmpty()) return
    // Also when approving: the owner decides on "before | now", not on the new picture alone.
    sideBySide(before, now, changed).save(File("build/screens-changed/$name.jpg"), 85)
    if (isApproving) return approved.writeBytes(small.toByteArray())
    warn("$name looks different in ${changed.size} places")
}

/** One line for each picture. GitHub shows them on the run: see "Warn about changed screens" in build-apk.yml. */
private fun warn(message: String) {
    println("WARNING: $message")
    File("build/screens-changed/warnings.txt").apply { parentFile?.mkdirs() }.appendText("$message\n")
}

/** The settings measure the temporary files on another thread. */
fun ComposeTestRule.waitForFiles() {
    Thread.sleep(400)
    waitForIdle()
}

private const val BLOCK = 8

/** Another processor may round a colour differently; another letter is far above this. */
private const val LIMIT = 10

/** Blocks whose pixels differ more than [LIMIT]. A picture of another size has changed everywhere. */
internal fun changedBlocks(before: Bitmap, now: Bitmap): List<Rect> {
    if (before.width != now.width || before.height != now.height) return listOf(Rect(0, 0, now.width, now.height))
    val old = before.pixels()
    val new = now.pixels()
    val changed = mutableListOf<Rect>()
    for (top in 0..now.height - BLOCK step BLOCK) {
        for (left in 0..now.width - BLOCK step BLOCK) {
            var sum = 0
            for (y in top until top + BLOCK) for (x in left until left + BLOCK) sum += difference(old[y * now.width + x], new[y * now.width + x])
            if (sum / (BLOCK * BLOCK) > LIMIT) changed += Rect(left, top, left + BLOCK, top + BLOCK)
        }
    }
    return changed
}

private fun difference(a: Int, b: Int) =
    (abs(Color.red(a) - Color.red(b)) + abs(Color.green(a) - Color.green(b)) + abs(Color.blue(a) - Color.blue(b))) / 3

private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

private fun Bitmap.save(file: File, quality: Int) {
    file.parentFile?.mkdirs()
    file.outputStream().use { compress(Bitmap.CompressFormat.JPEG, quality, it) }
}

private fun sideBySide(before: Bitmap, now: Bitmap, changed: List<Rect>): Bitmap {
    val sheet = Bitmap.createBitmap(before.width + now.width * 2, maxOf(before.height, now.height), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(sheet)
    canvas.drawBitmap(before, 0f, 0f, null)
    canvas.drawBitmap(now, before.width.toFloat(), 0f, null)
    canvas.translate((before.width + now.width).toFloat(), 0f)
    canvas.drawBitmap(now, 0f, 0f, Paint().apply { alpha = 90 })
    val red = Paint().apply { color = Color.argb(150, 255, 0, 0) }
    changed.forEach { canvas.drawRect(it, red) }
    return sheet
}
