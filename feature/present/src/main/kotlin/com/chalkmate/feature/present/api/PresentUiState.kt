package com.chalkmate.feature.present.api

import androidx.compose.runtime.Immutable
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page

/** Navigation / [androidx.lifecycle.SavedStateHandle] key specifying the board ID to present (`S6-08`). */
const val PRESENT_BOARD_ID_ARG: String = "boardId"

/** Optional navigation / [androidx.lifecycle.SavedStateHandle] key specifying the starting page ID (`S6-08`). */
const val PRESENT_INITIAL_PAGE_ID_ARG: String = "initialPageId"

/** Read-only snapshot passed into the `PresentScreen` canvas slot (`PR1`, `S6-08`, `S6-10`). */
@Immutable
data class PresentPageSlotState(
    val boardId: BoardId,
    val page: Page,
    val pageRevision: Long?,
    val laserEnabled: Boolean,
    val onCanvasTap: () -> Unit,
)

/** Error classification rendered by [PresentScreen] (`PR1`, `PR2`, `S6-08`). */
@Immutable
enum class PresentErrorKind {
    /** The board's op log could not be decoded; never renders an empty canvas and is not retryable. */
    CORRUPT_BOARD,

    /** The requested board ID is absent, invalid, or has no presentable pages. */
    MISSING_BOARD,

    /** A transient failure interrupted reading the board and may be retried. */
    LOAD_FAILED,
}

/** Immutable UI state exposed by [PresentViewModel] (`S6-08`). */
@Immutable
data class PresentUiState(
    val isLoading: Boolean = true,
    val boardId: BoardId? = null,
    val boardTitle: String? = null,
    val pages: List<Page> = emptyList(),
    val activePageIndex: Int = 0,
    val pageRevision: Long? = null,
    val isChromeVisible: Boolean = true,
    val isLaserEnabled: Boolean = false,
    val isPageListOpen: Boolean = false,
    val errorKind: PresentErrorKind? = null,
) {
    /** Currently displayed [Page], or `null` while loading, empty, or in an error state. */
    val activePage: Page?
        get() = if (errorKind == null) pages.getOrNull(activePageIndex) else null

    /** 1-based page number for `"Page n of m"`, or `0` when no page is displayed. */
    val pageNumber: Int
        get() = if (activePage != null) activePageIndex + 1 else 0

    /** Total number of pages on the active board. */
    val pageCount: Int
        get() = pages.size

    /** Whether stepping to the previous page is currently enabled. */
    val canGoPrevious: Boolean
        get() = !isLoading && errorKind == null && activePageIndex > 0

    /** Whether stepping to the next page is currently enabled. */
    val canGoNext: Boolean
        get() = !isLoading && errorKind == null && activePageIndex in 0 until pages.lastIndex
}
