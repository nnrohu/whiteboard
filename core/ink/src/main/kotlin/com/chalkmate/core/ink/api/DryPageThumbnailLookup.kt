package com.chalkmate.core.ink.api

import com.chalkmate.core.ink.internal.DRY_PAGE_CACHE_DIR_NAME
import com.chalkmate.core.ink.internal.pageThumbnailFilePrefix
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.derivedFilesFolderName
import java.io.File

private const val THUMBNAIL_PNG_EXTENSION: String = ".png"

/**
 * Read-only lookup returning the newest cached dry-page PNG file for [boardId] under
 * `<cacheDir>/dry_pages/<boardId.derivedFilesFolderName()>/` (`HT1`, `S9-04`).
 *
 * Reuses [DRY_PAGE_CACHE_DIR_NAME] and [derivedFilesFolderName] from `DryPageDiskCache` so
 * hashing stays single-sourced without exposing raw board IDs or decoding op logs. Never modifies
 * or deletes files and never throws on missing or unreadable directories.
 */
fun findLatestDryPageThumbnail(cacheDir: File, boardId: BoardId): File? = try {
    val boardDir = File(File(cacheDir, DRY_PAGE_CACHE_DIR_NAME), boardId.derivedFilesFolderName())
    if (!boardDir.isDirectory) {
        null
    } else {
        boardDir.listFiles()
            ?.asSequence()
            ?.filter { file -> file.isFile && file.name.endsWith(THUMBNAIL_PNG_EXTENSION) && file.length() > 0L }
            ?.maxWithOrNull(compareBy<File> { it.lastModified() }.thenBy { it.name })
    }
} catch (_: SecurityException) {
    null
}

/**
 * Read-only lookup returning the newest cached dry-page PNG file for `(boardId, pageId)` under
 * `<cacheDir>/dry_pages/<boardId.derivedFilesFolderName()>/` (`PG1`, `S15-04`).
 *
 * Matches the opaque `pg_<hex>_` prefix emitted by `DryPageDiskCache` without exposing raw IDs
 * or decoding op logs. Never modifies/deletes files and returns `null` on miss or read error.
 */
fun findLatestDryPageThumbnailForPage(cacheDir: File, boardId: BoardId, pageId: PageId): File? = try {
    val boardDir = File(File(cacheDir, DRY_PAGE_CACHE_DIR_NAME), boardId.derivedFilesFolderName())
    if (!boardDir.isDirectory) {
        null
    } else {
        val prefix = pageThumbnailFilePrefix(boardId, pageId)
        boardDir.listFiles()
            ?.asSequence()
            ?.filter { file ->
                file.isFile &&
                    file.name.startsWith(prefix) &&
                    file.name.endsWith(THUMBNAIL_PNG_EXTENSION) &&
                    file.length() > 0L
            }
            ?.maxWithOrNull(compareBy<File> { it.lastModified() }.thenBy { it.name })
    }
} catch (_: SecurityException) {
    null
}
