package com.chalkmate.feature.board.internal

import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DeleteElementsUseCase
import com.chalkmate.core.domain.api.DuplicateElementsUseCase
import com.chalkmate.core.domain.api.MoveElementsUseCase
import com.chalkmate.core.domain.api.SetPageTitleUseCase
import com.chalkmate.core.domain.api.SnapSelectionToShapeUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.feature.board.api.ShapeSnapFeedback

/**
 * Holds ephemeral Lasso selection state and runs page-title / lasso batch writes outside
 * `BoardViewModel` so `SessionSettings` remains untouched and history changes prune stale IDs.
 */
internal class BoardLassoController {
    var isLassoActive: Boolean = false
        private set

    var selectedElementIds: List<ElementId> = emptyList()
        private set

    fun activate(): Boolean {
        if (isLassoActive) return false
        isLassoActive = true
        selectedElementIds = emptyList()
        return true
    }

    fun exit() {
        isLassoActive = false
        selectedElementIds = emptyList()
    }

    fun clearSelection(): Boolean {
        if (selectedElementIds.isEmpty()) return false
        selectedElementIds = emptyList()
        return true
    }

    fun updateSelection(elementIds: List<ElementId>, snapshot: UndoRedoHistory.Snapshot?, pageId: PageId?): Boolean {
        val validIds = pageElementIds(snapshot, pageId)
        val filtered = elementIds.distinct().filter { it in validIds }
        val changed = isLassoActive && filtered != selectedElementIds
        if (changed) selectedElementIds = filtered
        return changed
    }

    fun clearIfAnyMissing(snapshot: UndoRedoHistory.Snapshot, pageId: PageId?) {
        if (selectedElementIds.isEmpty()) return
        val validIds = pageElementIds(snapshot, pageId)
        if (selectedElementIds.any { it !in validIds }) {
            selectedElementIds = emptyList()
        }
    }

    fun selectCopiesInSnapshot(copyIds: List<ElementId>, snapshot: UndoRedoHistory.Snapshot, pageId: PageId) {
        val validIds = pageElementIds(snapshot, pageId)
        selectedElementIds = copyIds.filter { it in validIds }
    }

    fun pageElementIds(snapshot: UndoRedoHistory.Snapshot?, pageId: PageId?): Set<ElementId> {
        if (snapshot == null || pageId == null) return emptySet()
        return snapshot.board.pages.firstOrNull { it.id == pageId }?.elements?.map { it.id }?.toSet().orEmpty()
    }

    suspend fun setPageTitleIfChanged(
        useCase: SetPageTitleUseCase,
        boardId: BoardId,
        pageId: PageId,
        rawTitle: String?,
        snapshot: UndoRedoHistory.Snapshot?,
        awaitNext: suspend () -> Unit,
    ) {
        val page = snapshot?.board?.pages?.firstOrNull { it.id == pageId } ?: return
        val normalized = rawTitle?.trim()?.ifEmpty { null }
        if (page.title == normalized) return
        val appended = useCase(boardId, pageId, rawTitle)
        if (appended != null) awaitNext()
    }

    @Suppress("LongParameterList")
    suspend fun moveSelection(
        useCase: MoveElementsUseCase,
        boardId: BoardId,
        pageId: PageId,
        elementIds: List<ElementId>,
        dx: Double,
        dy: Double,
        snapshot: UndoRedoHistory.Snapshot?,
        awaitNext: suspend () -> Unit,
    ) {
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        val appended = useCase(boardId, pageId, elementIds, dx, dy)
        if (appended.isNotEmpty()) awaitNext()
    }

    @Suppress("LongParameterList")
    suspend fun duplicateSelection(
        useCase: DuplicateElementsUseCase,
        boardId: BoardId,
        pageId: PageId,
        targetIds: List<ElementId>,
        snapshot: UndoRedoHistory.Snapshot?,
        onCorrupt: () -> Unit,
        awaitNext: suspend () -> UndoRedoHistory.Snapshot,
    ) {
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        val result = useCase(boardId, pageId, targetIds)
        val failure = result.exceptionOrNull()
        if (failure is CorruptOpLogException) {
            onCorrupt()
        } else if (failure == null) {
            val copyIds = result.getOrThrow()
            if (copyIds.isNotEmpty()) {
                val nextSnap = awaitNext()
                selectCopiesInSnapshot(copyIds, nextSnap, pageId)
            }
        }
    }

    @Suppress("LongParameterList")
    suspend fun deleteSelection(
        useCase: DeleteElementsUseCase,
        boardId: BoardId,
        pageId: PageId,
        targetIds: List<ElementId>,
        snapshot: UndoRedoHistory.Snapshot?,
        awaitNext: suspend () -> Unit,
    ) {
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        val appended = useCase(boardId, pageId, targetIds)
        if (appended.isNotEmpty()) {
            selectedElementIds = emptyList()
            awaitNext()
        }
    }
}

/** Holds ephemeral Ink-to-Shape announcement feedback and executes snap commands (`IS1`). */
internal class BoardShapeSnapController {
    var feedback: ShapeSnapFeedback? = null
        private set

    fun clearFeedback(): Boolean {
        if (feedback == null) return false
        feedback = null
        return true
    }

    @Suppress("LongParameterList")
    suspend fun snapSelectedStroke(
        useCase: SnapSelectionToShapeUseCase,
        boardId: BoardId,
        pageId: PageId,
        strokeId: ElementId,
        snapshot: UndoRedoHistory.Snapshot?,
        onCorrupt: () -> Unit,
        awaitNext: suspend () -> UndoRedoHistory.Snapshot,
        onSnapped: (ElementId, UndoRedoHistory.Snapshot, PageId) -> Unit,
    ) {
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        val result = useCase(boardId, pageId, strokeId)
        val failure = result.exceptionOrNull()
        when {
            failure is CorruptOpLogException -> onCorrupt()

            failure != null -> feedback = ShapeSnapFeedback.Unrecognized

            else -> {
                val shape = result.getOrNull()
                if (shape == null) {
                    feedback = ShapeSnapFeedback.Unrecognized
                } else {
                    feedback = ShapeSnapFeedback.Snapped(shape.shape)
                    onSnapped(shape.id, awaitNext(), pageId)
                }
            }
        }
    }
}
