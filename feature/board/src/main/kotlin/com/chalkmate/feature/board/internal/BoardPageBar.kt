package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.BoardUiState

private const val TRAVERSAL_INDEX_PAGE_BAR = 0f

@Suppress("LongParameterList")
@Composable
internal fun BoardPageBar(
    uiState: BoardUiState,
    placement: PageBarPlacement,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: () -> Unit,
    modifier: Modifier = Modifier,
    showAllBoardsButton: Boolean = false,
    onAllBoardsClick: () -> Unit = {},
    onPageBackgroundSelected: (PageBackground) -> Unit = {},
    onJumpToPage: (PageId) -> Unit = {},
    onSetPageTitle: (PageId, String?) -> Unit = { _, _ -> },
    onReorderPage: (PageId, Int) -> Unit = { _, _ -> },
    onImportPdfClick: () -> Unit = {},
    onPasteClipboard: () -> Unit = {},
    onDuplicatePage: () -> Unit = {},
    onClearPage: () -> Unit = {},
    onAutopilotClick: () -> Unit = {},
    onPresentClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    showZoomControls: Boolean = false,
    onZoomOut: () -> Unit = {},
    onFitPage: () -> Unit = {},
    onZoomIn: () -> Unit = {},
    pageThumbnails: Map<PageId, ByteArray> = emptyMap(),
    onLoadPageThumbnails: () -> Unit = {},
) {
    var showBackgroundMenu by remember { mutableStateOf(false) }
    var showPageListSheet by remember { mutableStateOf(false) }
    var showClearPageDialog by remember { mutableStateOf(false) }
    var editingTitlePageId by remember { mutableStateOf<PageId?>(null) }
    LaunchedEffect(uiState.canChangeBackground) { if (!uiState.canChangeBackground) showBackgroundMenu = false }
    LaunchedEffect(uiState.canJumpToPage) { if (!uiState.canJumpToPage) showPageListSheet = false }
    LaunchedEffect(uiState.canClearPage) { if (!uiState.canClearPage) showClearPageDialog = false }
    LaunchedEffect(uiState.canEditPageTitle) { if (!uiState.canEditPageTitle) editingTitlePageId = null }

    val actions = PageBarActions(
        onPreviousPage = onPreviousPage,
        onNextPage = onNextPage,
        onAddPage = onAddPage,
        onDeletePage = onDeletePage,
        onAllBoardsClick = onAllBoardsClick,
        onToggleBackgroundMenu = { showBackgroundMenu = !showBackgroundMenu },
        onDismissBackgroundMenu = { showBackgroundMenu = false },
        onPageBackgroundSelected = onPageBackgroundSelected,
        onOpenPageList = { showPageListSheet = true },
        onAutopilotClick = onAutopilotClick,
        onPresentClick = onPresentClick,
        onShareClick = onShareClick,
        onSettingsClick = onSettingsClick,
        onZoomOut = onZoomOut,
        onFitPage = onFitPage,
        onZoomIn = onZoomIn,
        onPasteClipboard = onPasteClipboard,
    )
    PageBarPlacementHost(
        uiState = uiState,
        placement = placement,
        actions = actions,
        showBackgroundMenu = showBackgroundMenu,
        showAllBoardsButton = showAllBoardsButton,
        showZoomControls = showZoomControls,
        modifier = modifier.semantics {
            isTraversalGroup = true
            traversalIndex = TRAVERSAL_INDEX_PAGE_BAR
        },
    )
    PageBarOverlays(
        uiState = uiState,
        showPageListSheet = showPageListSheet,
        showClearPageDialog = showClearPageDialog,
        editingTitlePageId = editingTitlePageId,
        onJumpToPage = onJumpToPage,
        onSetPageTitle = onSetPageTitle,
        onReorderPage = onReorderPage,
        onImportPdfClick = onImportPdfClick,
        onDuplicatePage = onDuplicatePage,
        onClearPage = onClearPage,
        onDismissPageList = { showPageListSheet = false },
        onRequestClearPage = { showClearPageDialog = true },
        onDismissClearPage = { showClearPageDialog = false },
        onEditTitle = { pageId -> editingTitlePageId = pageId },
        onDismissEditTitle = { editingTitlePageId = null },
        pageThumbnails = pageThumbnails,
        onLoadPageThumbnails = onLoadPageThumbnails,
    )
}

@Suppress("LongParameterList")
@Composable
private fun PageBarOverlays(
    uiState: BoardUiState,
    showPageListSheet: Boolean,
    showClearPageDialog: Boolean,
    editingTitlePageId: PageId?,
    onJumpToPage: (PageId) -> Unit,
    onSetPageTitle: (PageId, String?) -> Unit,
    onReorderPage: (PageId, Int) -> Unit,
    onImportPdfClick: () -> Unit,
    onDuplicatePage: () -> Unit,
    onClearPage: () -> Unit,
    onDismissPageList: () -> Unit,
    onRequestClearPage: () -> Unit,
    onDismissClearPage: () -> Unit,
    onEditTitle: (PageId) -> Unit,
    onDismissEditTitle: () -> Unit,
    pageThumbnails: Map<PageId, ByteArray>,
    onLoadPageThumbnails: () -> Unit,
) {
    if (showPageListSheet && uiState.canJumpToPage) {
        PageJumpBottomSheet(
            pages = uiState.pages,
            currentPageId = uiState.activePageId,
            onSelectPage = onJumpToPage,
            onEditTitle = onEditTitle,
            canReorderPages = uiState.canReorderPages,
            onReorderPage = onReorderPage,
            canImportPdf = uiState.canImportPdf,
            onImportPdf = onImportPdfClick,
            canDuplicatePage = uiState.canDuplicatePage,
            onDuplicatePage = onDuplicatePage,
            canClearPage = uiState.canClearPage,
            onRequestClearPage = onRequestClearPage,
            pageThumbnails = pageThumbnails,
            onSheetOpened = onLoadPageThumbnails,
            onDismiss = onDismissPageList,
        )
    }
    if (showClearPageDialog && uiState.canClearPage) {
        ClearPageConfirmDialog(
            pageNumber = uiState.pageNumber,
            itemCount = uiState.itemCount,
            onConfirm = onClearPage,
            onDismiss = onDismissClearPage,
        )
    }
    val editingIndex = editingTitlePageId?.let { target -> uiState.pages.indexOfFirst { it.id == target } } ?: -1
    if (editingIndex >= 0 && uiState.canEditPageTitle) {
        val editingPage = uiState.pages[editingIndex]
        EditPageTitleDialog(
            pageId = editingPage.id,
            pageNumber = editingIndex + 1,
            currentTitle = editingPage.title,
            onSave = { title -> onSetPageTitle(editingPage.id, title) },
            onDismiss = onDismissEditTitle,
        )
    }
}

@Composable
private fun PageBarPlacementHost(
    uiState: BoardUiState,
    placement: PageBarPlacement,
    actions: PageBarActions,
    showBackgroundMenu: Boolean,
    showAllBoardsButton: Boolean,
    showZoomControls: Boolean,
    modifier: Modifier = Modifier,
) = when (placement) {
    PageBarPlacement.TOP_BAR -> TopPageBar(
        uiState = uiState,
        actions = actions,
        showBackgroundMenu = showBackgroundMenu,
        showAllBoardsButton = showAllBoardsButton,
        showZoomControls = showZoomControls,
        modifier = modifier,
    )

    PageBarPlacement.BELOW_PAGE -> BelowPagePillBar(
        uiState = uiState,
        actions = actions,
        showBackgroundMenu = showBackgroundMenu,
        showAllBoardsButton = showAllBoardsButton,
        showZoomControls = showZoomControls,
        modifier = modifier,
    )

    PageBarPlacement.END_COLUMN -> EndColumnPageBar(
        uiState = uiState,
        actions = actions,
        showBackgroundMenu = showBackgroundMenu,
        modifier = modifier,
    )
}

private data class PageBarActions(
    val onPreviousPage: () -> Unit,
    val onNextPage: () -> Unit,
    val onAddPage: () -> Unit,
    val onDeletePage: () -> Unit,
    val onAllBoardsClick: () -> Unit,
    val onToggleBackgroundMenu: () -> Unit,
    val onDismissBackgroundMenu: () -> Unit,
    val onPageBackgroundSelected: (PageBackground) -> Unit,
    val onOpenPageList: () -> Unit,
    val onAutopilotClick: () -> Unit,
    val onPresentClick: () -> Unit,
    val onShareClick: () -> Unit,
    val onSettingsClick: () -> Unit,
    val onZoomOut: () -> Unit,
    val onFitPage: () -> Unit,
    val onZoomIn: () -> Unit,
    val onPasteClipboard: () -> Unit,
)

@Composable
internal fun AllBoardsIconButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    PageBarIconButton(
        icon = ChalkmateIcons.AllBoards,
        contentDescription = stringResource(R.string.board_action_all_boards),
        enabled = true,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun TopPageBar(
    uiState: BoardUiState,
    actions: PageBarActions,
    showBackgroundMenu: Boolean,
    showAllBoardsButton: Boolean,
    showZoomControls: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ChalkmateTheme.colors.board.toolbarSurface),
    ) {
        TopPageBarRow(uiState, actions, showBackgroundMenu, showAllBoardsButton, showZoomControls)
        HorizontalDivider(
            thickness = dimensionResource(R.dimen.board_bar_divider_thickness),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun TopPageBarRow(
    uiState: BoardUiState,
    actions: PageBarActions,
    showBackgroundMenu: Boolean,
    showAllBoardsButton: Boolean,
    showZoomControls: Boolean,
) {
    val itemSpacing = ChalkmateDimensions.BarItemSpacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = ChalkmateDimensions.BarPadding, vertical = itemSpacing),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        if (showAllBoardsButton) {
            AllBoardsIconButton(onClick = actions.onAllBoardsClick)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageBarControls(uiState, actions, showBackgroundMenu) {
                PageCounterButton(uiState.pageNumber, uiState.pageCount, uiState.canJumpToPage, actions.onOpenPageList)
            }
        }
        if (showZoomControls) {
            BoardZoomControls(
                viewport = uiState.viewport,
                enabled = !uiState.isCorrupt,
                isVertical = false,
                onZoomOut = actions.onZoomOut,
                onFitPage = actions.onFitPage,
                onZoomIn = actions.onZoomIn,
            )
        }
        if (uiState.hasClipboardItems) {
            PastePageBarButton(enabled = uiState.canPaste, onClick = actions.onPasteClipboard)
        }
        PageBarUtilityButtons(
            onAutopilotClick = actions.onAutopilotClick,
            onPresentClick = actions.onPresentClick,
            onShareClick = actions.onShareClick,
            onSettingsClick = actions.onSettingsClick,
        )
    }
}

@Composable
private fun BelowPagePillBar(
    uiState: BoardUiState,
    actions: PageBarActions,
    showBackgroundMenu: Boolean,
    showAllBoardsButton: Boolean,
    showZoomControls: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = ChalkmateTheme.colors.board.toolbarSurface,
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        border = BorderStroke(
            dimensionResource(R.dimen.board_page_edge_stroke),
            MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        if (showAllBoardsButton) {
            BelowPageCompactRows(uiState, actions, showBackgroundMenu, showZoomControls)
        } else {
            BelowPageSingleRow(uiState, actions, showBackgroundMenu)
        }
    }
}

@Composable
private fun BelowPageCompactRows(
    uiState: BoardUiState,
    actions: PageBarActions,
    showBackgroundMenu: Boolean,
    showZoomControls: Boolean,
) {
    val itemSpacing = ChalkmateDimensions.BarItemSpacing
    Column(
        modifier = Modifier.padding(horizontal = ChalkmateDimensions.BarPadding, vertical = itemSpacing),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (uiState.pageCount > 0) {
                PageCounterButton(uiState.pageNumber, uiState.pageCount, uiState.canJumpToPage, actions.onOpenPageList)
            }
            if (showZoomControls) {
                BoardZoomControls(
                    viewport = uiState.viewport,
                    enabled = !uiState.isCorrupt,
                    isVertical = false,
                    onZoomOut = actions.onZoomOut,
                    onFitPage = actions.onFitPage,
                    onZoomIn = actions.onZoomIn,
                )
            }
            if (uiState.hasClipboardItems) {
                PastePageBarButton(enabled = uiState.canPaste, onClick = actions.onPasteClipboard)
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AllBoardsIconButton(onClick = actions.onAllBoardsClick)
            PageBarControls(uiState, actions, showBackgroundMenu, pageCounter = null)
            PageBarUtilityButtons(
                onAutopilotClick = actions.onAutopilotClick,
                onPresentClick = actions.onPresentClick,
                onShareClick = actions.onShareClick,
                onSettingsClick = actions.onSettingsClick,
            )
        }
    }
}

@Composable
private fun BelowPageSingleRow(uiState: BoardUiState, actions: PageBarActions, showBackgroundMenu: Boolean) {
    val itemSpacing = ChalkmateDimensions.BarItemSpacing
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = ChalkmateDimensions.BarPadding, vertical = itemSpacing),
        horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageBarControls(uiState, actions, showBackgroundMenu) {
            PageCounterButton(uiState.pageNumber, uiState.pageCount, uiState.canJumpToPage, actions.onOpenPageList)
        }
        if (uiState.hasClipboardItems) {
            PastePageBarButton(enabled = uiState.canPaste, onClick = actions.onPasteClipboard)
        }
        PageBarUtilityButtons(
            onAutopilotClick = actions.onAutopilotClick,
            onPresentClick = actions.onPresentClick,
            onShareClick = actions.onShareClick,
            onSettingsClick = actions.onSettingsClick,
        )
    }
}

@Composable
private fun EndColumnPageBar(
    uiState: BoardUiState,
    actions: PageBarActions,
    showBackgroundMenu: Boolean,
    modifier: Modifier = Modifier,
) {
    val barPadding = ChalkmateDimensions.BarPadding
    val minWidth = dimensionResource(R.dimen.board_vertical_page_bar_min_width)
    val maxWidth = dimensionResource(R.dimen.board_vertical_page_bar_max_width)
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(ChalkmateTheme.colors.board.toolbarSurface),
    ) {
        VerticalDivider(
            thickness = dimensionResource(R.dimen.board_bar_divider_thickness),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical))
                .verticalScroll(rememberScrollState())
                .widthIn(min = minWidth, max = maxWidth)
                .padding(barPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PageBarControls(uiState, actions, showBackgroundMenu) {
                PageCounterButton(
                    pageNumber = uiState.pageNumber,
                    pageCount = uiState.pageCount,
                    enabled = uiState.canJumpToPage,
                    onClick = actions.onOpenPageList,
                    modifier = Modifier.widthIn(max = maxWidth - barPadding * 2),
                )
            }
            if (uiState.hasClipboardItems) {
                PastePageBarButton(enabled = uiState.canPaste, onClick = actions.onPasteClipboard)
            }
            PageBarUtilityButtons(
                onAutopilotClick = actions.onAutopilotClick,
                onPresentClick = actions.onPresentClick,
                onShareClick = actions.onShareClick,
                onSettingsClick = actions.onSettingsClick,
            )
        }
    }
}

@Composable
private fun PageBarControls(
    uiState: BoardUiState,
    actions: PageBarActions,
    showBackgroundMenu: Boolean,
    pageCounter: (@Composable () -> Unit)?,
) {
    val hasPages = uiState.pageCount > 0
    val canAdd = uiState.isReady && hasPages && !uiState.isCorrupt
    val pageTarget = if (uiState.pageNumber > 0) uiState.pageNumber else 1

    PageBarIconButton(
        icon = ChalkmateIcons.PreviousPage,
        contentDescription = stringResource(R.string.board_page_previous),
        enabled = uiState.canGoPrevious,
        onClick = actions.onPreviousPage,
    )
    if (hasPages && pageCounter != null) {
        pageCounter()
    }
    PageBarIconButton(
        icon = ChalkmateIcons.NextPage,
        contentDescription = stringResource(R.string.board_page_next),
        enabled = uiState.canGoNext,
        onClick = actions.onNextPage,
    )
    PageBarIconButton(
        icon = ChalkmateIcons.Add,
        contentDescription = stringResource(R.string.board_page_add_description, pageTarget),
        enabled = canAdd,
        onClick = actions.onAddPage,
    )
    PageBarIconButton(
        icon = ChalkmateIcons.DeletePage,
        contentDescription = stringResource(R.string.board_page_delete_description, pageTarget),
        enabled = uiState.canDeletePage,
        onClick = actions.onDeletePage,
    )
    PageBackgroundButton(
        currentBackground = uiState.currentPageBackground,
        enabled = uiState.canChangeBackground,
        expanded = showBackgroundMenu,
        onToggleMenu = actions.onToggleBackgroundMenu,
        onDismissMenu = actions.onDismissBackgroundMenu,
        onSelectBackground = actions.onPageBackgroundSelected,
    )
}
