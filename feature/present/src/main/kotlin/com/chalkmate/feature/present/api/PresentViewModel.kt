package com.chalkmate.feature.present.api

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.domain.api.PageThumbnailProvider
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.present.internal.PresentViewModelDependencies
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

private const val SAVED_ACTIVE_PAGE_ID_KEY: String = "present_active_page_id"
private const val TIMER_TICK_MS: Long = 1_000L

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
    private val pageThumbnailProvider: PageThumbnailProvider? = null,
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
        pageThumbnailProvider = dependencies.pageThumbnailProvider,
    )

    private val ioDispatcher = dispatchers.io
    private val _uiState = MutableStateFlow(PresentUiState())
    private val _pageThumbnails = MutableStateFlow<Map<PageId, ByteArray>>(emptyMap())
    private var loadJob: Job? = null
    private var revisionJob: Job? = null
    private var thumbnailLoadJob: Job? = null
    private var timerJob: Job? = null

    /** Observable state for [PresentScreen]. */
    val uiState: StateFlow<PresentUiState> = _uiState.asStateFlow()

    /** Transient cache-only PNG previews loaded on demand when the `"Pages"` sheet opens (`PG2`). */
    val pageThumbnails: StateFlow<Map<PageId, ByteArray>> = _pageThumbnails.asStateFlow()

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
                val enable = !state.isLaserEnabled
                state.copy(
                    isLaserEnabled = enable,
                    focusTools = if (enable) {
                        state.focusTools.copy(
                            spotlightEnabled = false,
                            curtainEnabled = false,
                            quickMarkupEnabled = false,
                        )
                    } else {
                        state.focusTools
                    },
                )
            }
        }
    }

    /** Opens the read-only page list sheet when pages are loaded and fetches cached thumbnails (`PG2`). */
    fun onOpenPageList() {
        val state = _uiState.value
        if (state.isLoading || state.errorKind != null || state.pages.isEmpty()) return
        _uiState.update { it.copy(isPageListOpen = true) }
        loadPageThumbnails()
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

    /** Toggles the ephemeral lesson timer panel without stopping a running timer (`PT1`). */
    fun onToggleTimerPanel() {
        _uiState.update { state ->
            if (state.isLoading || state.errorKind != null) {
                state
            } else {
                val open = !state.timer.isPanelOpen
                state.copy(
                    timer = state.timer.copy(isPanelOpen = open),
                    focusTools = if (open) state.focusTools.copy(isPanelOpen = false) else state.focusTools,
                )
            }
        }
    }

    /** Toggles the ephemeral Present tools panel (`PT2`). */
    fun onToggleToolsPanel() {
        _uiState.update { state ->
            if (state.isLoading || state.errorKind != null) {
                state
            } else {
                val open = !state.focusTools.isPanelOpen
                state.copy(
                    focusTools = state.focusTools.copy(isPanelOpen = open),
                    timer = if (open) state.timer.copy(isPanelOpen = false) else state.timer,
                )
            }
        }
    }

    /** Collapses the Present tools panel while keeping any active overlay visible (`PT2`). */
    fun onHideToolsPanel() {
        _uiState.update { it.copy(focusTools = it.focusTools.copy(isPanelOpen = false)) }
    }

    /** Toggles the draggable Spotlight cutout overlay (`PT2`). */
    fun onToggleSpotlight() = updateFocusTool { enable ->
        copy(spotlightEnabled = enable, curtainEnabled = false, quickMarkupEnabled = false)
    }

    /** Toggles the draggable top-down Screen Curtain overlay (`PT2`). */
    fun onToggleCurtain() = updateFocusTool { enable ->
        copy(curtainEnabled = enable, spotlightEnabled = false, quickMarkupEnabled = false)
    }

    /** Toggles ephemeral Quick Markup ink over the slide (`PT2`). */
    fun onToggleQuickMarkup() = updateFocusTool { enable ->
        copy(quickMarkupEnabled = enable, spotlightEnabled = false, curtainEnabled = false)
    }

    /** Increments the clear token so `InkPresentSurface` wipes temporary quick markup strokes (`PT2`). */
    fun onClearQuickMarkup() {
        _uiState.update { state ->
            if (state.isLoading || state.errorKind != null) {
                state
            } else {
                val nextToken = state.focusTools.quickMarkupClearToken + 1
                state.copy(focusTools = state.focusTools.copy(quickMarkupClearToken = nextToken))
            }
        }
    }

    private fun updateFocusTool(transform: PresentFocusToolsState.(Boolean) -> PresentFocusToolsState) {
        _uiState.update { state ->
            if (state.isLoading || state.errorKind != null) {
                state
            } else {
                val next = state.focusTools.transform(state.focusTools.transform(true) != state.focusTools)
                state.copy(
                    focusTools = next,
                    isLaserEnabled = if (next.hasActiveTool) false else state.isLaserEnabled,
                )
            }
        }
    }

    /** Collapses the timer panel back to the HUD chip while keeping the timer ticking (`PT1`). */
    fun onHideTimerPanel() {
        _uiState.update { state -> state.copy(timer = state.timer.copy(isPanelOpen = false)) }
    }

    /** Switches between stopwatch and countdown presets, stopping and resetting the timer (`PT1`). */
    fun onSelectTimerMode(mode: PresentTimerMode) {
        val state = _uiState.value
        if (state.isLoading || state.errorKind != null) return
        stopTimerJob()
        _uiState.update {
            it.copy(
                timer = PresentTimerState(
                    mode = mode,
                    isPanelOpen = it.timer.isPanelOpen,
                    elapsedSeconds = 0,
                    remainingSeconds = mode.durationSeconds,
                    isRunning = false,
                    isExpired = false,
                ),
            )
        }
    }

    /** Starts or pauses the ephemeral lesson timer (`PT1`). Restarting after expiry resets the preset. */
    fun onToggleTimerRunning() {
        val state = _uiState.value
        if (state.isLoading || state.errorKind != null) return
        if (state.timer.isRunning) {
            stopTimerJob()
            _uiState.update { it.copy(timer = it.timer.copy(isRunning = false)) }
        } else {
            val resetExpired = state.timer.isExpired && state.timer.mode != PresentTimerMode.STOPWATCH
            _uiState.update { current ->
                current.copy(
                    timer = current.timer.copy(
                        remainingSeconds = if (resetExpired) {
                            current.timer.mode.durationSeconds
                        } else {
                            current.timer.remainingSeconds
                        },
                        isRunning = true,
                        isExpired = false,
                    ),
                )
            }
            startTimerJob()
        }
    }

    /** Stops and resets the lesson timer to its current mode's starting value (`PT1`). */
    fun onResetTimer() {
        val state = _uiState.value
        if (state.isLoading || state.errorKind != null) return
        stopTimerJob()
        _uiState.update { current ->
            current.copy(
                timer = PresentTimerState(
                    mode = current.timer.mode,
                    isPanelOpen = current.timer.isPanelOpen,
                    elapsedSeconds = 0,
                    remainingSeconds = current.timer.mode.durationSeconds,
                    isRunning = false,
                    isExpired = false,
                ),
            )
        }
    }

    private fun startTimerJob() {
        stopTimerJob()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(TIMER_TICK_MS)
                val keepTicking = advanceTimerByOneSecond()
                if (!keepTicking) break
            }
        }
    }

    private fun stopTimerJob() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun advanceTimerByOneSecond(): Boolean {
        var shouldContinue = false
        _uiState.update { state ->
            val current = state.timer
            if (!current.isRunning || state.errorKind != null || state.isLoading) {
                state
            } else {
                val next = tickTimerState(current)
                shouldContinue = next.isRunning
                state.copy(timer = next)
            }
        }
        return shouldContinue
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
        thumbnailLoadJob?.cancel()
        _pageThumbnails.value = emptyMap()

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
            thumbnailLoadJob?.cancel()
            _pageThumbnails.value = emptyMap()
            stopTimerJob()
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

    @Suppress("TooGenericExceptionCaught")
    private fun loadPageThumbnails() {
        val provider = pageThumbnailProvider ?: return
        val state = _uiState.value
        val boardId = state.boardId ?: return
        val pageIds = state.pages.map { it.id }
        thumbnailLoadJob?.cancel()
        if (pageIds.isEmpty()) {
            _pageThumbnails.value = emptyMap()
        } else {
            thumbnailLoadJob = viewModelScope.launch {
                val loaded = LinkedHashMap<PageId, ByteArray>(pageIds.size)
                for (pageId in pageIds) {
                    val bytes = try {
                        withContext(ioDispatcher) { provider.getThumbnailPng(boardId, pageId) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    if (bytes != null) loaded[pageId] = bytes
                }
                if (_uiState.value.boardId == boardId) {
                    _pageThumbnails.value = loaded
                }
            }
        }
    }

    private fun handleLoadError(boardId: BoardId, error: Throwable) {
        revisionJob?.cancel()
        thumbnailLoadJob?.cancel()
        _pageThumbnails.value = emptyMap()
        stopTimerJob()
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

private fun tickTimerState(current: PresentTimerState): PresentTimerState =
    if (current.mode == PresentTimerMode.STOPWATCH) {
        current.copy(elapsedSeconds = current.elapsedSeconds + 1)
    } else {
        val nextRemaining = (current.remainingSeconds - 1).coerceAtLeast(0)
        if (nextRemaining == 0) {
            current.copy(remainingSeconds = 0, isRunning = false, isExpired = true)
        } else {
            current.copy(remainingSeconds = nextRemaining)
        }
    }
