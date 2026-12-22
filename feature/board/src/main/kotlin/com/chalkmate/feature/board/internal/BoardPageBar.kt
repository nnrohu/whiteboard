package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.BoardUiState

private const val DISABLED_ICON_ALPHA = 0.38f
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
    showZoomControls: Boolean = false,
    onZoomOut: () -> Unit = {},
    onFitPage: () -> Unit = {},
    onZoomIn: () -> Unit = {},
) {
    val groupModifier = modifier.semantics {
        isTraversalGroup = true
        traversalIndex = TRAVERSAL_INDEX_PAGE_BAR
    }

    when (placement) {
        PageBarPlacement.TOP_BAR -> TopPageBar(
            uiState = uiState,
            onPreviousPage = onPreviousPage,
            onNextPage = onNextPage,
            onAddPage = onAddPage,
            onDeletePage = onDeletePage,
            showAllBoardsButton = showAllBoardsButton,
            onAllBoardsClick = onAllBoardsClick,
            showZoomControls = showZoomControls,
            onZoomOut = onZoomOut,
            onFitPage = onFitPage,
            onZoomIn = onZoomIn,
            modifier = groupModifier,
        )

        PageBarPlacement.BELOW_PAGE -> BelowPagePillBar(
            uiState = uiState,
            onPreviousPage = onPreviousPage,
            onNextPage = onNextPage,
            onAddPage = onAddPage,
            onDeletePage = onDeletePage,
            showAllBoardsButton = showAllBoardsButton,
            onAllBoardsClick = onAllBoardsClick,
            showZoomControls = showZoomControls,
            onZoomOut = onZoomOut,
            onFitPage = onFitPage,
            onZoomIn = onZoomIn,
            modifier = groupModifier,
        )

        PageBarPlacement.END_COLUMN -> EndColumnPageBar(
            uiState = uiState,
            onPreviousPage = onPreviousPage,
            onNextPage = onNextPage,
            onAddPage = onAddPage,
            onDeletePage = onDeletePage,
            modifier = groupModifier,
        )
    }
}

@Composable
internal fun AllBoardsIconButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val targetMin = dimensionResource(R.dimen.board_touch_target_min)
    val iconSize = dimensionResource(R.dimen.board_tool_icon_size)
    IconButton(
        onClick = onClick,
        modifier = modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = BoardIcons.AllBoards,
            contentDescription = stringResource(R.string.board_action_all_boards),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun TopPageBar(
    uiState: BoardUiState,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: () -> Unit,
    showAllBoardsButton: Boolean,
    onAllBoardsClick: () -> Unit,
    showZoomControls: Boolean,
    onZoomOut: () -> Unit,
    onFitPage: () -> Unit,
    onZoomIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val barSurface = ChalkmateTheme.colors.board.toolbarSurface
    val dividerThickness = dimensionResource(R.dimen.board_bar_divider_thickness)
    val barPadding = dimensionResource(R.dimen.board_bar_padding)
    val itemSpacing = dimensionResource(R.dimen.board_bar_item_spacing)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barSurface),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                )
                .padding(horizontal = barPadding, vertical = itemSpacing),
            contentAlignment = Alignment.Center,
        ) {
            if (showAllBoardsButton) {
                AllBoardsIconButton(
                    onClick = onAllBoardsClick,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageBarControls(
                    uiState = uiState,
                    onPreviousPage = onPreviousPage,
                    onNextPage = onNextPage,
                    onAddPage = onAddPage,
                    onDeletePage = onDeletePage,
                    pageCounter = {
                        PageCounterText(uiState.pageNumber, uiState.pageCount, Modifier.weight(1f, fill = false))
                    },
                )
            }
            if (showZoomControls) {
                BoardZoomControls(
                    viewport = uiState.viewport,
                    enabled = !uiState.isCorrupt,
                    isVertical = false,
                    onZoomOut = onZoomOut,
                    onFitPage = onFitPage,
                    onZoomIn = onZoomIn,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }
        HorizontalDivider(
            thickness = dividerThickness,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun BelowPagePillBar(
    uiState: BoardUiState,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: () -> Unit,
    showAllBoardsButton: Boolean,
    onAllBoardsClick: () -> Unit,
    showZoomControls: Boolean,
    onZoomOut: () -> Unit,
    onFitPage: () -> Unit,
    onZoomIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChalkmateTheme.colors
    val cornerRadius = dimensionResource(R.dimen.board_bar_corner_radius)
    val borderStroke = dimensionResource(R.dimen.board_page_edge_stroke)
    val barPadding = dimensionResource(R.dimen.board_bar_padding)
    val itemSpacing = dimensionResource(R.dimen.board_bar_item_spacing)

    Surface(
        modifier = modifier,
        color = colors.board.toolbarSurface,
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(borderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        BelowPagePillContent(
            uiState = uiState,
            barPadding = barPadding,
            itemSpacing = itemSpacing,
            showAllBoardsButton = showAllBoardsButton,
            onAllBoardsClick = onAllBoardsClick,
            showZoomControls = showZoomControls,
            onZoomOut = onZoomOut,
            onFitPage = onFitPage,
            onZoomIn = onZoomIn,
            onPreviousPage = onPreviousPage,
            onNextPage = onNextPage,
            onAddPage = onAddPage,
            onDeletePage = onDeletePage,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun BelowPagePillContent(
    uiState: BoardUiState,
    barPadding: androidx.compose.ui.unit.Dp,
    itemSpacing: androidx.compose.ui.unit.Dp,
    showAllBoardsButton: Boolean,
    onAllBoardsClick: () -> Unit,
    showZoomControls: Boolean,
    onZoomOut: () -> Unit,
    onFitPage: () -> Unit,
    onZoomIn: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: () -> Unit,
) {
    if (showAllBoardsButton) {
        Column(
            modifier = Modifier.padding(horizontal = barPadding, vertical = itemSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(itemSpacing),
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (uiState.pageCount > 0) {
                    PageCounterText(pageNumber = uiState.pageNumber, pageCount = uiState.pageCount)
                }
                if (showZoomControls) {
                    BoardZoomControls(
                        viewport = uiState.viewport,
                        enabled = !uiState.isCorrupt,
                        isVertical = false,
                        onZoomOut = onZoomOut,
                        onFitPage = onFitPage,
                        onZoomIn = onZoomIn,
                    )
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AllBoardsIconButton(onClick = onAllBoardsClick)
                PageBarControls(uiState, onPreviousPage, onNextPage, onAddPage, onDeletePage, pageCounter = null)
            }
        }
    } else {
        Row(
            modifier = Modifier.padding(horizontal = barPadding, vertical = itemSpacing),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageBarControls(
                uiState = uiState,
                onPreviousPage = onPreviousPage,
                onNextPage = onNextPage,
                onAddPage = onAddPage,
                onDeletePage = onDeletePage,
                pageCounter = {
                    PageCounterText(uiState.pageNumber, uiState.pageCount, Modifier.weight(1f, fill = false))
                },
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun EndColumnPageBar(
    uiState: BoardUiState,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val barSurface = ChalkmateTheme.colors.board.toolbarSurface
    val dividerThickness = dimensionResource(R.dimen.board_bar_divider_thickness)
    val barPadding = dimensionResource(R.dimen.board_bar_padding)
    val itemSpacing = dimensionResource(R.dimen.board_bar_item_spacing)
    val minWidth = dimensionResource(R.dimen.board_vertical_page_bar_min_width)
    val maxWidth = dimensionResource(R.dimen.board_vertical_page_bar_max_width)

    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(barSurface),
    ) {
        VerticalDivider(
            thickness = dividerThickness,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        Column(
            modifier = Modifier
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical),
                )
                .verticalScroll(rememberScrollState())
                .widthIn(min = minWidth, max = maxWidth)
                .padding(barPadding),
            verticalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PageBarControls(
                uiState = uiState,
                onPreviousPage = onPreviousPage,
                onNextPage = onNextPage,
                onAddPage = onAddPage,
                onDeletePage = onDeletePage,
                pageCounter = {
                    PageCounterText(
                        pageNumber = uiState.pageNumber,
                        pageCount = uiState.pageCount,
                        modifier = Modifier.widthIn(max = maxWidth - barPadding * 2),
                    )
                },
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun PageBarControls(
    uiState: BoardUiState,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: () -> Unit,
    pageCounter: (@Composable () -> Unit)?,
) {
    val targetMin = dimensionResource(R.dimen.board_touch_target_min)
    val iconSize = dimensionResource(R.dimen.board_tool_icon_size)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val disabledTint = onSurface.copy(alpha = DISABLED_ICON_ALPHA)
    val hasPages = uiState.pageCount > 0
    val canAdd = uiState.isReady && hasPages && !uiState.isCorrupt
    val pageTarget = if (uiState.pageNumber > 0) uiState.pageNumber else 1

    IconButton(
        onClick = onPreviousPage,
        enabled = uiState.canGoPrevious,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = BoardIcons.PreviousPage,
            contentDescription = stringResource(R.string.board_page_previous),
            tint = if (uiState.canGoPrevious) onSurface else disabledTint,
            modifier = Modifier.size(iconSize),
        )
    }

    if (hasPages && pageCounter != null) {
        pageCounter()
    }

    IconButton(
        onClick = onNextPage,
        enabled = uiState.canGoNext,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = BoardIcons.NextPage,
            contentDescription = stringResource(R.string.board_page_next),
            tint = if (uiState.canGoNext) onSurface else disabledTint,
            modifier = Modifier.size(iconSize),
        )
    }

    IconButton(
        onClick = onAddPage,
        enabled = canAdd,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = BoardIcons.AddPage,
            contentDescription = stringResource(R.string.board_page_add_description, pageTarget),
            tint = if (canAdd) onSurface else disabledTint,
            modifier = Modifier.size(iconSize),
        )
    }

    IconButton(
        onClick = onDeletePage,
        enabled = uiState.canDeletePage,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = BoardIcons.DeletePage,
            contentDescription = stringResource(R.string.board_page_delete_description, pageTarget),
            tint = if (uiState.canDeletePage) onSurface else disabledTint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun PageCounterText(pageNumber: Int, pageCount: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.board_page_counter, pageNumber, pageCount),
        color = MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
        softWrap = true,
        modifier = modifier.padding(horizontal = dimensionResource(R.dimen.board_bar_item_spacing)),
    )
}
