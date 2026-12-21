package com.chalkmate.feature.home.api

import androidx.compose.runtime.Immutable
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageId

/** Display model for one board row or card backed solely by a `BoardSummary` (`H2`, `F9`). */
@Immutable
data class HomeBoardItem(
    val id: BoardId,
    val title: String,
    val pageCount: Int,
    val editedToday: Boolean,
    val editedWhen: String,
)

/** Dialog state for renaming a board (`BH4`). */
@Immutable
data class RenameBoardDialogState(
    val boardId: BoardId,
    val originalTitle: String,
    val draftTitle: String,
    val isSaving: Boolean = false,
) {
    /** Trimmed draft title length in Unicode code points (1..80 allowed on save). */
    val codePointCount: Int
        get() = draftTitle.codePointCount(0, draftTitle.length)

    /** Save is enabled only when not saving and the trimmed draft is non-empty (`BH4`). */
    val canSave: Boolean
        get() = !isSaving &&
            draftTitle.trim { it.isWhitespace() }.isNotEmpty() &&
            codePointCount <= CanvasOp.BOARD_TITLE_MAX_CODE_POINTS
}

/** Dialog state for confirming a permanent board delete (`BH5`). */
@Immutable
data class DeleteBoardDialogState(
    val boardId: BoardId,
    val title: String,
    val pageCount: Int,
    val isDeleting: Boolean = false,
)

/** One-shot navigation request emitted when creating or tapping a board (`BH2`, `H4`). */
@Immutable
data class HomeOpenBoardEvent(val boardId: BoardId, val pageId: PageId? = null)

/** Immutable UI state exposed by [HomeViewModel] (`H1`–`H5`, `BH1`–`BH5`). */
@Immutable
data class HomeUiState(
    val items: List<HomeBoardItem> = emptyList(),
    val isLoaded: Boolean = false,
    val isCreatingBoard: Boolean = false,
    val renameDialog: RenameBoardDialogState? = null,
    val deleteDialog: DeleteBoardDialogState? = null,
    val lastActionFailed: Boolean = false,
    val openBoardEvent: HomeOpenBoardEvent? = null,
    val focusReturnBoardId: BoardId? = null,
)
