package com.chalkmate.core.domain.api

import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId

/**
 * Pure-Kotlin read-only provider supplying downscaled cached PNG bytes for individual board pages
 * inside the Board `"Pages"` jump sheet (`PG1`, `S15-02`).
 *
 * Implementations must be strictly cache-only (zero op-log decoding) and return `null` when no
 * cached dry-page preview exists for `(boardId, pageId)`.
 */
fun interface PageThumbnailProvider {
    /** Returns PNG bytes (typically `<= 320 x 180`) for `(boardId, pageId)`, or `null` on cache miss. */
    suspend fun getThumbnailPng(boardId: BoardId, pageId: PageId): ByteArray?
}
