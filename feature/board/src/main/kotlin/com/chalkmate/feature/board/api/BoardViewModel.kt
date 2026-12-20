package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.feature.board.internal.BoardSavedState
import com.chalkmate.feature.board.internal.BoardViewModelDependencies
import com.chalkmate.feature.board.internal.HistoryPageTransition
import com.chalkmate.feature.board.internal.planHistoryPageTransition
import com.chalkmate.feature.board.internal.projectBoardUiState
import com.chalkmate.feature.board.internal.resolvePageIdForBoard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield
import javax.inject.Inject

/**
 * Single source of truth for the board screen's pages, active tool, per-tool colours, and two-stack
 * undo/redo state (`S1-17`).
 */
@HiltViewModel
@Suppress("LongParameterList", "TooManyFunctions")
class BoardViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val openOrCreateBoard: OpenOrCreateBoardUseCase,
    private val addStroke: AddStrokeUseCase,
    private val eraseStrokes: EraseStrokesUseCase,
    private val addPage: AddPageUseCase,
    private val undo: UndoUseCase,
    private val redo: RedoUseCase,
    private val observeBoardHistory: ObserveBoardHistoryUseCase,
    private val sessionSettingsRepository: SessionSettingsRepository,
    dispatchers: DispatcherProvider,
) : ViewModel(CoroutineScope(SupervisorJob() + dispatchers.main)) {

    @Inject
    internal constructor(
        savedStateHandle: SavedStateHandle,
        dependencies: BoardViewModelDependencies,
    ) : this(
        savedStateHandle = savedStateHandle,
        openOrCreateBoard = dependencies.openOrCreateBoard,
        addStroke = dependencies.addStroke,
        eraseStrokes = dependencies.eraseStrokes,
        addPage = dependencies.addPage,
        undo = dependencies.undo,
        redo = dependencies.redo,
        observeBoardHistory = dependencies.observeBoardHistory,
        sessionSettingsRepository = dependencies.sessionSettingsRepository,
        dispatchers = dependencies.dispatchers,
    )

    private val commandMutex = Mutex()
    private val settingsWriteMutex = Mutex()
    private val historySnapshots = MutableStateFlow<UndoRedoHistory.Snapshot?>(null)

    private var currentBoardId: BoardId? = BoardSavedState.readSavedBoardId(savedStateHandle)
    private var selectedPageId: PageId? = BoardSavedState.readSavedPageId(savedStateHandle)
    private var pendingCreatedPageId: PageId? = null
    private var currentSettings: SessionSettings = BoardSavedState.readInitialSettings(savedStateHandle)

    /** Tool and colour picks made before [initialize] loaded the saved settings; applied on top of them. */
    private val toolEditsBeforeInit = mutableListOf<(SessionSettings) -> SessionSettings>()
    private var initialized: Boolean = false

    private val _uiState = MutableStateFlow(
        projectBoardUiState(
            snapshot = null,
            selectedPageId = selectedPageId,
            settings = currentSettings,
            isReady = false,
        ),
    )

    /** Observable board screen state surviving configuration changes and process restarts. */
    val uiState: StateFlow<BoardUiState> = _uiState.asStateFlow()

    init {
        launchSerialized {
            initialize()
        }
    }

    /** Appends finished wet strokes immediately onto [pageId] reported by the ink surface (`D4`). */
    fun onStrokesFinished(pageId: PageId, strokes: List<Element.Stroke>) {
        if (strokes.isEmpty()) return
        launchCommand {
            val boardId = currentBoardId ?: return@launchCommand
            val previousSnapshot = historySnapshots.value
            if (previousSnapshot?.board?.pages?.none { it.id == pageId } == true) return@launchCommand
            val appended = addStroke(boardId, pageId, strokes)
            if (appended.isNotEmpty()) {
                historySnapshots.first { it != null && it !== previousSnapshot }
            }
        }
    }

    /** Appends one `remove_element` op per distinct erased id on the active page (`E1`). */
    fun onEraseHits(elementIds: List<ElementId>) {
        if (elementIds.isEmpty()) return
        val capturedPageId = _uiState.value.currentPage?.id ?: return
        launchCommand {
            val boardId = currentBoardId ?: return@launchCommand
            val previousSnapshot = historySnapshots.value
            if (previousSnapshot?.board?.pages?.none { it.id == capturedPageId } == true) return@launchCommand
            val appended = eraseStrokes(boardId, capturedPageId, elementIds)
            if (appended.isNotEmpty()) {
                historySnapshots.first { it != null && it !== previousSnapshot }
            }
        }
    }

    /** Inserts a new plain page after the active page and switches to it (`P2`). */
    fun onAddPage() {
        launchCommand {
            val boardId = currentBoardId ?: return@launchCommand
            val afterPageId = selectedPageId
                ?: historySnapshots.value?.board?.pages?.lastOrNull()?.id
                ?: return@launchCommand
            val createdOp = addPage(boardId, afterPageId)
            pendingCreatedPageId = createdOp.pageId
            selectPage(boardId, createdOp.pageId)
            historySnapshots.first { snap ->
                snap != null && snap.board.pages.any { page -> page.id == createdOp.pageId }
            }
        }
    }

    /** Moves to the previous page without writing an op (`P3`, `P4`). */
    fun onPreviousPage() {
        launchCommand {
            stepPage(delta = -1)
        }
    }

    /** Moves to the next page without writing an op (`P3`, `P4`). */
    fun onNextPage() {
        launchCommand {
            stepPage(delta = 1)
        }
    }

    /** Reverts the top teacher op, navigating to its page first when on another page (`U7`). */
    fun onUndo() {
        launchCommand {
            val snapshot = historySnapshots.value ?: return@launchCommand
            val targetOp = snapshot.nextUndo?.revertedOp ?: return@launchCommand
            applyHistoryStep(snapshot, targetOp) { boardId -> undo(boardId) }
        }
    }

    /** Re-applies the top undone op, navigating to its page first when appropriate (`U7`). */
    fun onRedo() {
        launchCommand {
            val snapshot = historySnapshots.value ?: return@launchCommand
            val targetOp = snapshot.nextRedo?.revertedOp ?: return@launchCommand
            applyHistoryStep(snapshot, targetOp) { boardId -> redo(boardId) }
        }
    }

    /** Switches the active [DrawingTool], keeping each inking tool's remembered colour (`C4`). */
    fun onSelectTool(tool: DrawingTool) {
        updateToolSettings { settings -> settings.withSelectedTool(tool) }
    }

    /** Selects the active palette's inking tool together with [color] (`C4`, palette rule). */
    fun onSelectColor(color: ColorToken) {
        updateToolSettings { settings -> settings.selectInkingToolAndColor(settings.activePaletteTool, color) }
    }

    private suspend fun applyHistoryStep(
        snapshot: UndoRedoHistory.Snapshot,
        targetOp: CanvasOp,
        mutate: suspend (BoardId) -> CanvasOp?,
    ) {
        val boardId = currentBoardId ?: return
        val transition = planHistoryPageTransition(targetOp, snapshot.board.pages, selectedPageId)
        if (transition is HistoryPageTransition.SwitchBeforeMutation) {
            selectPage(boardId, transition.pageId)
            yield()
        }
        if (mutate(boardId) == null) return
        if (transition is HistoryPageTransition.ShowAfterMutation) {
            pendingCreatedPageId = transition.pageId
            selectPage(boardId, transition.pageId)
            historySnapshots.first { snap ->
                snap != null && snap !== snapshot && snap.board.pages.any { it.id == transition.pageId }
            }
        } else {
            historySnapshots.first { it != null && it !== snapshot }
        }
    }

    private suspend fun initialize() {
        val persisted = readSettingsSafely() ?: SessionSettings()
        val savedBoardId = BoardSavedState.readSavedBoardId(savedStateHandle)
        val savedPageId = BoardSavedState.readSavedPageId(savedStateHandle)
        val openedBoard = openOrCreateBoard(savedBoardId ?: persisted.lastBoardId)

        viewModelScope.launch {
            observeBoardHistory(openedBoard.id).collect { snapshot ->
                onHistoryCollected(snapshot)
            }
        }

        val initialSnapshot = historySnapshots.filterNotNull().first()
        val resolvedPageId = resolvePageIdForBoard(initialSnapshot.board, savedPageId, persisted)
        val resolvedToolSettings = toolEditsBeforeInit.fold(
            BoardSavedState.mergeToolSettings(savedStateHandle, persisted),
        ) { settings, edit -> edit(settings) }
        toolEditsBeforeInit.clear()
        val resolvedSettings = resolvedToolSettings.withLastLocation(initialSnapshot.board.id, resolvedPageId)

        currentBoardId = initialSnapshot.board.id
        selectedPageId = resolvedPageId
        currentSettings = resolvedSettings
        initialized = true
        BoardSavedState.writeAll(savedStateHandle, resolvedSettings)
        publishUiState(initialSnapshot)

        if (resolvedSettings != persisted) {
            persistLatestSettings()
        }
    }

    private fun onHistoryCollected(snapshot: UndoRedoHistory.Snapshot?) {
        historySnapshots.value = snapshot
        if (!initialized || snapshot == null) return

        val pending = pendingCreatedPageId
        if (pending != null && snapshot.board.pages.any { it.id == pending }) {
            pendingCreatedPageId = null
        } else if (shouldFallbackStalePage(snapshot)) {
            val fallbackId = snapshot.board.pages.first().id
            selectedPageId = fallbackId
            currentSettings = currentSettings.withLastLocation(snapshot.board.id, fallbackId)
            BoardSavedState.writeAll(savedStateHandle, currentSettings)
        }
        publishUiState(snapshot)
    }

    private fun shouldFallbackStalePage(snapshot: UndoRedoHistory.Snapshot): Boolean {
        val pages = snapshot.board.pages
        val currentId = selectedPageId
        return pendingCreatedPageId == null &&
            currentId != null &&
            pages.isNotEmpty() &&
            pages.none { it.id == currentId }
    }

    private fun stepPage(delta: Int) {
        val boardId = currentBoardId ?: return
        val pages = historySnapshots.value?.board?.pages.orEmpty()
        val currentIndex = pages.indexOfFirst { it.id == selectedPageId }.coerceAtLeast(0)
        val nextPage = pages.getOrNull(currentIndex + delta)
        if (nextPage != null && nextPage.id != selectedPageId) {
            selectPage(boardId, nextPage.id)
        }
    }

    private fun selectPage(boardId: BoardId, pageId: PageId) {
        selectedPageId = pageId
        val updated = currentSettings.withLastLocation(boardId, pageId)
        currentSettings = updated
        BoardSavedState.writeAll(savedStateHandle, updated)
        publishUiState(historySnapshots.value)
        viewModelScope.launch {
            persistLatestSettings()
        }
    }

    private fun updateToolSettings(transform: (SessionSettings) -> SessionSettings) {
        currentSettings = transform(currentSettings)
        publishUiState(historySnapshots.value)
        if (!initialized) {
            // The saved colours are not loaded yet: keep the pick and replay it on top of them in
            // initialize(). Writing now would store default colours over the remembered ones.
            toolEditsBeforeInit += transform
            return
        }
        BoardSavedState.writeAll(savedStateHandle, currentSettings)
        viewModelScope.launch {
            persistLatestSettings()
        }
    }

    private fun publishUiState(snapshot: UndoRedoHistory.Snapshot?) {
        _uiState.value = projectBoardUiState(
            snapshot = snapshot,
            selectedPageId = selectedPageId,
            settings = currentSettings,
            isReady = initialized,
        )
    }

    private fun launchSerialized(block: suspend () -> Unit) {
        viewModelScope.launch {
            commandMutex.withLock {
                block()
            }
        }
    }

    /**
     * Runs one teacher command. A write the op log rejects ([InvalidCanvasOpException], for example
     * an erase of a stroke an undo just removed) or a storage failure drops that command only: the
     * board stays usable and shows the log as it is, instead of the whole app crashing.
     */
    @Suppress("TooGenericExceptionCaught") // A failed command must not tear down the board session.
    private fun launchCommand(block: suspend () -> Unit) {
        launchSerialized {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                publishUiState(historySnapshots.value)
            }
        }
    }

    @Suppress("TooGenericExceptionCaught") // Non-cancellation storage failures must not tear down active board session.
    private suspend fun readSettingsSafely(): SessionSettings? = try {
        sessionSettingsRepository.getSettings()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    @Suppress("TooGenericExceptionCaught") // Non-cancellation storage failures must not tear down active board session.
    private suspend fun persistLatestSettings() {
        settingsWriteMutex.withLock {
            val latest = currentSettings
            try {
                sessionSettingsRepository.updateSettings { latest }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // SavedStateHandle retains latest UI state for the current session even if disk persistence fails.
            }
        }
    }
}
