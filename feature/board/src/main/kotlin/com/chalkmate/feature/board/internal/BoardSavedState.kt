package com.chalkmate.feature.board.internal

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.feature.board.api.BoardUiState

internal object BoardSavedState {
    private const val KEY_BOARD_ID = "board_id"
    private const val KEY_PAGE_ID = "page_id"
    private const val KEY_SELECTED_TOOL = "selected_tool"
    private const val KEY_LAST_INKING_TOOL = "last_inking_tool"
    private const val KEY_PEN_COLOR = "pen_color"
    private const val KEY_HIGHLIGHTER_COLOR = "highlighter_color"

    fun readSavedBoardId(handle: SavedStateHandle): BoardId? =
        handle.get<String>(KEY_BOARD_ID)?.takeIf(BoardId::isValid)?.let(::BoardId)

    fun readSavedPageId(handle: SavedStateHandle): PageId? =
        handle.get<String>(KEY_PAGE_ID)?.takeIf(PageId::isValid)?.let(::PageId)

    fun readInitialSettings(handle: SavedStateHandle): SessionSettings = mergeToolSettings(
        handle = handle,
        fallback = SessionSettings(),
    ).copy(
        lastBoardId = readSavedBoardId(handle),
        lastPageId = readSavedPageId(handle),
    )

    fun mergeToolSettings(handle: SavedStateHandle, fallback: SessionSettings): SessionSettings {
        val selectedTool = handle.get<String>(KEY_SELECTED_TOOL)?.let(::parseToolOrNull)
            ?: fallback.selectedTool
        val rawInkingTool = handle.get<String>(KEY_LAST_INKING_TOOL)
            ?.let(::parseToolOrNull)
            ?.takeIf { it != DrawingTool.ERASER }
        val lastInkingTool = when {
            selectedTool != DrawingTool.ERASER -> selectedTool
            rawInkingTool != null -> rawInkingTool
            else -> fallback.lastInkingTool
        }
        val penColor = handle.get<String>(KEY_PEN_COLOR)?.takeIf(ColorToken::isValid)?.let(::ColorToken)
            ?: fallback.penColor
        val highlighterColor = handle.get<String>(KEY_HIGHLIGHTER_COLOR)
            ?.takeIf(ColorToken::isValid)
            ?.let(::ColorToken)
            ?: fallback.highlighterColor
        return fallback.copy(
            selectedTool = selectedTool,
            lastInkingTool = lastInkingTool,
            penColor = penColor,
            highlighterColor = highlighterColor,
        )
    }

    fun writeAll(handle: SavedStateHandle, settings: SessionSettings) {
        val boardId = settings.lastBoardId
        if (boardId != null) handle[KEY_BOARD_ID] = boardId.value else handle.remove<String>(KEY_BOARD_ID)
        val pageId = settings.lastPageId
        if (pageId != null) handle[KEY_PAGE_ID] = pageId.value else handle.remove<String>(KEY_PAGE_ID)
        handle[KEY_SELECTED_TOOL] = settings.selectedTool.name
        handle[KEY_LAST_INKING_TOOL] = settings.lastInkingTool.name
        handle[KEY_PEN_COLOR] = settings.penColor.value
        handle[KEY_HIGHLIGHTER_COLOR] = settings.highlighterColor.value
    }

    private fun parseToolOrNull(raw: String): DrawingTool? = DrawingTool.entries.firstOrNull { it.name == raw }
}

internal sealed interface HistoryPageTransition {
    data class SwitchBeforeMutation(val pageId: PageId) : HistoryPageTransition

    data class ShowAfterMutation(val pageId: PageId) : HistoryPageTransition

    data object Stay : HistoryPageTransition
}

internal fun planHistoryPageTransition(
    targetOp: CanvasOp,
    pages: List<Page>,
    currentPageId: PageId?,
): HistoryPageTransition = when (targetOp) {
    is CanvasOp.CreatePage -> pageBeforeRemovedPage(pages, targetOp.pageId)
        ?.takeIf { it != currentPageId }
        ?.let(HistoryPageTransition::SwitchBeforeMutation)
        ?: HistoryPageTransition.Stay

    is CanvasOp.RemovePage -> HistoryPageTransition.ShowAfterMutation(targetOp.pageId)

    is CanvasOp.AddElement,
    is CanvasOp.RemoveElement,
    is CanvasOp.UpdateElement,
    -> targetOp.pageId
        .takeIf { it != currentPageId && pages.any { page -> page.id == it } }
        ?.let(HistoryPageTransition::SwitchBeforeMutation)
        ?: HistoryPageTransition.Stay
}

internal fun resolvePageIdForBoard(board: Board, savedPageId: PageId?, persisted: SessionSettings): PageId {
    val persistedPage = persisted.lastPageId
    val sameBoard = persisted.lastBoardId == null || persisted.lastBoardId == board.id
    return when {
        savedPageId != null && board.pages.any { it.id == savedPageId } -> savedPageId
        sameBoard && persistedPage != null && board.pages.any { it.id == persistedPage } -> persistedPage
        else -> board.pages.first().id
    }
}

internal fun pageBeforeRemovedPage(pages: List<Page>, removedPageId: PageId): PageId? {
    val removedIndex = pages.indexOfFirst { it.id == removedPageId }
    return if (removedIndex > 0) {
        pages[removedIndex - 1].id
    } else {
        pages.firstOrNull { it.id != removedPageId }?.id
    }
}

internal fun projectBoardUiState(
    snapshot: UndoRedoHistory.Snapshot?,
    selectedPageId: PageId?,
    settings: SessionSettings,
    isReady: Boolean,
): BoardUiState {
    val pages = snapshot?.board?.pages.orEmpty()
    val resolvedIndex = when {
        pages.isEmpty() -> -1
        selectedPageId == null -> 0
        else -> pages.indexOfFirst { it.id == selectedPageId }.let { index -> if (index >= 0) index else 0 }
    }
    return BoardUiState(
        boardId = snapshot?.board?.id ?: settings.lastBoardId,
        pages = pages,
        currentPage = pages.getOrNull(resolvedIndex),
        currentPageIndex = resolvedIndex,
        selectedTool = settings.selectedTool,
        lastInkingTool = settings.lastInkingTool,
        penColor = settings.penColor,
        highlighterColor = settings.highlighterColor,
        canUndo = snapshot?.canUndo ?: false,
        canRedo = snapshot?.canRedo ?: false,
        isReady = isReady,
    )
}
