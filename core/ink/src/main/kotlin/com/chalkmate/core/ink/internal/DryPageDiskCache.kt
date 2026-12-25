package com.chalkmate.core.ink.internal

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.toArgb
import com.chalkmate.core.ink.api.DEFAULT_PALETTE_VERSION
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UNSCOPED_DERIVED_FILES_FOLDER
import com.chalkmate.core.model.derivedFilesFolderName
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.Locale

internal const val DRY_PAGE_CACHE_DIR_NAME: String = "dry_pages"
internal const val MAX_CACHED_PAGES: Int = 16
internal const val DISK_CACHE_MIN_STROKES: Int = 16
internal const val REVISION_DISK_CACHE_MIN_STROKES: Int = 1

private const val REVISION_KEY_PREFIX: String = "rev_"
private const val PAGE_TAG_PREFIX: String = "pg_"
private const val PAGE_TAG_HEX_LENGTH: Int = 16

private const val PNG_EXTENSION: String = ".png"
private const val TMP_EXTENSION: String = ".tmp"
private const val PNG_QUALITY: Int = 100

// Two independent 64-bit FNV-1a-style seeds and multipliers plus SplitMix64 finalizer constants.
private const val HASH_SEED_1: Long = -0x340d631b7bdddcdbL
private const val HASH_SEED_2: Long = -0x61c8864680b583ebL
private const val HASH_PRIME_1: Long = 0x100000001b3L
private const val HASH_PRIME_2: Long = -0x40a7b892e31b1a47L
private const val MIX_MULT_1: Long = -0x40a7b892e31b1a47L
private const val MIX_MULT_2: Long = -0x6b2fb644ecceee15L
private const val HASH_SHIFT_A: Int = 30
private const val HASH_SHIFT_B: Int = 27
private const val HASH_SHIFT_C: Int = 31
private const val HEX_BITS_LONG: Int = 64
private const val BYTE_BITS: Int = 8
private const val MISSING_PRESSURE_SENTINEL: Double = -1.0

/**
 * Inputs that uniquely determine a saved dry-page image without decoding any op payloads (`F5`,
 * `F6`). Every field is folded into [computeRevisionImageKey] so a change to any input misses.
 */
internal data class DryPageImageKey(
    val boardId: BoardId?,
    val pageId: PageId,
    val pageRevision: Long,
    val widthPx: Int,
    val heightPx: Int,
    val isDarkTheme: Boolean,
    val paletteTokenHash: String,
    val background: PageBackground = PageBackground.PLAIN,
)

/**
 * Computes an order-independent deterministic 128-bit hash of the page background color, pattern
 * colors, all resolved stroke color tokens, and [paletteVersion] so any token-value change misses
 * (`F6`, `BG4`).
 */
internal fun resolvePaletteTokenHash(
    palette: InkSurfacePalette,
    paletteVersion: String = DEFAULT_PALETTE_VERSION,
): String {
    val hasher = DualHash64()
    hasher.addString(paletteVersion)
    hasher.addInt(palette.pageColor.toArgb())
    hasher.addInt(PageBackgroundSpec.resolveLineColorArgb(palette))
    hasher.addInt(PageBackgroundSpec.resolveDotColorArgb(palette))
    val sortedEntries = palette.strokeColors.entries.sortedBy { it.key }
    hasher.addInt(sortedEntries.size)
    for ((token, color) in sortedEntries) {
        hasher.addString(token)
        hasher.addInt(color.toArgb())
    }
    return hasher.toHexString()
}

@Suppress("LongParameterList")
internal fun dryPageImageKey(
    boardId: BoardId?,
    pageId: PageId,
    pageRevision: Long,
    widthPx: Int,
    heightPx: Int,
    palette: InkSurfacePalette,
    paletteVersion: String = DEFAULT_PALETTE_VERSION,
    background: PageBackground = PageBackground.PLAIN,
): DryPageImageKey {
    val bitmapSize = resolveDryPageBitmapSize(widthPx, heightPx)
    return DryPageImageKey(
        boardId = boardId,
        pageId = pageId,
        pageRevision = pageRevision,
        widthPx = bitmapSize.width,
        heightPx = bitmapSize.height,
        isDarkTheme = palette.isDarkTheme,
        paletteTokenHash = resolvePaletteTokenHash(palette, paletteVersion),
        background = background,
    )
}

/**
 * Computes an opaque 16-hex-char filename prefix (`pg_<h1_hex>_`) for `(boardId, pageId)` so
 * `"Pages"` jump sheet thumbnails can match cached dry-page PNGs without exposing raw IDs (`PG1`).
 */
internal fun pageThumbnailFilePrefix(boardId: BoardId?, pageId: PageId): String {
    val hasher = DualHash64()
    hasher.addInt(if (boardId != null) 1 else 0)
    boardId?.let { hasher.addString(it.value) }
    hasher.addString(pageId.value)
    return "$PAGE_TAG_PREFIX${hasher.toHexString().take(PAGE_TAG_HEX_LENGTH)}_"
}

/**
 * Computes a deterministic relative path (`<board folder>/pg_<page_hex>_rev_<h1_hex>_<h2_hex>`)
 * for [key] without exposing raw board or page ids in `cacheDir/dry_pages`. The board folder lets
 * `core:data` delete one board's images without touching other boards' (ADR 0009); images without
 * a board go in [UNSCOPED_DERIVED_FILES_FOLDER].
 */
internal fun computeRevisionImageKey(key: DryPageImageKey): String {
    val hasher = DualHash64()
    hasher.addInt(if (key.boardId != null) 1 else 0)
    key.boardId?.let { hasher.addString(it.value) }
    hasher.addString(key.pageId.value)
    hasher.addLong(key.pageRevision)
    hasher.addInt(key.widthPx)
    hasher.addInt(key.heightPx)
    hasher.addInt(if (key.isDarkTheme) 1 else 0)
    hasher.addString(key.paletteTokenHash)
    hasher.addInt(key.background.ordinal)
    val folder = key.boardId?.derivedFilesFolderName() ?: UNSCOPED_DERIVED_FILES_FOLDER
    val pagePrefix = pageThumbnailFilePrefix(key.boardId, key.pageId)
    return "$folder/$pagePrefix$REVISION_KEY_PREFIX${hasher.toHexString()}"
}

internal fun resolveDiskCacheLookup(
    diskCache: DryPageDiskCache?,
    targetKey: DryPageCacheKey,
    strokes: List<Element.Stroke>,
    imageKey: DryPageImageKey?,
    allowFingerprintCache: Boolean,
): Pair<DryPageDiskCache?, String?> = when {
    diskCache == null -> null to null

    imageKey != null && strokes.size >= REVISION_DISK_CACHE_MIN_STROKES ->
        diskCache to computeRevisionImageKey(imageKey)

    imageKey == null && allowFingerprintCache && strokes.size >= DISK_CACHE_MIN_STROKES ->
        diskCache to "$UNSCOPED_DERIVED_FILES_FOLDER/${computeDryPageFingerprint(targetKey, strokes)}"

    else -> null to null
}

/**
 * Computes a fast, deterministic 128-bit content fingerprint (two independent 64-bit mixing hashes)
 * for a rendered dry page. Sensitive to key dimensions, theme/page color, stroke order, metadata,
 * resolved ARGB colors, and every point's exact raw coordinates, pressure, and timestamp.
 */
internal fun computeDryPageFingerprint(key: DryPageCacheKey, strokes: List<Element.Stroke>): String {
    val hasher = DualHash64()
    hasher.addString(key.pageId.value)
    hasher.addInt(key.widthPx)
    hasher.addInt(key.heightPx)
    hasher.addInt(if (key.palette.isDarkTheme) 1 else 0)
    hasher.addInt(key.palette.pageColor.toArgb())
    hasher.addInt(key.background.ordinal)
    hasher.addInt(PageBackgroundSpec.resolveLineColorArgb(key.palette))
    hasher.addInt(PageBackgroundSpec.resolveDotColorArgb(key.palette))
    hasher.addInt(strokes.size)

    for (stroke in strokes) {
        val brush = stroke.brush
        hasher.addString(stroke.id.value)
        hasher.addInt(brush.family.ordinal)
        hasher.addString(brush.color.value)
        hasher.addLong(brush.size.toRawBits())
        val rot = stroke.rotation
        if (rot != null && rot != 0.0) hasher.addLong(rot.toRawBits())
        hasher.addInt(key.palette.resolveStrokeArgb(brush.color, brush.family))
        hasher.addInt(stroke.points.size)
        for (point in stroke.points) {
            hasher.addLong(point.x.toRawBits())
            hasher.addLong(point.y.toRawBits())
            hasher.addLong((point.p ?: MISSING_PRESSURE_SENTINEL).toRawBits())
            hasher.addLong(point.t)
        }
    }
    return hasher.toHexString()
}

private class DualHash64 {
    private var h1: Long = HASH_SEED_1
    private var h2: Long = HASH_SEED_2

    fun addInt(value: Int) = addLong(value.toLong())

    fun addLong(value: Long) {
        h1 = (h1 xor value) * HASH_PRIME_1
        h2 = (h2 xor (value.rotateLeft(BYTE_BITS) + HASH_SEED_2)) * HASH_PRIME_2
    }

    fun addString(value: String) {
        addInt(value.length)
        for (i in value.indices) {
            addInt(value[i].code)
        }
    }

    fun toHexString(): String = "%016x_%016x".format(Locale.US, mix64(h1), mix64(h2))

    private fun mix64(input: Long): Long {
        var z = input xor (input ushr HASH_SHIFT_A)
        z *= MIX_MULT_1
        z = z xor (z ushr HASH_SHIFT_B)
        z *= MIX_MULT_2
        return z xor (z ushr HASH_SHIFT_C)
    }

    private fun Long.rotateLeft(bits: Int): Long = (this shl bits) or (this ushr (HEX_BITS_LONG - bits))
}

/**
 * Rebuildable file-backed LRU cache for rendered dry-page PNGs.
 *
 * Keys are relative paths, `<folder>/<name>`, one folder per board. The LRU limit counts files in
 * every folder, plus loose files left by the flat layout used before per-board folders.
 *
 * Separated from Android `Bitmap` APIs so atomic writes, corrupt-file recovery, pruning, and
 * [clear] are fully unit-testable on the JVM without Robolectric.
 */
internal class DryPageFileCache(
    cacheDir: File,
    private val maxCachedPages: Int = MAX_CACHED_PAGES,
    private val clockMs: () -> Long = System::currentTimeMillis,
) {
    val dir: File = File(cacheDir, DRY_PAGE_CACHE_DIR_NAME)
    private val writeLock = Any()

    fun <T> load(fingerprint: String, decode: (File) -> T?): T? {
        val target = pngFile(fingerprint)
        val result = try {
            if (!target.isFile) {
                null
            } else {
                decode(target)
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
        if (result != null) {
            touchQuietly(target)
        } else {
            deleteQuietly(target)
        }
        return result
    }

    fun save(fingerprint: String, write: (OutputStream) -> Boolean): Boolean = synchronized(writeLock) {
        val tmp = File(dir, "$fingerprint$TMP_EXTENSION")
        val target = pngFile(fingerprint)
        try {
            val parent = target.parentFile ?: return false
            if (!parent.exists() && !parent.mkdirs()) return false
            val written = BufferedOutputStream(FileOutputStream(tmp)).use { out ->
                val ok = write(out)
                if (ok) out.flush()
                ok
            }
            if (!written) {
                deleteQuietly(tmp)
                return false
            }
            tmp.setLastModified(clockMs())
            val renamed = tmp.renameTo(target)
            if (!renamed) {
                deleteQuietly(tmp)
                return false
            }
            touchQuietly(target)
            pruneLocked()
            true
        } catch (_: IOException) {
            deleteQuietly(tmp)
            false
        } catch (_: SecurityException) {
            deleteQuietly(tmp)
            false
        }
    }

    fun clear() = synchronized(writeLock) {
        try {
            dir.listFiles()?.forEach { child ->
                if (child.isDirectory) child.deleteRecursively() else child.delete()
            }
        } catch (_: SecurityException) {
            // Cache is rebuildable; ignore best-effort cleanup errors.
        }
    }

    private fun pruneLocked() {
        val children = dir.listFiles() ?: return
        val pngFiles = children.flatMap { child ->
            if (child.isDirectory) child.listFiles()?.filter(::isPng).orEmpty() else listOf(child).filter(::isPng)
        }
        if (pngFiles.size <= maxCachedPages) return
        val excess = pngFiles.sortedBy { it.lastModified() }.take(pngFiles.size - maxCachedPages)
        for (file in excess) {
            deleteQuietly(file)
            file.parentFile?.takeIf { it != dir && it.list().isNullOrEmpty() }?.let(::deleteQuietly)
        }
    }

    private fun isPng(file: File): Boolean = file.isFile && file.name.endsWith(PNG_EXTENSION)

    private fun pngFile(fingerprint: String): File = File(dir, "$fingerprint$PNG_EXTENSION")

    private fun touchQuietly(file: File) {
        try {
            file.setLastModified(clockMs())
        } catch (_: SecurityException) {
            // Best-effort LRU touch.
        }
    }

    private fun deleteQuietly(file: File) {
        try {
            if (file.exists()) file.delete()
        } catch (_: SecurityException) {
            // Best-effort cleanup.
        }
    }
}

/**
 * Rebuildable disk cache storing rendered dry-page PNG bitmaps under `<cacheDir>/dry_pages`.
 *
 * Every method is non-throwing; corrupt, mismatched, or unreadable entries return `null` so the
 * caller cleanly rebuilds from the op log (`O3`).
 */
internal class DryPageDiskCache(
    cacheDir: File,
    maxCachedPages: Int = MAX_CACHED_PAGES,
    clockMs: () -> Long = System::currentTimeMillis,
) {
    private val fileCache = DryPageFileCache(cacheDir = cacheDir, maxCachedPages = maxCachedPages, clockMs = clockMs)

    fun load(fingerprint: String, widthPx: Int, heightPx: Int): Bitmap? {
        if (widthPx <= 0 || heightPx <= 0) return null
        return fileCache.load(fingerprint) { file ->
            decodeValidatedBitmap(file, widthPx, heightPx)
        }
    }

    fun save(fingerprint: String, bitmap: Bitmap): Boolean {
        if (bitmap.isRecycled) return false
        return try {
            fileCache.save(fingerprint) { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
            }
        } catch (_: IllegalStateException) {
            false
        }
    }

    fun clear() = fileCache.clear()

    private fun decodeValidatedBitmap(file: File, widthPx: Int, heightPx: Int): Bitmap? {
        val bitmap = try {
            val options = BitmapFactory.Options().apply {
                inMutable = true
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (_: OutOfMemoryError) {
            null
        } ?: return null

        val isValid = bitmap.width == widthPx &&
            bitmap.height == heightPx &&
            bitmap.isMutable &&
            bitmap.config == Bitmap.Config.ARGB_8888
        return if (isValid) {
            bitmap
        } else {
            bitmap.recycle()
            null
        }
    }
}
