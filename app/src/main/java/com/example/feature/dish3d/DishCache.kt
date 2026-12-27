package com.example.feature.dish3d

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight, memory-safe background cache for 3D dish assets.
 *
 * Stores parsed [DishPieces] metadata, asset folder indices, and compressed WebP bytes
 * (~50-135 KB each instead of ~4 MB decoded bitmaps) so every GL upload gets a fresh
 * unrecycled [Bitmap] while eliminating disk I/O and JSON parsing stalls on open.
 */
internal object DishCache {
    private const val CUTOUTS_FOLDER = "dishes/cutouts"
    private const val PIECES_FOLDER = "dishes/pieces"
    private const val MAX_PARSED = 24
    private const val MAX_SHEETS = 10

    @Volatile
    private var cutoutFiles: Set<String>? = null

    @Volatile
    private var pieceFiles: Set<String>? = null

    @Volatile
    private var riceBytes: ByteArray? = null

    private val parsed = object : LruCache<String, DishPieces>(MAX_PARSED) {}
    private val sheets = object : LruCache<String, ByteArray>(MAX_SHEETS) {}

    /** Fast cached lookup for bundled menu cutout filenames (`*.webp`). */
    fun bundledCutouts(assets: AssetManager): Set<String> =
        cutoutFiles ?: synchronized(this) {
            cutoutFiles ?: assets.list(CUTOUTS_FOLDER).orEmpty().toSet().also { cutoutFiles = it }
        }

    /** Fast cached lookup for bundled 3D piece definitions (`*.json`). */
    fun bundledPieces(assets: AssetManager): Set<String> =
        pieceFiles ?: synchronized(this) {
            pieceFiles ?: assets.list(PIECES_FOLDER).orEmpty().toSet().also { pieceFiles = it }
        }

    /** Returns cached parsed [DishPieces], reading & caching on miss. */
    fun pieces(assets: AssetManager, name: String): DishPieces {
        synchronized(parsed) { parsed.get(name) }?.let { return it }
        return DishPieces.read(assets, name).also { loaded ->
            synchronized(parsed) { parsed.put(name, loaded) }
        }
    }

    /** Decodes a fresh [Bitmap] for the GL thread to own and recycle safely. */
    fun decodeSheet(assets: AssetManager, name: String): Bitmap {
        val bytes = sheetBytes(assets, name)
        return checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) {
            "Could not decode sheet $name"
        }
    }

    /** Decodes a fresh shared `rice.webp` [Bitmap] for dome dishes. */
    fun decodeRice(assets: AssetManager): Bitmap {
        val bytes = riceBytes ?: synchronized(this) {
            riceBytes ?: assets.open(DishPieces.RICE).use { it.readBytes() }.also { riceBytes = it }
        }
        return checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) {
            "Could not decode rice texture"
        }
    }

    private fun sheetBytes(assets: AssetManager, name: String): ByteArray {
        synchronized(sheets) { sheets.get(name) }?.let { return it }
        return assets.open(DishPieces.sheet(name)).use { it.readBytes() }.also { loaded ->
            synchronized(sheets) { sheets.put(name, loaded) }
        }
    }

    /** Warms asset indices + shared rice bytes quietly at app start. */
    suspend fun warmIndex(context: Context) = withContext(Dispatchers.IO) {
        val assets = context.applicationContext.assets
        runCatching {
            bundledCutouts(assets)
            bundledPieces(assets)
            riceBytes ?: synchronized(this@DishCache) {
                riceBytes ?: assets.open(DishPieces.RICE).use { it.readBytes() }.also { riceBytes = it }
            }
        }
    }

    /** Pre-warms a small batch of visible 3D dishes so tapping one opens instantly. */
    suspend fun prewarm(context: Context, imagePaths: List<String?>) = withContext(Dispatchers.IO) {
        val assets = context.applicationContext.assets
        val known = runCatching { bundledPieces(assets) }.getOrNull() ?: return@withContext
        val keys = imagePaths.asSequence()
            .mapNotNull { it?.substringAfterLast('/')?.substringBeforeLast('.') }
            .filter { "$it.json" in known }
            .distinct()
            .take(PREWARM_LIMIT)
            .toList()
        for (key in keys) {
            runCatching {
                pieces(assets, key)
                sheetBytes(assets, key)
            }
        }
    }

    /** Releases cached compressed bytes and parsed specs under memory pressure. */
    fun clear() {
        synchronized(parsed) { parsed.evictAll() }
        synchronized(sheets) { sheets.evictAll() }
        riceBytes = null
    }

    private const val PREWARM_LIMIT = 6
}
