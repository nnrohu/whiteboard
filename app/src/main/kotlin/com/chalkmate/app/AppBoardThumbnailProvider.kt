package com.chalkmate.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.core.graphics.scale
import com.chalkmate.core.domain.api.BoardThumbnailProvider
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.ink.api.findLatestDryPageThumbnail
import com.chalkmate.core.model.BoardId
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

internal const val MAX_THUMBNAIL_WIDTH_PX: Int = 320
internal const val MAX_THUMBNAIL_HEIGHT_PX: Int = 180
internal const val THUMBNAIL_CACHE_MAX_BYTES: Int = 4 * 1_024 * 1_024
private const val THUMBNAIL_PNG_QUALITY: Int = 100
private const val MAX_THUMBNAIL_SOURCE_DIMENSION_PX: Int = 8_192

internal data class ThumbnailFileStamp(val absolutePath: String, val lastModifiedMs: Long, val sizeBytes: Long)

internal data class CachedThumbnailEntry(val stamp: ThumbnailFileStamp, val pngBytes: ByteArray) {
    override fun equals(other: Any?): Boolean = other is CachedThumbnailEntry &&
        stamp == other.stamp &&
        pngBytes.contentEquals(other.pngBytes)

    override fun hashCode(): Int = 31 * stamp.hashCode() + pngBytes.contentHashCode()
}

internal fun computeThumbnailTargetSize(sourceWidth: Int, sourceHeight: Int): Pair<Int, Int> =
    computeNormalizedTargetSize(
        orientedWidth = sourceWidth,
        orientedHeight = sourceHeight,
        maxWidth = MAX_THUMBNAIL_WIDTH_PX,
        maxHeight = MAX_THUMBNAIL_HEIGHT_PX,
    )

internal fun computeThumbnailSampleSize(sourceWidth: Int, sourceHeight: Int): Int = computeInSampleSize(
    sourceWidth = sourceWidth,
    sourceHeight = sourceHeight,
    maxWidth = MAX_THUMBNAIL_WIDTH_PX,
    maxHeight = MAX_THUMBNAIL_HEIGHT_PX,
)

/**
 * Offline LRU-cached [BoardThumbnailProvider] backed by `core:ink`'s read-only
 * [findLatestDryPageThumbnail] lookup (`HT1`, `S9-06`).
 *
 * Reads only app-private `cacheDir/dry_pages/` (zero permissions, zero op-log decoding), downscales
 * previews to `<= 320 x 180`, invalidates automatically when file path/mtime/size changes, and
 * clears immediately on [clear] from `MainActivity.onTrimMemory`.
 */
internal class AppBoardThumbnailProvider(
    private val cacheDir: File,
    private val dispatchers: DispatcherProvider,
    maxCacheBytes: Int = THUMBNAIL_CACHE_MAX_BYTES,
    private val encoder: (File) -> ByteArray? = ::encodeDownscaledThumbnailPng,
) : BoardThumbnailProvider {
    private val cache = object : LruCache<String, CachedThumbnailEntry>(maxCacheBytes.coerceAtLeast(1)) {
        override fun sizeOf(key: String, value: CachedThumbnailEntry): Int = value.pngBytes.size.coerceAtLeast(1)
    }

    override suspend fun loadThumbnailPng(boardId: BoardId): ByteArray? = withContext(dispatchers.io) {
        val file = findLatestDryPageThumbnail(cacheDir, boardId)
        if (file == null) {
            cache.remove(boardId.value)
            null
        } else {
            val stamp = ThumbnailFileStamp(file.absolutePath, file.lastModified(), file.length())
            val cached = cache.get(boardId.value)
            if (cached != null && cached.stamp == stamp) {
                cached.pngBytes
            } else {
                val encoded = encoder(file)
                if (encoded != null) {
                    cache.put(boardId.value, CachedThumbnailEntry(stamp, encoded))
                } else {
                    cache.remove(boardId.value)
                }
                encoded
            }
        }
    }

    /** Evicts every cached thumbnail byte array (for example on `onTrimMemory`). */
    fun clear() {
        cache.evictAll()
    }

    /** Current byte count stored inside the thumbnail LRU cache. */
    internal fun cachedSizeBytes(): Int = cache.size()
}

internal fun encodeDownscaledThumbnailPng(file: File): ByteArray? {
    var decoded: Bitmap? = null
    var scaled: Bitmap? = null
    return try {
        val bitmap = decodeBoundedThumbnailBitmap(file)
        decoded = bitmap
        bitmap?.let { source ->
            val target = scaleDownThumbnailIfNeeded(source)
            if (target !== source) scaled = target
            compressThumbnailPng(target)
        }
    } catch (_: IOException) {
        null
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: SecurityException) {
        null
    } finally {
        scaled?.let { if (!it.isRecycled) it.recycle() }
        decoded?.let { if (!it.isRecycled) it.recycle() }
    }
}

private fun decodeBoundedThumbnailBitmap(file: File): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    val w = bounds.outWidth
    val h = bounds.outHeight
    if (w !in 1..MAX_THUMBNAIL_SOURCE_DIMENSION_PX || h !in 1..MAX_THUMBNAIL_SOURCE_DIMENSION_PX) {
        return null
    }
    val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = computeThumbnailSampleSize(w, h)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
}

private fun scaleDownThumbnailIfNeeded(source: Bitmap): Bitmap {
    val (targetW, targetH) = computeThumbnailTargetSize(source.width, source.height)
    return if (source.width == targetW && source.height == targetH) source else source.scale(targetW, targetH)
}

private fun compressThumbnailPng(bitmap: Bitmap): ByteArray? = ByteArrayOutputStream().use { out ->
    if (bitmap.compress(Bitmap.CompressFormat.PNG, THUMBNAIL_PNG_QUALITY, out)) out.toByteArray() else null
}
