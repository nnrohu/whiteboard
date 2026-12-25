package com.chalkmate.feature.board.internal

import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.RotateSelectionUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ElementRotation
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.feature.board.api.RotationFeedback
import kotlin.math.roundToInt

/** Holds ephemeral rotation announcement feedback and executes single-element rotate commands (`RT1`). */
internal class BoardRotationController {
    var feedback: RotationFeedback? = null
        private set

    fun clearFeedback(): Boolean {
        if (feedback == null) return false
        feedback = null
        return true
    }

    @Suppress("LongParameterList")
    suspend fun rotateSelectedElement(
        useCase: RotateSelectionUseCase,
        boardId: BoardId,
        pageId: PageId,
        elementId: ElementId,
        deltaDegrees: Double,
        snapshot: UndoRedoHistory.Snapshot?,
        onCorrupt: () -> Unit,
        awaitNext: suspend () -> UndoRedoHistory.Snapshot,
        onRotated: (ElementId, UndoRedoHistory.Snapshot, PageId) -> Unit,
    ) {
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        val result = useCase.rotateBy(boardId, pageId, elementId, deltaDegrees)
        val failure = result.exceptionOrNull()
        when {
            failure is CorruptOpLogException -> onCorrupt()

            failure != null -> Unit

            else -> {
                val updated = result.getOrNull() ?: return
                feedback = feedbackForAngle(updated.rotation)
                onRotated(updated.id, awaitNext(), pageId)
            }
        }
    }

    @Suppress("LongParameterList")
    suspend fun resetSelectedElement(
        useCase: RotateSelectionUseCase,
        boardId: BoardId,
        pageId: PageId,
        elementId: ElementId,
        snapshot: UndoRedoHistory.Snapshot?,
        onCorrupt: () -> Unit,
        awaitNext: suspend () -> UndoRedoHistory.Snapshot,
        onRotated: (ElementId, UndoRedoHistory.Snapshot, PageId) -> Unit,
    ) {
        val currentRotation = snapshot?.board?.pages?.firstOrNull { it.id == pageId }
            ?.elements?.firstOrNull { it.id == elementId }?.rotation
        if (snapshot?.board?.pages?.none { it.id == pageId } == true || ElementRotation.isZero(currentRotation)) return
        val result = useCase.resetRotation(boardId, pageId, elementId)
        val failure = result.exceptionOrNull()
        when {
            failure is CorruptOpLogException -> onCorrupt()

            failure != null -> Unit

            else -> {
                val updated = result.getOrNull() ?: return
                feedback = RotationFeedback.Reset
                onRotated(updated.id, awaitNext(), pageId)
            }
        }
    }

    private fun feedbackForAngle(rotationDegrees: Double?): RotationFeedback =
        if (ElementRotation.isZero(rotationDegrees)) {
            RotationFeedback.Reset
        } else {
            RotationFeedback.Rotated(ElementRotation.normalizeDegrees(rotationDegrees ?: 0.0).roundToInt())
        }
}
