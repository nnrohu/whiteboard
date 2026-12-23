package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardImageExporter
import com.chalkmate.core.domain.api.ExportedImage
import com.chalkmate.core.domain.api.MIME_TYPE_PNG
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/**
 * In-memory fake [BoardImageExporter] recording every call and supporting success, failure
 * injection, optional virtual/real delay, and an explicit hold/release gate (`S6-04`).
 */
class FakeBoardImageExporter(
    private val resultFactory: (BoardId, PageId) -> Result<ExportedImage> = { boardId, pageId ->
        Result.success(
            ExportedImage(
                uri = "fake://exports/${boardId.value}/${pageId.value}.png",
                displayName = "${pageId.value}.png",
                mimeType = MIME_TYPE_PNG,
                sizeBytes = DEFAULT_PNG_SIZE_BYTES,
            ),
        )
    },
) : BoardImageExporter {
    private val lock = Any()
    private val recorded = mutableListOf<Pair<BoardId, PageId>>()
    private var nextResult: Result<ExportedImage>? = null
    private var exportGate: CompletableDeferred<Unit>? = null

    /** Optional delay executed before returning (supports progress/cancellation tests). */
    @Volatile
    var delayMs: Long = 0L

    /** Snapshot of `(boardId, pageId)` calls passed to [exportPagePng] in call order. */
    val calls: List<Pair<BoardId, PageId>>
        get() = synchronized(lock) { recorded.toList() }

    override suspend fun exportPagePng(boardId: BoardId, pageId: PageId): Result<ExportedImage> {
        val (gate, waitMs) = synchronized(lock) {
            recorded += boardId to pageId
            exportGate to delayMs
        }
        gate?.await()
        if (waitMs > 0L) delay(waitMs)
        val overrideResult = synchronized(lock) { nextResult.also { nextResult = null } }
        return overrideResult ?: resultFactory(boardId, pageId)
    }

    /** Causes the next [exportPagePng] call to return `Result.failure(error)`. */
    fun failNextWith(error: Throwable) = synchronized(lock) { nextResult = Result.failure(error) }

    /** Causes the next [exportPagePng] call to return `Result.success(image)`. */
    fun succeedNextWith(image: ExportedImage) = synchronized(lock) { nextResult = Result.success(image) }

    /** Suspends subsequent [exportPagePng] calls until [release] or the returned deferred completes. */
    fun hold(): CompletableDeferred<Unit> = synchronized(lock) {
        CompletableDeferred<Unit>().also { exportGate = it }
    }

    /** Releases and clears the active suspension gate set by [hold]. */
    fun release() {
        synchronized(lock) { exportGate.also { exportGate = null } }?.complete(Unit)
    }

    /** Clears recorded calls, queued result override, [delayMs], and any active hold gate. */
    fun reset() = synchronized(lock) {
        recorded.clear()
        nextResult = null
        delayMs = 0L
        exportGate = null
    }

    private companion object {
        const val DEFAULT_PNG_SIZE_BYTES = 2_048L
    }
}
