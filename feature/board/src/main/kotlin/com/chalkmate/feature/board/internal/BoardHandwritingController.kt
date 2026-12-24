package com.chalkmate.feature.board.internal

import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.RecognizeStrokesResult
import com.chalkmate.core.domain.api.RecognizeStrokesToTextUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.feature.board.api.HandwritingFeedback

/** Holds ephemeral Handwriting-to-Text announcement feedback and runs conversion commands (`HR2`). */
internal class BoardHandwritingController {
    var feedback: HandwritingFeedback? = null
        private set

    fun clearFeedback(): Boolean {
        if (feedback == null) return false
        feedback = null
        return true
    }

    @Suppress("LongParameterList")
    suspend fun convertSelectionToText(
        useCase: RecognizeStrokesToTextUseCase,
        boardId: BoardId,
        pageId: PageId,
        strokeIds: Set<ElementId>,
        snapshot: UndoRedoHistory.Snapshot?,
        onCorrupt: () -> Unit,
        awaitNext: suspend () -> UndoRedoHistory.Snapshot,
        onConverted: (ElementId, UndoRedoHistory.Snapshot, PageId) -> Unit,
    ) {
        if (strokeIds.isEmpty() || snapshot?.board?.pages?.none { it.id == pageId } == true) return
        val result = useCase(boardId, pageId, strokeIds)
        val failure = result.exceptionOrNull()
        if (failure is CorruptOpLogException) {
            onCorrupt()
            return
        }
        val outcome = result.getOrNull()
        when (outcome) {
            is RecognizeStrokesResult.Converted -> {
                feedback = HandwritingFeedback.Converted
                onConverted(outcome.element.id, awaitNext(), pageId)
            }

            is RecognizeStrokesResult.ModelNotDownloaded -> {
                feedback = HandwritingFeedback.ModelNotDownloaded(outcome.language)
            }

            RecognizeStrokesResult.Unrecognized, null -> {
                feedback = HandwritingFeedback.Unrecognized
            }

            RecognizeStrokesResult.InvalidSelection -> Unit
        }
    }
}
