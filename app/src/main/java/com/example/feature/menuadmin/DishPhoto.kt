package com.example.feature.menuadmin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads a chosen picture as it is sent to the server, which cuts it out. */
internal object DishPhoto {
    private const val MAX_AS_IT_IS = 8_000_000
    private const val LONGEST_SIDE = 2200
    private val AS_IT_IS = setOf("image/jpeg", "image/png", "image/webp")

    /** Null when the picture cannot be read. */
    suspend fun read(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            val type = context.contentResolver.getType(uri)
            val sent = if (type in AS_IT_IS && bytes.size <= MAX_AS_IT_IS) bytes else smaller(bytes) ?: return@runCatching null
            Base64.encodeToString(sent, Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun smaller(bytes: ByteArray): ByteArray? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
        var step = 1
        while (max(size.outWidth, size.outHeight) / (step * 2) >= LONGEST_SIDE) step *= 2
        val picture = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = step }) ?: return null
        val scale = min(1f, LONGEST_SIDE.toFloat() / max(picture.width, picture.height))
        val fitted = Bitmap.createScaledBitmap(picture, (picture.width * scale).toInt(), (picture.height * scale).toInt(), true)
        return ByteArrayOutputStream().also { fitted.compress(Bitmap.CompressFormat.JPEG, 93, it) }.toByteArray()
    }
}
