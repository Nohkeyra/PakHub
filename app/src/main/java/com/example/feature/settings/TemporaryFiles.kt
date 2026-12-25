package com.example.feature.settings

import android.content.Context
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.example.feature.delivery.MapFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Pictures of dishes, map tiles and opened PDFs: everything the app can fetch again. */
object TemporaryFiles {
    suspend fun size(context: Context): Long = withContext(Dispatchers.IO) {
        context.cacheDir.walkBottomUp().filter { it.isFile }.sumOf { it.length() } + MapFiles.size(context)
    }

    /** Drafts, settings and the account are kept elsewhere and stay. */
    @OptIn(ExperimentalCoilApi::class)
    suspend fun clear(context: Context) {
        withContext(Dispatchers.IO) {
            context.imageLoader.memoryCache?.clear()
            context.imageLoader.diskCache?.clear()
            MapFiles.clear(context)
            // Coil keeps its emptied folder open.
            val pictures = context.imageLoader.diskCache?.directory?.toFile()
            context.cacheDir.listFiles().orEmpty().filter { it != pictures }.forEach { it.deleteRecursively() }
        }
    }
}
