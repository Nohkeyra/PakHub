package com.example.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.io.File

/**
 * Deletes stale temporary cache files (PDFs, downloads, leftovers) older than 7 days while
 * keeping Coil's active image cache directory intact so menu scrolling stays instant.
 */
class CacheHygieneWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val cacheRoot = applicationContext.cacheDir
            val cutoff = System.currentTimeMillis() - MAX_AGE_MS
            val protected = setOf(File(cacheRoot, IMAGE_CACHE_DIR).canonicalPath)
            pruneStaleFiles(cacheRoot, protected, cutoff)
            Result.success()
        }.getOrDefault(Result.success())
    }

    companion object {
        internal const val IMAGE_CACHE_DIR = "image_cache"
        private const val MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L

        /** Deletes files older than [cutoffMillis] under [root], skipping any directory in [excludedPaths]. */
        internal fun pruneStaleFiles(
            root: File,
            excludedPaths: Set<String>,
            cutoffMillis: Long,
        ): Int {
            if (!root.exists() || !root.isDirectory) return 0
            var removed = 0
            root.listFiles().orEmpty().forEach { entry ->
                val canonical = runCatching { entry.canonicalPath }.getOrDefault(entry.absolutePath)
                if (canonical in excludedPaths) return@forEach
                if (entry.isDirectory) {
                    removed += pruneStaleFiles(entry, excludedPaths, cutoffMillis)
                    if (entry.listFiles().isNullOrEmpty()) {
                        entry.delete()
                    }
                } else if (entry.lastModified() in 1 until cutoffMillis) {
                    if (entry.delete()) removed++
                }
            }
            return removed
        }
    }
}
