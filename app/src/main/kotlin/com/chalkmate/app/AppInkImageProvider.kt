package com.chalkmate.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.LocalImageAssetStore
import com.chalkmate.core.ink.api.InkImageProvider
import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.util.Collections

private const val IMAGE_CACHE_MAX_BYTES: Int = 16 * 1_024 * 1_024

/**
 * Memory-cached [InkImageProvider] backed by [LocalImageAssetStore] (`EL3`, `S7-09`).
 *
 * [getBitmap] is strictly in-memory so draw frames never block on disk I/O. Call [preloadForElements]
 * from a coroutine to decode assets on `Dispatchers.IO`; [loadedRevision] increments whenever new
 * bitmaps become available so active surfaces redraw cleanly.
 */
internal class AppInkImageProvider(
    private val assetStore: LocalImageAssetStore,
    private val dispatchers: DispatcherProvider,
    maxCacheBytes: Int = IMAGE_CACHE_MAX_BYTES,
) : InkImageProvider {
    private val cache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount.coerceAtLeast(1)
    }
    private val missingIds = Collections.synchronizedSet(HashSet<String>())
    private val _loadedRevision = MutableStateFlow(0)
    val loadedRevision: StateFlow<Int> = _loadedRevision.asStateFlow()

    override fun getBitmap(assetId: AssetId): Bitmap? {
        val cached = cache.get(assetId.value)
        return cached?.takeUnless(Bitmap::isRecycled)
    }

    /** Decodes any uncached [Element.Image] assets in [elements] on [DispatcherProvider.io]. */
    suspend fun preloadForElements(elements: List<Element>) {
        val ids = elements.asSequence()
            .filterIsInstance<Element.Image>()
            .map(Element.Image::assetId)
            .distinct()
            .toList()
        preload(ids)
    }

    /** Decodes requested [assetIds] off the main thread and notifies observers once cached. */
    suspend fun preload(assetIds: Collection<AssetId>) {
        val pending = assetIds.filter { id ->
            getBitmap(id) == null && id.value !in missingIds
        }
        if (pending.isEmpty()) return
        var loadedAny = false
        withContext(dispatchers.io) {
            pending.forEach { assetId ->
                val bytes = assetStore.getPngBytes(assetId)
                val bitmap = bytes?.let { data ->
                    BitmapFactory.decodeByteArray(data, 0, data.size)
                }
                if (bitmap != null) {
                    cache.put(assetId.value, bitmap)
                    missingIds.remove(assetId.value)
                    loadedAny = true
                } else {
                    missingIds.add(assetId.value)
                }
            }
        }
        if (loadedAny) {
            _loadedRevision.update { it + 1 }
        }
    }

    /** Clears cached bitmaps and negative-cache markers (for example under memory pressure). */
    fun clear() {
        cache.evictAll()
        missingIds.clear()
    }
}

/**
 * Loads bitmaps for every [Element.Image] across [pages] on the caller's background thread and
 * runs [block] with a transient [InkImageProvider], recycling all decoded bitmaps in `finally`.
 */
internal suspend fun <T> withExportImageProvider(
    assetStore: LocalImageAssetStore?,
    pages: Collection<Page>,
    block: (InkImageProvider?) -> T,
): T {
    val assetIds = if (assetStore == null) {
        emptyList()
    } else {
        pages.asSequence()
            .flatMap { it.elements.asSequence() }
            .filterIsInstance<Element.Image>()
            .map(Element.Image::assetId)
            .distinct()
            .toList()
    }
    if (assetStore == null || assetIds.isEmpty()) return block(null)

    val bitmaps = HashMap<AssetId, Bitmap>(assetIds.size)
    return try {
        assetIds.forEach { assetId ->
            val bytes = assetStore.getPngBytes(assetId)
            val decoded = bytes?.let { data -> BitmapFactory.decodeByteArray(data, 0, data.size) }
            if (decoded != null) bitmaps[assetId] = decoded
        }
        block(InkImageProvider { id -> bitmaps[id]?.takeUnless(Bitmap::isRecycled) })
    } finally {
        bitmaps.values.forEach { bitmap -> if (!bitmap.isRecycled) bitmap.recycle() }
    }
}
