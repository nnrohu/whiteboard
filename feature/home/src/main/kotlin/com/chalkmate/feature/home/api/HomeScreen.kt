package com.chalkmate.feature.home.api

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.BoardSortOrder
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.home.R
import com.chalkmate.feature.home.internal.DeleteBoardDialog
import com.chalkmate.feature.home.internal.HomeBoardItemCard
import com.chalkmate.feature.home.internal.HomeEmptySearchState
import com.chalkmate.feature.home.internal.HomeSearchAndSortBar
import com.chalkmate.feature.home.internal.RenameBoardDialog

/**
 * Stateful entry wiring [HomeViewModel] into the stateless [HomeScreen] (`S3-11`).
 *
 * Accepts optional [listState] and [gridState] so navigation hosts (`S3-12`) preserve scroll
 * position across opening a board and returning home (`N3`).
 */
@Composable
fun HomeRoute(
    onOpenBoard: (BoardId, PageId?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    listState: LazyListState = rememberLazyListState(),
    gridState: LazyGridState = rememberLazyGridState(),
    onSettingsClick: () -> Unit = {},
    onShareBoardClick: (BoardId) -> Unit = {},
    onPresentBoardClick: (BoardId) -> Unit = {},
    onImportBackupClick: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val openEvent = uiState.openBoardEvent
    LaunchedEffect(openEvent) {
        if (openEvent != null) {
            onOpenBoard(openEvent.boardId, openEvent.pageId)
            viewModel.onOpenBoardEventConsumed()
        }
    }
    HomeScreen(
        uiState = uiState,
        modifier = modifier,
        listState = listState,
        gridState = gridState,
        onNewBoardClick = viewModel::onNewBoardClick,
        onBoardClick = viewModel::onBoardClick,
        onOpenRename = viewModel::onOpenRename,
        onRenameInputChanged = viewModel::onRenameInputChanged,
        onConfirmRename = viewModel::onConfirmRename,
        onDismissRename = viewModel::onDismissRename,
        onOpenDelete = viewModel::onOpenDelete,
        onConfirmDelete = viewModel::onConfirmDelete,
        onDismissDelete = viewModel::onDismissDelete,
        onFocusReturnConsumed = viewModel::onFocusReturnConsumed,
        onErrorDismissed = viewModel::onErrorDismissed,
        onSettingsClick = onSettingsClick,
        onShareBoardClick = onShareBoardClick,
        onPresentBoardClick = onPresentBoardClick,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onClearSearch = viewModel::onClearSearch,
        onSortOrderSelected = viewModel::onSortOrderSelected,
        onImportBackupClick = onImportBackupClick,
        onImportFeedbackDismissed = viewModel::onImportFeedbackDismissed,
    )
}

/**
 * Adaptive, stateless boards home screen (`S3-11`, `H1`–`H5`, `BH1`–`BH5`, `X1`–`X3`).
 *
 * Uses a single-column list on compact widths (`WindowSizeClass` below
 * [WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND]) and a grid of cards (~240 dp minimum) on medium
 * and expanded widths (`Q7`, `C5`, `S4-14`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList")
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    gridState: LazyGridState = rememberLazyGridState(),
    onNewBoardClick: () -> Unit = {},
    onBoardClick: (BoardId) -> Unit = {},
    onOpenRename: (BoardId) -> Unit = {},
    onRenameInputChanged: (String) -> Unit = {},
    onConfirmRename: () -> Unit = {},
    onDismissRename: () -> Unit = {},
    onOpenDelete: (BoardId) -> Unit = {},
    onConfirmDelete: () -> Unit = {},
    onDismissDelete: () -> Unit = {},
    onFocusReturnConsumed: () -> Unit = {},
    onErrorDismissed: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onShareBoardClick: (BoardId) -> Unit = {},
    onPresentBoardClick: (BoardId) -> Unit = {},
    onSearchQueryChanged: (String) -> Unit = {},
    onClearSearch: () -> Unit = {},
    onSortOrderSelected: (BoardSortOrder) -> Unit = {},
    onImportBackupClick: () -> Unit = {},
    onImportFeedbackDismissed: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    HomeSnackbarsEffect(
        snackbarHostState = snackbarHostState,
        lastActionFailed = uiState.lastActionFailed,
        importFeedback = uiState.importFeedback,
        onErrorDismissed = onErrorDismissed,
        onImportFeedbackDismissed = onImportFeedbackDismissed,
    )

    val useGridLayout = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            HomeTopBar(
                isCreatingBoard = uiState.isCreatingBoard,
                isImportingBackup = uiState.isImportingBackup,
                onNewBoardClick = onNewBoardClick,
                onImportBackupClick = onImportBackupClick,
                onSettingsClick = onSettingsClick,
            )
        },
    ) { innerPadding ->
        HomeContent(
            uiState = uiState,
            useGridLayout = useGridLayout,
            listState = listState,
            gridState = gridState,
            onNewBoardClick = onNewBoardClick,
            onBoardClick = onBoardClick,
            onPresentBoardClick = onPresentBoardClick,
            onShareBoardClick = onShareBoardClick,
            onOpenRename = onOpenRename,
            onOpenDelete = onOpenDelete,
            onFocusReturnConsumed = onFocusReturnConsumed,
            onSearchQueryChanged = onSearchQueryChanged,
            onClearSearch = onClearSearch,
            onSortOrderSelected = onSortOrderSelected,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
        )
    }

    HomeDialogs(
        renameDialog = uiState.renameDialog,
        deleteDialog = uiState.deleteDialog,
        onRenameInputChanged = onRenameInputChanged,
        onConfirmRename = onConfirmRename,
        onDismissRename = onDismissRename,
        onConfirmDelete = onConfirmDelete,
        onDismissDelete = onDismissDelete,
    )
}

@Suppress("LongParameterList")
@Composable
private fun HomeDialogs(
    renameDialog: RenameBoardDialogState?,
    deleteDialog: DeleteBoardDialogState?,
    onRenameInputChanged: (String) -> Unit,
    onConfirmRename: () -> Unit,
    onDismissRename: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    renameDialog?.let { dialog ->
        RenameBoardDialog(
            state = dialog,
            onDraftChange = onRenameInputChanged,
            onConfirm = onConfirmRename,
            onDismiss = onDismissRename,
        )
    }
    deleteDialog?.let { dialog ->
        DeleteBoardDialog(
            state = dialog,
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDelete,
        )
    }
}

@Composable
private fun HomeSnackbarsEffect(
    snackbarHostState: SnackbarHostState,
    lastActionFailed: Boolean,
    importFeedback: HomeImportFeedback?,
    onErrorDismissed: () -> Unit,
    onImportFeedbackDismissed: () -> Unit,
) {
    val errorMessage = stringResource(R.string.home_error_generic)
    val dismissLabel = stringResource(R.string.home_action_dismiss)
    val importErrorMessage = stringResource(R.string.home_import_error)
    val importSuccessUnnamed = stringResource(R.string.home_import_success_unnamed)
    val importSuccessNamed = (importFeedback as? HomeImportFeedback.Succeeded)?.title?.let { title ->
        stringResource(R.string.home_import_success_named, title)
    }
    LaunchedEffect(lastActionFailed) {
        if (lastActionFailed) {
            snackbarHostState.showSnackbar(message = errorMessage, actionLabel = dismissLabel)
            onErrorDismissed()
        }
    }
    LaunchedEffect(importFeedback) {
        when (importFeedback) {
            is HomeImportFeedback.Succeeded -> {
                snackbarHostState.showSnackbar(
                    message = importSuccessNamed ?: importSuccessUnnamed,
                    actionLabel = dismissLabel,
                )
                onImportFeedbackDismissed()
            }

            HomeImportFeedback.Failed -> {
                snackbarHostState.showSnackbar(message = importErrorMessage, actionLabel = dismissLabel)
                onImportFeedbackDismissed()
            }

            null -> Unit
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    isCreatingBoard: Boolean,
    isImportingBackup: Boolean,
    onNewBoardClick: () -> Unit,
    onImportBackupClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val dividerThickness = dimensionResource(R.dimen.home_divider_thickness)

    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.home_title),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            actions = {
                HomeTopBarActions(
                    isCreatingBoard = isCreatingBoard,
                    isImportingBackup = isImportingBackup,
                    onImportBackupClick = onImportBackupClick,
                    onSettingsClick = onSettingsClick,
                    onNewBoardClick = onNewBoardClick,
                )
            },
        )
        HorizontalDivider(thickness = dividerThickness, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun HomeTopBarActions(
    isCreatingBoard: Boolean,
    isImportingBackup: Boolean,
    onImportBackupClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onNewBoardClick: () -> Unit,
) {
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    val actionSpacing = dimensionResource(R.dimen.home_top_bar_action_spacing)
    val screenPadding = dimensionResource(R.dimen.home_screen_padding)
    IconButton(
        onClick = onImportBackupClick,
        enabled = !isImportingBackup,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.Import,
            contentDescription = stringResource(R.string.home_action_import_backup),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize),
        )
    }
    IconButton(
        onClick = onSettingsClick,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.Settings,
            contentDescription = stringResource(R.string.home_action_settings),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize),
        )
    }
    Button(
        onClick = onNewBoardClick,
        enabled = !isCreatingBoard,
        modifier = Modifier
            .padding(end = screenPadding)
            .sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.Add,
            contentDescription = null,
            modifier = Modifier
                .padding(end = actionSpacing)
                .size(iconSize),
        )
        Text(text = stringResource(R.string.home_action_new_board))
    }
}

@Suppress("LongParameterList")
@Composable
private fun HomeContent(
    uiState: HomeUiState,
    useGridLayout: Boolean,
    listState: LazyListState,
    gridState: LazyGridState,
    onNewBoardClick: () -> Unit,
    onBoardClick: (BoardId) -> Unit,
    onPresentBoardClick: (BoardId) -> Unit,
    onShareBoardClick: (BoardId) -> Unit,
    onOpenRename: (BoardId) -> Unit,
    onOpenDelete: (BoardId) -> Unit,
    onFocusReturnConsumed: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSortOrderSelected: (BoardSortOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoaded && uiState.items.isEmpty()) {
        HomeEmptyState(
            isCreatingBoard = uiState.isCreatingBoard,
            onNewBoardClick = onNewBoardClick,
            modifier = modifier,
        )
        return
    }
    Column(modifier = modifier) {
        if (uiState.items.isNotEmpty()) {
            HomeSearchAndSortBar(
                searchQuery = uiState.searchQuery,
                sortOrder = uiState.sortOrder,
                onSearchQueryChanged = onSearchQueryChanged,
                onClearSearch = onClearSearch,
                onSortOrderSelected = onSortOrderSelected,
            )
        }
        if (uiState.isEmptySearch) {
            HomeEmptySearchState(
                query = uiState.searchQuery,
                onClearSearch = onClearSearch,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        } else {
            HomeBoardsCollection(
                uiState = uiState,
                items = uiState.visibleItems,
                useGridLayout = useGridLayout,
                listState = listState,
                gridState = gridState,
                onBoardClick = onBoardClick,
                onPresentBoardClick = onPresentBoardClick,
                onShareBoardClick = onShareBoardClick,
                onOpenRename = onOpenRename,
                onOpenDelete = onOpenDelete,
                onFocusReturnConsumed = onFocusReturnConsumed,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun HomeBoardsCollection(
    uiState: HomeUiState,
    items: List<HomeBoardItem>,
    useGridLayout: Boolean,
    listState: LazyListState,
    gridState: LazyGridState,
    onBoardClick: (BoardId) -> Unit,
    onPresentBoardClick: (BoardId) -> Unit,
    onShareBoardClick: (BoardId) -> Unit,
    onOpenRename: (BoardId) -> Unit,
    onOpenDelete: (BoardId) -> Unit,
    onFocusReturnConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val screenPadding = dimensionResource(R.dimen.home_screen_padding)
    val itemSpacing = dimensionResource(R.dimen.home_item_spacing)
    val minCardWidth = dimensionResource(R.dimen.home_grid_min_card_width)

    if (!useGridLayout) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(screenPadding),
            verticalArrangement = Arrangement.spacedBy(itemSpacing),
            modifier = modifier,
        ) {
            items(items = items, key = { it.id.value }) { item ->
                HomeBoardItemCard(
                    item = item,
                    shouldRestoreFocus = uiState.focusReturnBoardId == item.id,
                    onFocusRestored = onFocusReturnConsumed,
                    onClick = { onBoardClick(item.id) },
                    onPresentClick = { onPresentBoardClick(item.id) },
                    onShareClick = { onShareBoardClick(item.id) },
                    onRenameClick = { onOpenRename(item.id) },
                    onDeleteClick = { onOpenDelete(item.id) },
                )
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = minCardWidth),
            state = gridState,
            contentPadding = PaddingValues(screenPadding),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
            verticalArrangement = Arrangement.spacedBy(itemSpacing),
            modifier = modifier,
        ) {
            items(items = items, key = { it.id.value }) { item ->
                HomeBoardItemCard(
                    item = item,
                    shouldRestoreFocus = uiState.focusReturnBoardId == item.id,
                    onFocusRestored = onFocusReturnConsumed,
                    onClick = { onBoardClick(item.id) },
                    onPresentClick = { onPresentBoardClick(item.id) },
                    onShareClick = { onShareBoardClick(item.id) },
                    onRenameClick = { onOpenRename(item.id) },
                    onDeleteClick = { onOpenDelete(item.id) },
                )
            }
        }
    }
}

@Composable
private fun HomeEmptyState(isCreatingBoard: Boolean, onNewBoardClick: () -> Unit, modifier: Modifier = Modifier) {
    val emptySpacing = dimensionResource(R.dimen.home_empty_spacing)
    val emptyIconSize = dimensionResource(R.dimen.home_empty_icon_size)
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val screenPadding = dimensionResource(R.dimen.home_screen_padding)

    Box(modifier = modifier.padding(screenPadding), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(emptySpacing),
        ) {
            Icon(
                imageVector = ChalkmateIcons.EmptyBoards,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(emptyIconSize),
            )
            Text(
                text = stringResource(R.string.home_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FilledTonalButton(
                onClick = onNewBoardClick,
                enabled = !isCreatingBoard,
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            ) {
                Text(text = stringResource(R.string.home_action_new_board))
            }
        }
    }
}
