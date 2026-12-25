package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardPdfOptionsExporter
import com.chalkmate.core.domain.api.ExportedPdf
import com.chalkmate.core.domain.api.PdfExportOptions
import com.chalkmate.core.domain.api.PdfExportScope
import com.chalkmate.core.model.Board
import kotlinx.coroutines.delay

/** In-memory fake [BoardPdfOptionsExporter] recording exported `(Board, PdfExportOptions)` calls (`S14-02`). */
class FakeBoardPdfOptionsExporter(
    private val resultFactory: (Board, PdfExportOptions) -> ExportedPdf = { board, options ->
        val pageCount = if (options.scope == PdfExportScope.CURRENT_PAGE) 1 else board.pages.size.coerceAtLeast(1)
        ExportedPdf(
            fileName = "${board.id.value}.pdf",
            pageCount = pageCount,
            sizeBytes = DEFAULT_PDF_SIZE_BYTES * pageCount,
            shareHandle = "fake://exports/${board.id.value}.pdf",
        )
    },
) : BoardPdfOptionsExporter {
    private val lock = Any()
    private val recorded = mutableListOf<Pair<Board, PdfExportOptions>>()
    private var pendingFailure: Throwable? = null

    var delayMs: Long = 0L

    val calls: List<Pair<Board, PdfExportOptions>>
        get() = synchronized(lock) { recorded.toList() }

    override suspend fun export(board: Board, options: PdfExportOptions): ExportedPdf {
        if (delayMs > 0L) delay(delayMs)
        synchronized(lock) {
            pendingFailure?.let { failure ->
                pendingFailure = null
                throw failure
            }
            recorded += board to options
        }
        return resultFactory(board, options)
    }

    fun failNextWith(error: Throwable) {
        synchronized(lock) { pendingFailure = error }
    }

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
