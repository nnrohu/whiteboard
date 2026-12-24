package com.chalkmate.feature.board.internal

import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.ElementClipboard
import com.chalkmate.core.domain.api.ImportPdfPagesUseCase
import com.chalkmate.core.domain.api.PasteElementsUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.feature.board.api.ClipboardFeedback
import com.chalkmate.feature.board.api.PdfImportFeedback

/**
 * Ephemeral state and command runners for Sprint 10 PDF import and cross-page copy/paste
 * (`PI1`, `CP1`, `S10-04`).
 */
internal class BoardClassroomV2Controller {
    var isImportingPdf: Boolean = false
        private set

    var hasClipboardItems: Boolean = false
        private set

    var pdfImportFeedback: PdfImportFeedback? = null
        private set

    var clipboardFeedback: ClipboardFeedback? = null
        private set

    fun syncClipboardPresence(nonEmpty: Boolean): Boolean {
        val changed = hasClipboardItems != nonEmpty
        hasClipboardItems = nonEmpty
        return changed
    }

    fun clearPdfImportFeedback(): Boolean {
        if (pdfImportFeedback == null) return false
        pdfImportFeedback = null
        return true
    }

    fun clearClipboardFeedback(): Boolean {
        if (clipboardFeedback == null) return false
        clipboardFeedback = null
        return true
    }

    fun copySelection(
        clipboard: ElementClipboard,
        boardId: BoardId,
        pageId: PageId,
        selectedIds: List<ElementId>,
        snapshot: UndoRedoHistory.Snapshot?,
    ): Boolean {
        val targetIds = selectedIds.toSet()
        val matched = snapshot?.board?.pages
            ?.firstOrNull { it.id == pageId }
            ?.elements
            ?.filter { it.id in targetIds }
            .orEmpty()
        return if (matched.isEmpty()) {
            false
        } else {
            clipboard.copy(boardId, pageId, matched)
            hasClipboardItems = true
            clipboardFeedback = ClipboardFeedback.Copied(matched.size)
            true
        }
    }

    @Suppress("LongParameterList")
    suspend fun pasteClipboard(
        useCase: PasteElementsUseCase,
        boardId: BoardId,
        pageId: PageId,
        snapshot: UndoRedoHistory.Snapshot?,
        awaitNext: suspend () -> UndoRedoHistory.Snapshot,
        selectPasted: (List<ElementId>, UndoRedoHistory.Snapshot, PageId) -> Unit,
    ) {
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        val pastedOps = useCase(boardId, pageId)
        if (pastedOps.isNotEmpty()) {
            clipboardFeedback = ClipboardFeedback.Pasted(pastedOps.size)
            val nextSnap = awaitNext()
            selectPasted(pastedOps.map { it.element.id }, nextSnap, pageId)
        }
    }

    @Suppress("LongParameterList")
    suspend fun importPdf(
        useCase: ImportPdfPagesUseCase,
        boardId: BoardId,
        afterPageId: PageId?,
        uri: String,
        onStateChanged: () -> Unit,
        onCorrupt: () -> Unit,
        onImportedPageReady: suspend (PageId) -> Unit,
    ) {
        isImportingPdf = true
        pdfImportFeedback = null
        onStateChanged()
        try {
            val result = useCase(boardId, afterPageId, uri)
            val failure = result.exceptionOrNull()
            when {
                failure is CorruptOpLogException -> onCorrupt()

                failure != null -> pdfImportFeedback = PdfImportFeedback.Failed

                else -> {
                    val summary = result.getOrThrow()
                    pdfImportFeedback = PdfImportFeedback.Imported(
                        importedCount = summary.importedPageCount,
                        totalSourcePages = summary.totalSourcePages,
                        truncated = summary.truncated,
                    )
                    onImportedPageReady(summary.firstImportedPageId)
                }
            }
        } finally {
            isImportingPdf = false
            onStateChanged()
        }
    }
}
