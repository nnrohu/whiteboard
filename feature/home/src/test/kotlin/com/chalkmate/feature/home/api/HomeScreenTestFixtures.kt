package com.chalkmate.feature.home.api

import com.chalkmate.core.model.BoardId

internal object HomeScreenTestFixtures {
    val sampleItems: List<HomeBoardItem> = listOf(
        HomeBoardItem(
            id = BoardId("b_01"),
            title = "Algebra — Quadratic Equations",
            pageCount = 3,
            editedToday = true,
            editedWhen = "10:42",
        ),
        HomeBoardItem(
            id = BoardId("b_02"),
            title = "Physics Lab Notes",
            pageCount = 1,
            editedToday = false,
            editedWhen = "14 Dec",
        ),
        HomeBoardItem(
            id = BoardId("b_03"),
            title = "18 Dec, 09:00",
            pageCount = 5,
            editedToday = false,
            editedWhen = "12 Dec",
        ),
        HomeBoardItem(
            id = BoardId("b_04"),
            title = "Chemistry Balancing Equations",
            pageCount = 2,
            editedToday = false,
            editedWhen = "10 Dec",
        ),
    )

    fun populatedState(): HomeUiState = HomeUiState(
        items = sampleItems,
        isLoaded = true,
    )

    fun emptyState(): HomeUiState = HomeUiState(
        items = emptyList(),
        isLoaded = true,
    )

    fun renameDialogState(): HomeUiState = populatedState().copy(
        renameDialog = RenameBoardDialogState(
            boardId = sampleItems.first().id,
            originalTitle = sampleItems.first().title,
            draftTitle = sampleItems.first().title,
        ),
    )

    fun deleteDialogState(pageCount: Int): HomeUiState = populatedState().copy(
        deleteDialog = DeleteBoardDialogState(
            boardId = sampleItems.first().id,
            title = sampleItems.first().title,
            pageCount = pageCount,
        ),
    )
}
