package com.chalkmate.app

import android.util.LruCache
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.PageThumbnailProvider
import com.chalkmate.core.ink.api.findLatestDryPageThumbnailForPage
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Offline LRU-cached [PageThumbnailProvider] backed by `core:ink`'s read-only
 * [findLatestDryPageThumbnailForPage] lookup (`PG1`, `S15-04`).
 *
 * Strictly cache-only (zero op-log decoding, zero permissions), downscales previews to
 * `<= 320 x 180` via [encodeDownscaledThumbnailPng], invalidates on file path/mtime/size changes,
 * and clears on [clear] from `MainActivity.onTrimMemory`.
 */
internal class AppPageThumbnailProvider(
    private val cacheDir: File,
    private val dispatchers: DispatcherProvider,
    maxCacheBytes: Int = THUMBNAIL_CACHE_MAX_BYTES,
    private val lookup: (File, BoardId, PageId) -> File? = ::findLatestDryPageThumbnailForPage,
    private val encoder: (File) -> ByteArray? = ::encodeDownscaledThumbnailPng,
) : PageThumbnailProvider {
    private val cache = object : LruCache<String, CachedThumbnailEntry>(maxCacheBytes.coerceAtLeast(1)) {
        override fun sizeOf(key: String, value: CachedThumbnailEntry): Int = value.pngBytes.size.coerceAtLeast(1)
    }

    override suspend fun getThumbnailPng(boardId: BoardId, pageId: PageId): ByteArray? = withContext(dispatchers.io) {
        val cacheKey = "${boardId.value}/${pageId.value}"
        val file = lookup(cacheDir, boardId, pageId)
        if (file == null) {
            cache.remove(cacheKey)
            null
        } else {
            val stamp = ThumbnailFileStamp(file.absolutePath, file.lastModified(), file.length())
            val cached = cache.get(cacheKey)
            if (cached != null && cached.stamp == stamp) {
                cached.pngBytes
            } else {
                val encoded = encoder(file)
                if (encoded != null) {
                    cache.put(cacheKey, CachedThumbnailEntry(stamp, encoded))
                } else {
                    cache.remove(cacheKey)
                }
                encoded
            }
        }
    }

    /** Evicts every cached per-page thumbnail byte array (for example on `onTrimMemory`). */
    fun clear() {
        cache.evictAll()
    }

    /** Current byte count stored inside the per-page thumbnail LRU cache. */
    internal fun cachedSizeBytes(): Int = cache.size()
}
