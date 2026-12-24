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
import androidx.compose.material3.OutlinedButton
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
import com.chalkmate.core.domain.api.BoardTemplate
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.home.R
import com.chalkmate.feature.home.internal.DeleteBoardDialog
import com.chalkmate.feature.home.internal.HomeBoardItemCard
import com.chalkmate.feature.home.internal.HomeEmptySearchState
import com.chalkmate.feature.home.internal.HomeSearchAndSortBar
import com.chalkmate.feature.home.internal.HomeTagFilterStrip
import com.chalkmate.feature.home.internal.HomeTemplatesIconButton
import com.chalkmate.feature.home.internal.HomeTemplatesSheet
import com.chalkmate.feature.home.internal.ManageTagsDialog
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
        uiState = uiState, modifier = modifier, listState = listState, gridState = gridState,
        onNewBoardClick = viewModel::onNewBoardClick, onBoardClick = viewModel::onBoardClick,
        onOpenRename = viewModel::onOpenRename, onRenameInputChanged = viewModel::onRenameInputChanged,
        onConfirmRename = viewModel::onConfirmRename, onDismissRename = viewModel::onDismissRename,
        onOpenDelete = viewModel::onOpenDelete, onConfirmDelete = viewModel::onConfirmDelete,
        onDismissDelete = viewModel::onDismissDelete, onFocusReturnConsumed = viewModel::onFocusReturnConsumed,
        onErrorDismissed = viewModel::onErrorDismissed, onSettingsClick = onSettingsClick,
        onShareBoardClick = onShareBoardClick, onPresentBoardClick = onPresentBoardClick,
        onSearchQueryChanged = viewModel::onSearchQueryChanged, onClearSearch = viewModel::onClearSearch,
        onSortOrderSelected = viewModel::onSortOrderSelected, onImportBackupClick = onImportBackupClick,
        onImportFeedbackDismissed = viewModel::onImportFeedbackDismissed,
        onOpenTemplatesClick = viewModel::onOpenTemplatesSheet,
        onDismissTemplatesSheet = viewModel::onDismissTemplatesSheet,
        onTemplateSelected = viewModel::onTemplateSelected, onDuplicateBoardClick = viewModel::onDuplicateBoard,
        onDuplicateFeedbackDismissed = viewModel::onDuplicateFeedbackDismissed,
        onThumbnailVisible = viewModel::onThumbnailVisible,
        onTagFilterSelected = viewModel::onTagFilterSelected, onOpenManageTags = viewModel::onOpenManageTags,
        onManageTagsDraftChanged = viewModel::onManageTagsDraftChanged,
        onToggleTagInDialog = viewModel::onToggleTagInDialog,
        onAddDraftTagInDialog = viewModel::onAddDraftTagInDialog,
        onSaveManageTags = viewModel::onSaveManageTags, onDismissManageTags = viewModel::onDismissManageTags,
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
    onOpenTemplatesClick: () -> Unit = {},
    onDismissTemplatesSheet: () -> Unit = {},
    onTemplateSelected: (BoardTemplate) -> Unit = {},
    onDuplicateBoardClick: (BoardId) -> Unit = {},
    onDuplicateFeedbackDismissed: () -> Unit = {},
    onThumbnailVisible: (BoardId) -> Unit = {},
    onTagFilterSelected: (String?) -> Unit = {},
    onOpenManageTags: (BoardId) -> Unit = {},
    onManageTagsDraftChanged: (String) -> Unit = {},
    onToggleTagInDialog: (String) -> Unit = {},
    onAddDraftTagInDialog: () -> Unit = {},
    onSaveManageTags: () -> Unit = {},
    onDismissManageTags: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    HomeSnackbarsEffect(
        snackbarHostState,
        uiState.lastActionFailed,
        uiState.importFeedback,
        uiState.duplicateFeedback,
        onErrorDismissed,
        onImportFeedbackDismissed,
        onDuplicateFeedbackDismissed,
    )
    val useGridLayout = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val contentCallbacks = HomeContentCallbacks(
        onNewBoardClick, onOpenTemplatesClick, onBoardClick, onPresentBoardClick, onShareBoardClick,
        onDuplicateBoardClick, onOpenManageTags, onOpenRename, onOpenDelete, onFocusReturnConsumed,
        onThumbnailVisible, onSearchQueryChanged, onClearSearch, onSortOrderSelected, onTagFilterSelected,
    )
    HomeScaffold(
        uiState, useGridLayout, snackbarHostState, listState, gridState,
        contentCallbacks, onImportBackupClick, onSettingsClick, modifier,
    )
    HomeDialogs(
        uiState.renameDialog, uiState.deleteDialog, uiState.templatesSheetVisible, uiState.isCreatingBoard,
        uiState.manageTagsDialog, onRenameInputChanged, onConfirmRename, onDismissRename,
        onConfirmDelete, onDismissDelete, onTemplateSelected, onDismissTemplatesSheet,
        onManageTagsDraftChanged, onToggleTagInDialog, onAddDraftTagInDialog, onSaveManageTags, onDismissManageTags,
    )
}

@Suppress("LongParameterList")
@Composable
private fun HomeScaffold(
    uiState: HomeUiState,
    useGridLayout: Boolean,
    snackbarHostState: SnackbarHostState,
    listState: LazyListState,
    gridState: LazyGridState,
    callbacks: HomeContentCallbacks,
    onImportBackupClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            HomeTopBar(
                uiState.isCreatingBoard,
                uiState.isImportingBackup,
                useGridLayout,
                callbacks.onNewBoardClick,
                callbacks.onOpenTemplatesClick,
                onImportBackupClick,
                onSettingsClick,
            )
        },
    ) { innerPadding ->
        HomeContent(
            uiState = uiState,
            useGridLayout = useGridLayout,
            listState = listState,
            gridState = gridState,
            callbacks = callbacks,
            modifier = Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background),
        )
    }
}

private data class HomeContentCallbacks(
    val onNewBoardClick: () -> Unit,
    val onOpenTemplatesClick: () -> Unit,
    val onBoardClick: (BoardId) -> Unit,
    val onPresentBoardClick: (BoardId) -> Unit,
    val onShareBoardClick: (BoardId) -> Unit,
    val onDuplicateBoardClick: (BoardId) -> Unit,
    val onOpenManageTags: (BoardId) -> Unit,
    val onOpenRename: (BoardId) -> Unit,
    val onOpenDelete: (BoardId) -> Unit,
    val onFocusReturnConsumed: () -> Unit,
    val onThumbnailVisible: (BoardId) -> Unit,
    val onSearchQueryChanged: (String) -> Unit,
    val onClearSearch: () -> Unit,
    val onSortOrderSelected: (BoardSortOrder) -> Unit,
    val onTagFilterSelected: (String?) -> Unit,
)

@Suppress("LongParameterList")
@Composable
private fun HomeDialogs(
    renameDialog: RenameBoardDialogState?,
    deleteDialog: DeleteBoardDialogState?,
    templatesSheetVisible: Boolean,
    isCreatingBoard: Boolean,
    manageTagsDialog: ManageTagsDialogState?,
    onRenameInputChanged: (String) -> Unit,
    onConfirmRename: () -> Unit,
    onDismissRename: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onTemplateSelected: (BoardTemplate) -> Unit,
    onDismissTemplatesSheet: () -> Unit,
    onManageTagsDraftChanged: (String) -> Unit,
    onToggleTagInDialog: (String) -> Unit,
    onAddDraftTagInDialog: () -> Unit,
    onSaveManageTags: () -> Unit,
    onDismissManageTags: () -> Unit,
) {
    renameDialog?.let { RenameBoardDialog(it, onRenameInputChanged, onConfirmRename, onDismissRename) }
    deleteDialog?.let { DeleteBoardDialog(it, onConfirmDelete, onDismissDelete) }
    manageTagsDialog?.let {
        ManageTagsDialog(
            it,
            onManageTagsDraftChanged,
            onToggleTagInDialog,
            onAddDraftTagInDialog,
            onSaveManageTags,
            onDismissManageTags,
        )
    }
    if (templatesSheetVisible) {
        HomeTemplatesSheet(isCreatingBoard, onTemplateSelected, onDismissTemplatesSheet)
    }
}

@Suppress("LongParameterList")
@Composable
private fun HomeSnackbarsEffect(
    snackbarHostState: SnackbarHostState,
    lastActionFailed: Boolean,
    importFeedback: HomeImportFeedback?,
    duplicateFeedback: HomeDuplicateFeedback?,
    onErrorDismissed: () -> Unit,
    onImportFeedbackDismissed: () -> Unit,
    onDuplicateFeedbackDismissed: () -> Unit,
) {
    val errorMessage = stringResource(R.string.home_error_generic)
    val dismissLabel = stringResource(R.string.home_action_dismiss)
    val importErrorMessage = stringResource(R.string.home_import_error)
    val importSuccessUnnamed = stringResource(R.string.home_import_success_unnamed)
    val importSuccessNamed = (importFeedback as? HomeImportFeedback.Succeeded)?.title?.let { title ->
        stringResource(R.string.home_import_success_named, title)
    }
    val duplicateErrorMessage = stringResource(R.string.home_duplicate_error)
    val duplicateSuccessUnnamed = stringResource(R.string.home_duplicate_success_unnamed)
    val duplicateSuccessNamed = (duplicateFeedback as? HomeDuplicateFeedback.Succeeded)?.title?.let { title ->
        stringResource(R.string.home_duplicate_success_named, title)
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
    LaunchedEffect(duplicateFeedback) {
        when (duplicateFeedback) {
            is HomeDuplicateFeedback.Succeeded -> {
                snackbarHostState.showSnackbar(
                    message = duplicateSuccessNamed ?: duplicateSuccessUnnamed,
                    actionLabel = dismissLabel,
                )
                onDuplicateFeedbackDismissed()
            }

            HomeDuplicateFeedback.Failed -> {
                snackbarHostState.showSnackbar(message = duplicateErrorMessage, actionLabel = dismissLabel)
                onDuplicateFeedbackDismissed()
            }

            null -> Unit
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    isCreatingBoard: Boolean,
    isImportingBackup: Boolean,
    showTemplatesButton: Boolean,
    onNewBoardClick: () -> Unit,
    onOpenTemplatesClick: () -> Unit,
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
                    showTemplatesButton = showTemplatesButton,
                    onOpenTemplatesClick = onOpenTemplatesClick,
                    onImportBackupClick = onImportBackupClick,
                    onSettingsClick = onSettingsClick,
                    onNewBoardClick = onNewBoardClick,
                )
            },
        )
        HorizontalDivider(thickness = dividerThickness, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Suppress("LongParameterList")
@Composable
private fun HomeTopBarActions(
    isCreatingBoard: Boolean,
    isImportingBackup: Boolean,
    showTemplatesButton: Boolean,
    onOpenTemplatesClick: () -> Unit,
    onImportBackupClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onNewBoardClick: () -> Unit,
) {
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    val actionSpacing = dimensionResource(R.dimen.home_top_bar_action_spacing)
    val screenPadding = dimensionResource(R.dimen.home_screen_padding)
    if (showTemplatesButton) {
        HomeTemplatesIconButton(enabled = !isCreatingBoard, onClick = onOpenTemplatesClick)
    }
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

@Composable
private fun HomeContent(
    uiState: HomeUiState,
    useGridLayout: Boolean,
    listState: LazyListState,
    gridState: LazyGridState,
    callbacks: HomeContentCallbacks,
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoaded && uiState.items.isEmpty()) {
        HomeEmptyState(
            isCreatingBoard = uiState.isCreatingBoard,
            onNewBoardClick = callbacks.onNewBoardClick,
            onOpenTemplatesClick = callbacks.onOpenTemplatesClick,
            modifier = modifier,
        )
        return
    }
    Column(modifier = modifier) {
        if (uiState.items.isNotEmpty()) {
            HomeSearchAndSortBar(
                searchQuery = uiState.searchQuery,
                sortOrder = uiState.sortOrder,
                showTemplatesButton = !useGridLayout,
                templatesEnabled = !uiState.isCreatingBoard,
                onOpenTemplates = callbacks.onOpenTemplatesClick,
                onSearchQueryChanged = callbacks.onSearchQueryChanged,
                onClearSearch = callbacks.onClearSearch,
                onSortOrderSelected = callbacks.onSortOrderSelected,
            )
            HomeTagFilterStrip(
                availableTags = uiState.availableTags,
                activeTag = uiState.activeTagFilter,
                onSelectTag = callbacks.onTagFilterSelected,
            )
        }
        if (uiState.isEmptySearch) {
            HomeEmptySearchState(
                query = uiState.searchQuery,
                onClearSearch = callbacks.onClearSearch,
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
                callbacks = callbacks,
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
    callbacks: HomeContentCallbacks,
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
                    thumbnailPngBytes = uiState.thumbnailsByBoardId[item.id],
                    stackedLayout = false,
                    shouldRestoreFocus = uiState.focusReturnBoardId == item.id,
                    onFocusRestored = callbacks.onFocusReturnConsumed,
                    onThumbnailVisible = { callbacks.onThumbnailVisible(item.id) },
                    onClick = { callbacks.onBoardClick(item.id) },
                    onPresentClick = { callbacks.onPresentBoardClick(item.id) },
                    onShareClick = { callbacks.onShareBoardClick(item.id) },
                    onDuplicateClick = { callbacks.onDuplicateBoardClick(item.id) },
                    onManageTagsClick = { callbacks.onOpenManageTags(item.id) },
                    onRenameClick = { callbacks.onOpenRename(item.id) },
                    onDeleteClick = { callbacks.onOpenDelete(item.id) },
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
                    thumbnailPngBytes = uiState.thumbnailsByBoardId[item.id],
                    stackedLayout = true,
                    shouldRestoreFocus = uiState.focusReturnBoardId == item.id,
                    onFocusRestored = callbacks.onFocusReturnConsumed,
                    onThumbnailVisible = { callbacks.onThumbnailVisible(item.id) },
                    onClick = { callbacks.onBoardClick(item.id) },
                    onPresentClick = { callbacks.onPresentBoardClick(item.id) },
                    onShareClick = { callbacks.onShareBoardClick(item.id) },
                    onDuplicateClick = { callbacks.onDuplicateBoardClick(item.id) },
                    onManageTagsClick = { callbacks.onOpenManageTags(item.id) },
                    onRenameClick = { callbacks.onOpenRename(item.id) },
                    onDeleteClick = { callbacks.onOpenDelete(item.id) },
                )
            }
        }
    }
}

@Composable
private fun HomeEmptyState(
    isCreatingBoard: Boolean,
    onNewBoardClick: () -> Unit,
    onOpenTemplatesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val emptySpacing = dimensionResource(R.dimen.home_empty_spacing)
    val emptyIconSize = dimensionResource(R.dimen.home_empty_icon_size)
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    val actionSpacing = dimensionResource(R.dimen.home_top_bar_action_spacing)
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
            OutlinedButton(
                onClick = onOpenTemplatesClick,
                enabled = !isCreatingBoard,
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            ) {
                Icon(
                    imageVector = ChalkmateIcons.Templates,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = actionSpacing)
                        .size(iconSize),
                )
                Text(text = stringResource(R.string.home_action_templates))
            }
        }
    }
}
