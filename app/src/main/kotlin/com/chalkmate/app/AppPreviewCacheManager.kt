package com.chalkmate.app

import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.PreviewCacheManager
import kotlinx.coroutines.withContext
import java.io.File

private const val DRY_PAGE_CACHE_FOLDER: String = "dry_pages"

/**
 * Offline [PreviewCacheManager] scoped strictly to disposable `cacheDir/dry_pages/` files and
 * in-memory thumbnail LRU caches (`ST4`, `S16-04`).
 *
 * Matches `core:ink`'s `dry_pages` folder without importing `core:ink.internal`. Never touches
 * Room databases, DataStore settings, `cacheDir/exports/`, or `filesDir/` image assets.
 */
internal class AppPreviewCacheManager(
    cacheDir: File,
    private val dispatchers: DispatcherProvider,
    private val onClearMemoryCaches: () -> Unit = {},
) : PreviewCacheManager {
    private val dryPagesDir = File(cacheDir, DRY_PAGE_CACHE_FOLDER)

    override suspend fun getCacheSizeBytes(): Long = withContext(dispatchers.io) {
        computeDirectorySizeBytes(dryPagesDir)
    }

    override suspend fun clearCache(): Long = withContext(dispatchers.io) {
        val beforeBytes = computeDirectorySizeBytes(dryPagesDir)
        deleteChildrenSafely(dryPagesDir)
        onClearMemoryCaches()
        val afterBytes = computeDirectorySizeBytes(dryPagesDir)
        (beforeBytes - afterBytes).coerceAtLeast(0L)
    }

    private fun computeDirectorySizeBytes(root: File): Long = try {
        if (!root.exists()) {
            0L
        } else {
            root.walkTopDown()
                .filter { it.isFile }
                .sumOf { it.length() }
        }
    } catch (_: SecurityException) {
        0L
    }

    private fun deleteChildrenSafely(root: File) {
        try {
            if (!root.exists()) return
            root.listFiles()?.forEach { child ->
                child.deleteRecursively()
            }
        } catch (_: SecurityException) {
            // Keep settings screen usable if the OS rejects cache cleanup.
        }
    }
}
