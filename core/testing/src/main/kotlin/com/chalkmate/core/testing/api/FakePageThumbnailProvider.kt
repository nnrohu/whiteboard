package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.PageThumbnailProvider
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId

/**
 * In-memory fake [PageThumbnailProvider] recording `(BoardId, PageId)` lookups with defensive byte
 * copies and one-shot failure injection (`S15-02`, `PG1`).
 */
class FakePageThumbnailProvider : PageThumbnailProvider {
    private val lock = Any()
    private val recorded = mutableListOf<Pair<BoardId, PageId>>()
    private val thumbnails = mutableMapOf<Pair<BoardId, PageId>, ByteArray>()
    private var nextFailure: Throwable? = null

    val calls: List<Pair<BoardId, PageId>>
        get() = synchronized(lock) { recorded.toList() }

    override suspend fun getThumbnailPng(boardId: BoardId, pageId: PageId): ByteArray? {
        val failure = synchronized(lock) {
            recorded += boardId to pageId
            nextFailure.also { nextFailure = null }
        }
        if (failure != null) throw failure
        return synchronized(lock) { thumbnails[boardId to pageId]?.copyOf() }
    }

    fun setThumbnail(boardId: BoardId, pageId: PageId, pngBytes: ByteArray?) = synchronized(lock) {
        val key = boardId to pageId
        if (pngBytes == null) {
            thumbnails.remove(key)
        } else {
            thumbnails[key] = pngBytes.copyOf()
        }
    }

    fun failNextWith(error: Throwable) = synchronized(lock) { nextFailure = error }

    fun reset() = synchronized(lock) {
        recorded.clear()
        thumbnails.clear()
        nextFailure = null
    }
}
