package com.chalkmate.feature.present.api

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.present.internal.PresentViewModelDependencies
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

private const val SAVED_ACTIVE_PAGE_ID_KEY: String = "present_active_page_id"

/**
 * Read-only state holder for offline Present mode (`S6-08`, `PR1`–`PR3`, Q3, Q4).
 *
 * Depends solely on [BoardReader] (and optional [PageRevisionReader] for dry-page cache stamps);
 * never injects or calls `OpLogWriter`.
 */
@HiltViewModel
@Suppress("TooManyFunctions") // Exposes one handler per Present mode event plus load/revision helpers.
class PresentViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val boardReader: BoardReader,
    dispatchers: DispatcherProvider,
    private val pageRevisionReader: PageRevisionReader? = null,
) : ViewModel(CoroutineScope(SupervisorJob() + dispatchers.main)) {

    @Inject
    internal constructor(
        savedStateHandle: SavedStateHandle,
        dependencies: PresentViewModelDependencies,
    ) : this(
        savedStateHandle = savedStateHandle,
        boardReader = dependencies.boardReader,
        dispatchers = dependencies.dispatchers,
        pageRevisionReader = dependencies.pageRevisionReader,
    )

    private val ioDispatcher = dispatchers.io
    private val _uiState = MutableStateFlow(PresentUiState())
    private var loadJob: Job? = null
    private var revisionJob: Job? = null

    /** Observable state for [PresentScreen]. */
    val uiState: StateFlow<PresentUiState> = _uiState.asStateFlow()

    init {
        loadBoard()
    }

    /** Steps to the previous page if available. */
    fun onPreviousPage() {
        val state = _uiState.value
        if (!state.canGoPrevious) return
        selectPageIndex(state.activePageIndex - 1)
    }

    /** Steps to the next page if available. */
    fun onNextPage() {
        val state = _uiState.value
        if (!state.canGoNext) return
        selectPageIndex(state.activePageIndex + 1)
    }

    /** Jumps directly to [pageId] when present on the active board and closes the page list sheet. */
    fun onJumpToPage(pageId: PageId) {
        val state = _uiState.value
        if (state.isLoading || state.errorKind != null) return
        val targetIndex = state.pages.indexOfFirst { it.id == pageId }
        if (targetIndex < 0 || targetIndex == state.activePageIndex) {
            _uiState.update { it.copy(isPageListOpen = false) }
        } else {
            selectPageIndex(targetIndex, closePageList = true)
        }
    }

    /** Toggles floating HUD and system bar visibility (`PR2`, Q4). */
    fun onToggleChrome() {
        _uiState.update { state ->
            if (state.isLoading || state.errorKind != null) {
                state
            } else {
                state.copy(isChromeVisible = !state.isChromeVisible)
            }
        }
    }

    /** Toggles ephemeral laser pointer mode (`PR3`, Q3). Trail clearing happens inside the surface. */
    fun onToggleLaser() {
        _uiState.update { state ->
            if (state.isLoading || state.errorKind != null) {
                state
            } else {
                state.copy(isLaserEnabled = !state.isLaserEnabled)
            }
        }
    }

    /** Opens the read-only page list sheet when pages are loaded. */
    fun onOpenPageList() {
        _uiState.update { state ->
            if (state.isLoading || state.errorKind != null || state.pages.isEmpty()) {
                state
            } else {
                state.copy(isPageListOpen = true)
            }
        }
    }

    /** Closes the read-only page list sheet. */
    fun onDismissPageList() {
        _uiState.update { it.copy(isPageListOpen = false) }
    }

    /** Retries loading the board when [PresentUiState.errorKind] is [PresentErrorKind.LOAD_FAILED]. */
    fun onRetry() {
        val state = _uiState.value
        if (state.isLoading || state.errorKind != PresentErrorKind.LOAD_FAILED) return
        loadBoard()
    }

    private fun selectPageIndex(index: Int, closePageList: Boolean = false) {
        val state = _uiState.value
        val boardId = state.boardId ?: return
        val targetPage = state.pages.getOrNull(index) ?: return
        savedStateHandle[SAVED_ACTIVE_PAGE_ID_KEY] = targetPage.id.value
        _uiState.update {
            it.copy(
                activePageIndex = index,
                pageRevision = null,
                isPageListOpen = if (closePageList) false else it.isPageListOpen,
            )
        }
        refreshPageRevision(boardId, targetPage.id)
    }

    private fun loadBoard() {
        loadJob?.cancel()
        revisionJob?.cancel()

        val boardId = savedStateHandle.get<String>(PRESENT_BOARD_ID_ARG)
            ?.takeIf(BoardId::isValid)
            ?.let(::BoardId)
        if (boardId == null) {
            _uiState.value = PresentUiState(isLoading = false, errorKind = PresentErrorKind.MISSING_BOARD)
            return
        }

        _uiState.update {
            it.copy(
                isLoading = true,
                boardId = boardId,
                pageRevision = null,
                isPageListOpen = false,
                isChromeVisible = true,
                errorKind = null,
            )
        }
        loadJob = viewModelScope.launch {
            boardReader.observeBoard(boardId)
                .flowOn(ioDispatcher)
                .catch { error -> handleLoadError(boardId, error) }
                .collect { board -> applyBoardSnapshot(boardId, board) }
        }
    }

    private fun applyBoardSnapshot(boardId: BoardId, board: Board?) {
        if (board == null || board.pages.isEmpty()) {
            revisionJob?.cancel()
            _uiState.value = PresentUiState(
                isLoading = false,
                boardId = boardId,
                errorKind = PresentErrorKind.MISSING_BOARD,
            )
            return
        }

        val current = _uiState.value
        val preferredPageId = current.activePage?.id ?: readPreferredPageId()
        val resolvedIndex = board.pages.indexOfFirst { it.id == preferredPageId }.takeIf { it >= 0 } ?: 0
        val activePage = board.pages[resolvedIndex]
        savedStateHandle[SAVED_ACTIVE_PAGE_ID_KEY] = activePage.id.value

        _uiState.update {
            it.copy(
                isLoading = false,
                boardId = boardId,
                boardTitle = board.title?.takeIf(String::isNotBlank),
                pages = board.pages,
                activePageIndex = resolvedIndex,
                pageRevision = if (it.activePage?.id == activePage.id) it.pageRevision else null,
                errorKind = null,
            )
        }
        refreshPageRevision(boardId, activePage.id)
    }

    private fun readPreferredPageId(): PageId? {
        val raw = savedStateHandle.get<String>(SAVED_ACTIVE_PAGE_ID_KEY)
            ?: savedStateHandle.get<String>(PRESENT_INITIAL_PAGE_ID_ARG)
        return raw?.takeIf(PageId::isValid)?.let(::PageId)
    }

    @Suppress("TooGenericExceptionCaught")
    private fun refreshPageRevision(boardId: BoardId, pageId: PageId) {
        val reader = pageRevisionReader ?: return
        revisionJob?.cancel()
        revisionJob = viewModelScope.launch {
            val revision = try {
                withContext(ioDispatcher) { reader.getPageRevision(boardId, pageId)?.lastSeq }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            _uiState.update { state ->
                if (state.boardId == boardId && state.activePage?.id == pageId) {
                    state.copy(pageRevision = revision)
                } else {
                    state
                }
            }
        }
    }

    private fun handleLoadError(boardId: BoardId, error: Throwable) {
        revisionJob?.cancel()
        if (error is CancellationException) throw error
        val kind = when (error) {
            is CorruptOpLogException -> PresentErrorKind.CORRUPT_BOARD
            is IllegalArgumentException -> PresentErrorKind.MISSING_BOARD
            is IOException -> PresentErrorKind.LOAD_FAILED
            else -> PresentErrorKind.LOAD_FAILED
        }
        _uiState.value = PresentUiState(isLoading = false, boardId = boardId, errorKind = kind)
    }
}
