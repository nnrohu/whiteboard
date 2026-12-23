package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardPdfExporter
import com.chalkmate.core.domain.api.ExportedPdf
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import kotlinx.coroutines.delay

/**
 * In-memory fake [BoardPdfExporter] supporting optional delay, one-shot failure injection, and
 * inspection of exported boards without touching Android's `PdfDocument` (`S5-04`).
 */
class FakeBoardPdfExporter(
    private val resultFactory: (Board) -> ExportedPdf = { board ->
        ExportedPdf(
            fileName = "${board.id.value}.pdf",
            pageCount = board.pages.size,
            sizeBytes = DEFAULT_PDF_SIZE_BYTES * board.pages.size.coerceAtLeast(1),
            shareHandle = "fake://exports/${board.id.value}.pdf",
        )
    },
) : BoardPdfExporter {
    private val lock = Any()
    private val recorded = mutableListOf<Board>()
    private var pendingFailure: Throwable? = null

    /** Optional virtual/real delay executed before exporting (supports progress/cancellation tests). */
    var delayMs: Long = 0L

    /** Snapshot of boards passed to [export] in call order. */
    val exportedBoards: List<Board>
        get() = synchronized(lock) { recorded.toList() }

    /** Snapshot of board IDs passed to [export] in call order. */
    val exportedBoardIds: List<BoardId>
        get() = synchronized(lock) { recorded.map { it.id } }

    override suspend fun export(board: Board): ExportedPdf {
        if (delayMs > 0L) delay(delayMs)
        synchronized(lock) {
            pendingFailure?.let { failure ->
                pendingFailure = null
                throw failure
            }
            recorded += board
        }
        return resultFactory(board)
    }

    /** Causes the next [export] call to throw [error]. */
    fun failNextWith(error: Throwable) {
        synchronized(lock) {
            pendingFailure = error
        }
    }

    /** Clears recorded exports, queued failure, and [delayMs]. */
    fun reset() {
        synchronized(lock) {
            recorded.clear()
            pendingFailure = null
            delayMs = 0L
        }
    }

    private companion object {
        const val DEFAULT_PDF_SIZE_BYTES = 1_024L
    }
}
