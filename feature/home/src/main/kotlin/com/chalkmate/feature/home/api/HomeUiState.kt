package com.chalkmate.feature.home.api

import androidx.compose.runtime.Immutable
import com.chalkmate.core.domain.api.BoardSortOrder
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

/** Transient feedback emitted after a `.chalkmate` backup import attempt (`BK2`). */
@Immutable
sealed interface HomeImportFeedback {
    /** Import succeeded and added a new board with optional [title]. */
    data class Succeeded(val title: String?) : HomeImportFeedback

    /** Import failed validation or I/O without modifying existing boards. */
    data object Failed : HomeImportFeedback
}

/** Transient feedback emitted after duplicating a board (`BD1`). */
@Immutable
sealed interface HomeDuplicateFeedback {
    /** Duplication succeeded and created a copy with optional [title]. */
    data class Succeeded(val title: String?) : HomeDuplicateFeedback

    /** Duplication failed without modifying the source board. */
    data object Failed : HomeDuplicateFeedback
}

/** Immutable UI state exposed by [HomeViewModel] (`H1`–`H5`, `BH1`–`BH5`, `HS1`, `BK2`, `HT1`, `TP1`, `BD1`). */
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
    val searchQuery: String = "",
    val sortOrder: BoardSortOrder = BoardSortOrder.RECENTLY_EDITED,
    val isImportingBackup: Boolean = false,
    val importFeedback: HomeImportFeedback? = null,
    val templatesSheetVisible: Boolean = false,
    val duplicateFeedback: HomeDuplicateFeedback? = null,
    val thumbnailsByBoardId: Map<BoardId, ByteArray> = emptyMap(),
) {
    /** `true` when the user entered non-blank search text (`HS1`). */
    val hasSearchQuery: Boolean
        get() = searchQuery.isNotBlank()

    /** Filtered and sorted boards rendered by the list or grid (`HS1`). */
    val visibleItems: List<HomeBoardItem>
        get() {
            val trimmed = searchQuery.trim()
            val filtered = if (trimmed.isEmpty()) {
                items
            } else {
                items.filter { it.title.contains(trimmed, ignoreCase = true) }
            }
            return when (sortOrder) {
                BoardSortOrder.RECENTLY_EDITED -> filtered

                BoardSortOrder.TITLE_ASC -> filtered.sortedWith(
                    compareBy(String.CASE_INSENSITIVE_ORDER, HomeBoardItem::title)
                        .thenBy { it.id.value },
                )

                BoardSortOrder.MOST_PAGES -> filtered.sortedWith(
                    compareByDescending(HomeBoardItem::pageCount)
                        .thenBy(String.CASE_INSENSITIVE_ORDER, HomeBoardItem::title)
                        .thenBy { it.id.value },
                )
            }
        }

    /** `true` when boards exist but none match the active search query (`HS1`). */
    val isEmptySearch: Boolean
        get() = isLoaded && items.isNotEmpty() && hasSearchQuery && visibleItems.isEmpty()
}
