package com.chalkmate.feature.home.api

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.BoardSortOrder
import com.chalkmate.core.domain.api.BoardSummary
import com.chalkmate.core.domain.api.BoardTitleFormatter
import com.chalkmate.core.domain.api.CreateBoardUseCase
import com.chalkmate.core.domain.api.DeleteBoardUseCase
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ImportBoardBackupUseCase
import com.chalkmate.core.domain.api.ObserveBoardSummariesUseCase
import com.chalkmate.core.domain.api.RenameBoardUseCase
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.feature.home.internal.HomeEditedTimestampFormatter
import com.chalkmate.feature.home.internal.HomeViewModelDependencies
import com.chalkmate.feature.home.internal.truncateToCodePoints
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.time.Clock

/**
 * State holder for the boards home screen (`S3-11`, `H1`–`H5`, `BH1`–`BH5`, `F9`).
 *
 * Reads strictly from [ObserveBoardSummariesUseCase] — never decodes full board op logs.
 */
@HiltViewModel
@Suppress("TooManyFunctions", "LongParameterList")
class HomeViewModel(
    private val observeBoardSummaries: ObserveBoardSummariesUseCase,
    private val createBoard: CreateBoardUseCase,
    private val renameBoard: RenameBoardUseCase,
    private val deleteBoard: DeleteBoardUseCase,
    private val boardTitleFormatter: BoardTitleFormatter,
    private val clock: Clock,
    dispatchers: DispatcherProvider,
    private val timestampFormatter:
    (lastChangedAt: kotlin.time.Instant, now: kotlin.time.Instant) -> Pair<Boolean, String> =
        defaultEditedFormatter,
    private val sessionSettingsRepository: SessionSettingsRepository? = null,
    private val importBoardBackup: ImportBoardBackupUseCase? = null,
) : ViewModel(CoroutineScope(SupervisorJob() + dispatchers.main)) {

    @Inject
    internal constructor(dependencies: HomeViewModelDependencies) : this(
        observeBoardSummaries = dependencies.observeBoardSummaries,
        createBoard = dependencies.createBoard,
        renameBoard = dependencies.renameBoard,
        deleteBoard = dependencies.deleteBoard,
        boardTitleFormatter = dependencies.boardTitleFormatter,
        clock = dependencies.clock,
        dispatchers = dependencies.dispatchers,
        sessionSettingsRepository = dependencies.sessionSettingsRepository,
        importBoardBackup = dependencies.importBoardBackup,
    )

    private val ioDispatcher = dispatchers.io

    private val _uiState = MutableStateFlow(HomeUiState())

    /** Observable state for [HomeScreen]. */
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeBoardSummaries().collect { summaries ->
                val now = clock.now()
                val items = summaries.map { it.toHomeBoardItem(now) }
                _uiState.update { state ->
                    state.copy(items = items, isLoaded = true)
                }
            }
        }
    }

    /** Creates a new titled board and emits a navigation event to open its first page (`BH2`). */
    @Suppress("TooGenericExceptionCaught")
    fun onNewBoardClick() {
        if (_uiState.value.isCreatingBoard) return
        _uiState.update { it.copy(isCreatingBoard = true, lastActionFailed = false) }
        viewModelScope.launch {
            try {
                val background = sessionSettingsRepository?.getSettings()?.defaultPageBackground
                    ?: PageBackground.PLAIN
                val board = createBoard(background)
                val pageId = board.pages.firstOrNull()?.id
                _uiState.update {
                    it.copy(
                        isCreatingBoard = false,
                        openBoardEvent = HomeOpenBoardEvent(board.id, pageId),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isCreatingBoard = false, lastActionFailed = true) }
            }
        }
    }

    /** Requests opening [boardId] on its last viewed page (`H4`, `BH3`). */
    fun onBoardClick(boardId: BoardId) {
        _uiState.update { it.copy(openBoardEvent = HomeOpenBoardEvent(boardId)) }
    }

    /** Clears [HomeUiState.openBoardEvent] after the navigation host handles it. */
    fun onOpenBoardEventConsumed() {
        _uiState.update { it.copy(openBoardEvent = null) }
    }

    /** Opens the rename dialog pre-filled with the board's displayed title (`BH4`). */
    fun onOpenRename(boardId: BoardId) {
        val item = _uiState.value.items.firstOrNull { it.id == boardId } ?: return
        _uiState.update {
            it.copy(
                renameDialog = RenameBoardDialogState(
                    boardId = item.id,
                    originalTitle = item.title,
                    draftTitle = item.title,
                ),
                lastActionFailed = false,
                focusReturnBoardId = null,
            )
        }
    }

    /** Updates the rename draft, cutting input at 80 Unicode code points (`BH4`, ADR 0009). */
    fun onRenameInputChanged(raw: String) {
        val singleLine = raw.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ')
        val truncated = truncateToCodePoints(singleLine)
        _uiState.update { state ->
            val dialog = state.renameDialog ?: return@update state
            state.copy(renameDialog = dialog.copy(draftTitle = truncated))
        }
    }

    /** Commits the trimmed rename title through `RenameBoardUseCase` (`BH4`). */
    @Suppress("TooGenericExceptionCaught")
    fun onConfirmRename() {
        val dialog = _uiState.value.renameDialog ?: return
        if (!dialog.canSave) return
        _uiState.update { it.copy(renameDialog = dialog.copy(isSaving = true), lastActionFailed = false) }
        viewModelScope.launch {
            try {
                renameBoard(dialog.boardId, dialog.draftTitle)
                _uiState.update {
                    it.copy(renameDialog = null, focusReturnBoardId = dialog.boardId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        renameDialog = dialog.copy(isSaving = false),
                        lastActionFailed = true,
                    )
                }
            }
        }
    }

    /** Dismisses the rename dialog without writing any op (`BH4`). */
    fun onDismissRename() {
        val boardId = _uiState.value.renameDialog?.boardId
        _uiState.update { it.copy(renameDialog = null, focusReturnBoardId = boardId) }
    }

    /** Opens the delete confirmation dialog for [boardId] (`BH5`). */
    fun onOpenDelete(boardId: BoardId) {
        val item = _uiState.value.items.firstOrNull { it.id == boardId } ?: return
        _uiState.update {
            it.copy(
                deleteDialog = DeleteBoardDialogState(
                    boardId = item.id,
                    title = item.title,
                    pageCount = item.pageCount,
                ),
                lastActionFailed = false,
                focusReturnBoardId = null,
            )
        }
    }

    /** Permanently deletes the board confirmed in [HomeUiState.deleteDialog] (`BH5`, `SV2`). */
    @Suppress("TooGenericExceptionCaught")
    fun onConfirmDelete() {
        val dialog = _uiState.value.deleteDialog ?: return
        if (dialog.isDeleting) return
        _uiState.update { it.copy(deleteDialog = dialog.copy(isDeleting = true), lastActionFailed = false) }
        viewModelScope.launch {
            try {
                deleteBoard(dialog.boardId)
                _uiState.update { it.copy(deleteDialog = null, focusReturnBoardId = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(deleteDialog = null, lastActionFailed = true, focusReturnBoardId = dialog.boardId)
                }
            }
        }
    }

    /** Dismisses the delete confirmation dialog without deleting anything (`BH5`). */
    fun onDismissDelete() {
        val boardId = _uiState.value.deleteDialog?.boardId
        _uiState.update { it.copy(deleteDialog = null, focusReturnBoardId = boardId) }
    }

    /** Clears the one-shot focus-return marker after the UI restores focus to the board item. */
    fun onFocusReturnConsumed() {
        _uiState.update { it.copy(focusReturnBoardId = null) }
    }

    /** Dismisses the generic error message. */
    fun onErrorDismissed() {
        _uiState.update { it.copy(lastActionFailed = false) }
    }

    /** Updates the case-insensitive board title search query (`HS1`). */
    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query.replace('\n', ' ').replace('\r', ' ')) }
    }

    /** Clears the active board title search query (`HS1`). */
    fun onClearSearch() {
        _uiState.update { it.copy(searchQuery = "") }
    }

    /** Selects the active Home screen board sort order (`HS1`). */
    fun onSortOrderSelected(sortOrder: BoardSortOrder) {
        _uiState.update { it.copy(sortOrder = sortOrder) }
    }

    /** Imports a `.chalkmate` backup archive selected through SAF `OpenDocument` (`BK2`). */
    @Suppress("TooGenericExceptionCaught")
    fun onBackupUriPicked(uri: String) {
        val importer = importBoardBackup ?: return
        if (_uiState.value.isImportingBackup) return
        _uiState.update { it.copy(isImportingBackup = true, importFeedback = null, lastActionFailed = false) }
        viewModelScope.launch {
            try {
                val result = withContext(ioDispatcher) { importer(uri) }
                result
                    .onSuccess { imported ->
                        _uiState.update {
                            it.copy(
                                isImportingBackup = false,
                                importFeedback = HomeImportFeedback.Succeeded(imported.title),
                            )
                        }
                    }
                    .onFailure { error ->
                        if (error is CancellationException) {
                            _uiState.update { it.copy(isImportingBackup = false) }
                            throw error
                        }
                        _uiState.update {
                            it.copy(isImportingBackup = false, importFeedback = HomeImportFeedback.Failed)
                        }
                    }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isImportingBackup = false) }
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isImportingBackup = false, importFeedback = HomeImportFeedback.Failed)
                }
            }
        }
    }

    /** Clears the transient backup import feedback snackbar. */
    fun onImportFeedbackDismissed() {
        _uiState.update { it.copy(importFeedback = null) }
    }

    private fun BoardSummary.toHomeBoardItem(now: kotlin.time.Instant): HomeBoardItem {
        val (isToday, formattedWhen) = timestampFormatter(lastChangedAt, now)
        val displayTitle = title ?: boardTitleFormatter.formatDefaultTitle(createdAt)
        return HomeBoardItem(
            id = id,
            title = displayTitle,
            pageCount = pageCount,
            editedToday = isToday,
            editedWhen = formattedWhen,
        )
    }

    private companion object {
        val defaultFormatter = HomeEditedTimestampFormatter()
        val defaultEditedFormatter: (kotlin.time.Instant, kotlin.time.Instant) -> Pair<Boolean, String> =
            { changed, now ->
                val stamp = defaultFormatter.format(changed, now)
                stamp.isToday to stamp.formattedWhen
            }
    }
}
