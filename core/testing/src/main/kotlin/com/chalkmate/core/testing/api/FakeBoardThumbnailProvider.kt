package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardThumbnailProvider
import com.chalkmate.core.model.BoardId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/**
 * In-memory fake [BoardThumbnailProvider] recording calls with per-board byte overrides, failure
 * injection, optional delay, and an explicit hold/release gate (`S9-03`, `HT1`).
 */
class FakeBoardThumbnailProvider : BoardThumbnailProvider {
    private val lock = Any()
    private val recorded = mutableListOf<BoardId>()
    private val thumbnails = mutableMapOf<BoardId, ByteArray>()
    private var nextFailure: Throwable? = null
    private var loadGate: CompletableDeferred<Unit>? = null

    @Volatile
    var delayMs: Long = 0L

    val calls: List<BoardId>
        get() = synchronized(lock) { recorded.toList() }

    override suspend fun loadThumbnailPng(boardId: BoardId): ByteArray? {
        val (gate, waitMs) = synchronized(lock) {
            recorded += boardId
            loadGate to delayMs
        }
        gate?.await()
        if (waitMs > 0L) delay(waitMs)
        val failure = synchronized(lock) { nextFailure.also { nextFailure = null } }
        if (failure != null) throw failure
        return synchronized(lock) { thumbnails[boardId]?.copyOf() }
    }

    fun setThumbnail(boardId: BoardId, pngBytes: ByteArray?) = synchronized(lock) {
        if (pngBytes == null) {
            thumbnails.remove(boardId)
        } else {
            thumbnails[boardId] = pngBytes.copyOf()
        }
    }

    fun failNextWith(error: Throwable) = synchronized(lock) { nextFailure = error }

    fun hold(): CompletableDeferred<Unit> = synchronized(lock) {
        CompletableDeferred<Unit>().also { loadGate = it }
    }

    fun release() {
        synchronized(lock) { loadGate.also { loadGate = null } }?.complete(Unit)
    }

    fun reset() = synchronized(lock) {
        recorded.clear()
        thumbnails.clear()
        nextFailure = null
        delayMs = 0L
        loadGate = null
    }
}
