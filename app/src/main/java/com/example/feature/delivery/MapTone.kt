package com.example.feature.delivery

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import org.osmdroid.tileprovider.ReusableBitmapDrawable
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.tileprovider.tilesource.XYTileSource
import java.io.InputStream
import kotlin.math.roundToInt

/** The dark orange map, copied from `src/lib/riderMapTone.ts` in Pu: every dot of the map gets a new colour by its brightness. */
internal object MapTone {
    private const val LABEL = 0xFFF8EC
    private const val GROUND = 0x211A19
    private const val SURFACE = 0x2E2726
    private const val ORANGE = 0xE83D20
    private val BLOCK = mix(SURFACE, ORANGE, 0.1f)
    private val STREET = mix(SURFACE, ORANGE, 0.3f)

    private val STOPS = listOf(
        0f to LABEL, 0.35f to LABEL, 0.6f to STREET, 0.8f to BLOCK, 0.9f to BLOCK,
        0.925f to GROUND, 0.96f to GROUND, 1f to STREET,
    )
    private val TABLE = IntArray(256) { toneAt(it / 255f) }

    fun toneAt(brightness: Float): Int {
        val index = STOPS.indexOfFirst { brightness <= it.first }.coerceAtLeast(1)
        val (start, from) = STOPS[index - 1]
        val (end, to) = STOPS[index]
        return mix(from, to, (brightness - start) / (end - start))
    }

    fun dress(pixels: IntArray) {
        for (index in pixels.indices) {
            val pixel = pixels[index]
            val red = Color.red(pixel)
            val green = Color.green(pixel)
            val blue = Color.blue(pixel)
            val tone = TABLE[(0.2126f * red + 0.7152f * green + 0.0722f * blue).roundToInt().coerceIn(0, 255)]
            // The big roads are warm and strong on the standard map; they become orange.
            val major = ((3f * red - 1.5f * green - 1.5f * blue) / 255f - 0.2f).coerceIn(0f, 1f)
            pixels[index] = (0xFF shl 24) or (if (major > 0f) mix(tone, ORANGE, major) else tone)
        }
    }

    private fun mix(from: Int, to: Int, amount: Float): Int {
        fun part(shift: Int): Int {
            val start = from shr shift and 255
            return (start + ((to shr shift and 255) - start) * amount).roundToInt() shl shift
        }
        return part(16) or part(8) or part(0)
    }
}

/** The standard OpenStreetMap tiles in the dark colours. The colour changes while a tile is read, away from the main thread. */
internal object DarkMapTiles : XYTileSource(
    // The same name as the light map, so both share the tiles that are kept on the phone.
    "Mapnik", 0, 19, 256, ".png", arrayOf("https://tile.openstreetmap.org/"), "© OpenStreetMap contributors",
    TileSourcePolicy(
        2,
        TileSourcePolicy.FLAG_NO_BULK or TileSourcePolicy.FLAG_NO_PREVENTIVE or
            TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL or TileSourcePolicy.FLAG_USER_AGENT_NORMALIZED,
    ),
) {
    override fun getDrawable(path: String?): Drawable? = dark(super.getDrawable(path))

    override fun getDrawable(stream: InputStream?): Drawable? = dark(super.getDrawable(stream))

    private fun dark(tile: Drawable?): Drawable? {
        val light = (tile as? BitmapDrawable)?.bitmap ?: return tile
        val pixels = IntArray(light.width * light.height)
        light.getPixels(pixels, 0, light.width, 0, 0, light.width, light.height)
        MapTone.dress(pixels)
        val dark = Bitmap.createBitmap(light.width, light.height, Bitmap.Config.ARGB_8888)
        dark.setPixels(pixels, 0, light.width, 0, 0, light.width, light.height)
        return ReusableBitmapDrawable(dark)
    }
}
