package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.PageDeleter
import com.chalkmate.core.domain.api.PageOpReader
import com.chalkmate.core.domain.api.PageRevision
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.SetPageBackgroundUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PanDirection
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.Viewport
import com.chalkmate.feature.board.internal.BoardSavedState
import com.chalkmate.feature.board.internal.BoardViewModelDependencies
import com.chalkmate.feature.board.internal.HistoryPageTransition
import com.chalkmate.feature.board.internal.NoOpPageOpReader
import com.chalkmate.feature.board.internal.applyBoardOwnedSettingsOnto
import com.chalkmate.feature.board.internal.mergeExternalSessionSettings
import com.chalkmate.feature.board.internal.pageBeforeRemovedPage
import com.chalkmate.feature.board.internal.planHistoryPageTransition
import com.chalkmate.feature.board.internal.projectBoardUiState
import com.chalkmate.feature.board.internal.readPageFirstPreviewSafely
import com.chalkmate.feature.board.internal.readPageRevisionSafely
import com.chalkmate.feature.board.internal.resolvePageIdForBoard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield
import javax.inject.Inject

/**
 * Single source of truth for the board screen's pages, active tool, per-tool colours, stylus-only
 * mode, error state, and ADR 0008 two-stack group undo/redo state (`S1-17`, `S2-11`).
 */
@HiltViewModel
@Suppress("LongParameterList", "TooManyFunctions")
class BoardViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val openOrCreateBoard: OpenOrCreateBoardUseCase,
    private val addStroke: AddStrokeUseCase,
    private val eraseStrokes: EraseStrokesUseCase,
    private val addPage: AddPageUseCase,
    private val deletePage: PageDeleter,
    private val undo: UndoUseCase,
    private val redo: RedoUseCase,
    private val observeBoardHistory: ObserveBoardHistoryUseCase,
    private val sessionSettingsRepository: SessionSettingsRepository,
    dispatchers: DispatcherProvider,
    private val pageRevisionReader: PageRevisionReader = NoOpPageRevisionReader,
    private val pageOpReader: PageOpReader = NoOpPageOpReader,
    private val setPageBackground: SetPageBackgroundUseCase? = null,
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
        deletePage = dependencies.deletePage,
        undo = dependencies.undo,
        redo = dependencies.redo,
        observeBoardHistory = dependencies.observeBoardHistory,
        sessionSettingsRepository = dependencies.sessionSettingsRepository,
        dispatchers = dependencies.dispatchers,
        pageRevisionReader = dependencies.pageRevisionReader,
        pageOpReader = dependencies.pageOpReader,
        setPageBackground = dependencies.setPageBackground,
    )

    private val computeDispatcher = dispatchers.default
    private val commandMutex = Mutex()
    private val settingsWriteMutex = Mutex()
    private val historySnapshots = MutableStateFlow<UndoRedoHistory.Snapshot?>(null)
    private val isCorruptFlow = MutableStateFlow(false)

    private var currentBoardId: BoardId? = BoardSavedState.readSavedBoardId(savedStateHandle)
    private var selectedPageId: PageId? = BoardSavedState.readSavedPageId(savedStateHandle)
    private var currentViewport: Viewport = BoardSavedState.readViewport(savedStateHandle)
    private var pendingPageId: PageId? = null
    private var pageFirstPreview: Page? = null
    private var currentPageRevision: Long? = null
    private var pendingCreatedPageId: PageId? = null
    private var pendingDeleteTargetPageId: PageId? = null
    private var isWritingGroup: Boolean = false
    private var stylusOnlyHintShownForOpen: Boolean = false
    private var showStylusOnlyHint: Boolean = false
    private var deletedPageNumber: Int? = null
    private var showPageJumpAnnouncement: Boolean = false
    private var hintBoardId: BoardId? = null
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
            viewport = currentViewport,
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
        if (!initialized || strokes.isEmpty() || isCorruptFlow.value) return
        launchCommand {
            if (!initialized || isCorruptFlow.value) return@launchCommand
            val boardId = currentBoardId ?: return@launchCommand
            val previousSnapshot = historySnapshots.value
            if (previousSnapshot?.board?.pages?.none { it.id == pageId } == true) return@launchCommand
            runGroupWrite {
                val appended = addStroke(boardId, pageId, strokes)
                if (appended.isNotEmpty()) {
                    historySnapshots.first { it != null && it !== previousSnapshot }
                }
            }
        }
    }

    /** Appends one `remove_element` op per distinct erased id on the active page (`E1`, `G1`). */
    fun onEraseHits(elementIds: List<ElementId>) {
        if (!initialized || elementIds.isEmpty() || isCorruptFlow.value) return
        val capturedPageId = _uiState.value.currentPage?.id ?: return
        launchCommand {
            if (!initialized || isCorruptFlow.value) return@launchCommand
            val boardId = currentBoardId ?: return@launchCommand
            val previousSnapshot = historySnapshots.value
            if (previousSnapshot?.board?.pages?.none { it.id == capturedPageId } == true) return@launchCommand
            runGroupWrite {
                val appended = eraseStrokes(boardId, capturedPageId, elementIds)
                if (appended.isNotEmpty()) {
                    historySnapshots.first { it != null && it !== previousSnapshot }
                }
            }
        }
    }

    /** Inserts a new page using [SessionSettings.defaultPageBackground] after the active page (`P2`, `Q3`). */
    fun onAddPage() {
        if (!initialized || isCorruptFlow.value) return
        launchCommand {
            if (!initialized || isCorruptFlow.value) return@launchCommand
            val boardId = currentBoardId ?: return@launchCommand
            val afterPageId = selectedPageId
                ?: historySnapshots.value?.board?.pages?.lastOrNull()?.id
                ?: return@launchCommand
            runGroupWrite {
                val createdOp = addPage(boardId, afterPageId, background = currentSettings.defaultPageBackground)
                pendingCreatedPageId = createdOp.pageId
                selectPage(boardId, createdOp.pageId)
                historySnapshots.first { snap ->
                    snap != null && snap.board.pages.any { page -> page.id == createdOp.pageId }
                }
            }
        }
    }

    /** Changes the active page's paper background via `set_page_background` (`1.3`, ADR 0011). */
    fun onPageBackgroundSelected(background: PageBackground) {
        if (!initialized || isCorruptFlow.value) return
        launchCommand {
            if (!initialized || isCorruptFlow.value) return@launchCommand
            val boardId = currentBoardId ?: return@launchCommand
            val pageId = selectedPageId ?: return@launchCommand
            val useCase = setPageBackground ?: return@launchCommand
            val previousSnapshot = historySnapshots.value
            val currentPage = previousSnapshot?.board?.pages?.firstOrNull { it.id == pageId } ?: return@launchCommand
            if (currentPage.background == background) return@launchCommand
            runGroupWrite {
                val appended = useCase(boardId, pageId, background)
                if (appended != null) {
                    historySnapshots.first { it != null && it !== previousSnapshot }
                }
            }
        }
    }

    /** Jumps directly to [pageId], keeping zoom at top-left and announcing the destination (`PJ1`). */
    fun onJumpToPage(pageId: PageId) {
        if (!initialized || isCorruptFlow.value) return
        launchCommand {
            if (!initialized || isCorruptFlow.value) return@launchCommand
            val boardId = currentBoardId ?: return@launchCommand
            val pages = historySnapshots.value?.board?.pages.orEmpty()
            val targetPage = pages.firstOrNull { it.id == pageId } ?: return@launchCommand
            if (targetPage.id != selectedPageId) {
                selectPage(boardId, targetPage.id)
                showPageJumpAnnouncement = true
                publishUiState(historySnapshots.value)
            }
        }
    }

    /** Deletes the active page and its elements as one undoable group (`DP2`, `DP4`, `DP5`, `DP6`). */
    fun onDeletePage() {
        if (!initialized || isCorruptFlow.value || isWritingGroup) return
        if (_uiState.value.pages.size <= 1) return
        launchCommand {
            deleteCurrentPage()
        }
    }

    private suspend fun deleteCurrentPage() {
        val plan = resolveDeletePlan() ?: return
        pendingDeleteTargetPageId = plan.targetAfterDeleteId
        try {
            runGroupWrite {
                val appended = deletePage(plan.boardId, plan.deletedPageId)
                if (appended.isNotEmpty()) {
                    deletedPageNumber = plan.deletedIndex + 1
                    selectPage(plan.boardId, plan.targetAfterDeleteId)
                    historySnapshots.first { snap ->
                        snap != null && snap !== plan.snapshot && snap.board.pages.none { it.id == plan.deletedPageId }
                    }
                }
            }
        } finally {
            pendingDeleteTargetPageId = null
        }
    }

    private fun resolveDeletePlan(): DeletePagePlan? {
        val boardId = currentBoardId
        val snapshot = historySnapshots.value
        val pages = snapshot?.board?.pages.orEmpty()
        val deletedIndex = pages.indexOfFirst { it.id == selectedPageId }
        val eligible = !isCorruptFlow.value && !isWritingGroup &&
            boardId != null && snapshot != null && pages.size > 1 && deletedIndex >= 0
        if (!eligible) return null
        val deletedPageId = pages[deletedIndex].id
        return pageBeforeRemovedPage(pages, deletedPageId)?.let { targetId ->
            DeletePagePlan(boardId, snapshot, deletedIndex, deletedPageId, targetId)
        }
    }

    private data class DeletePagePlan(
        val boardId: BoardId,
        val snapshot: UndoRedoHistory.Snapshot,
        val deletedIndex: Int,
        val deletedPageId: PageId,
        val targetAfterDeleteId: PageId,
    )

    /** Moves to the previous page without writing an op (`P3`, `P4`). */
    fun onPreviousPage() {
        if (!initialized || isCorruptFlow.value) return
        launchCommand {
            if (!initialized || isCorruptFlow.value) return@launchCommand
            stepPage(delta = -1)
        }
    }

    /** Moves to the next page without writing an op (`P3`, `P4`). */
    fun onNextPage() {
        if (!initialized || isCorruptFlow.value) return
        launchCommand {
            if (!initialized || isCorruptFlow.value) return@launchCommand
            stepPage(delta = 1)
        }
    }

    /** Reverts the top teacher op group, switching pages as needed (`G1`, `G5`, `G9`, `DP2`, `U7`). */
    fun onUndo() {
        if (!initialized || isCorruptFlow.value || isWritingGroup) return
        launchCommand {
            if (!initialized || isCorruptFlow.value || isWritingGroup) return@launchCommand
            val snapshot = historySnapshots.value ?: return@launchCommand
            val targetGroup = snapshot.nextUndoGroup ?: return@launchCommand
            applyHistoryStep(snapshot, targetGroup) { boardId -> undo.undoGroup(boardId) }
        }
    }

    /** Re-applies the top undone op group, switching pages as needed (`G1`, `G5`, `G9`, `DP7`, `U7`). */
    fun onRedo() {
        if (!initialized || isCorruptFlow.value || isWritingGroup) return
        launchCommand {
            if (!initialized || isCorruptFlow.value || isWritingGroup) return@launchCommand
            val snapshot = historySnapshots.value ?: return@launchCommand
            val targetGroup = snapshot.nextRedoGroup ?: return@launchCommand
            applyHistoryStep(snapshot, targetGroup) { boardId -> redo.redoGroup(boardId) }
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

    /** Toggles stylus-and-mouse-only input mode and persists it with session settings (`SO1`). */
    fun onToggleStylusOnly() {
        updateToolSettings { settings -> settings.withStylusOnly(!settings.stylusOnly) }
    }

    /** Shows the 'Stylus only is on' hint at most once per board open (`SO4`). */
    fun onStylusOnlyFingerIgnored() {
        if (!currentSettings.stylusOnly || stylusOnlyHintShownForOpen) return
        stylusOnlyHintShownForOpen = true
        showStylusOnlyHint = true
        publishUiState(historySnapshots.value)
    }

    /** Dismisses the 'Stylus only is on' hint (`SO4`). */
    fun onStylusOnlyHintDismissed() {
        if (!showStylusOnlyHint) return
        showStylusOnlyHint = false
        publishUiState(historySnapshots.value)
    }

    /** Clears the one-shot deleted page announcement number after accessibility announces it (`DP6`). */
    fun onDeletedPageAnnouncementShown() {
        if (deletedPageNumber == null) return
        deletedPageNumber = null
        publishUiState(historySnapshots.value)
    }

    /** Clears the one-shot page-jump announcement after accessibility announces it (`PJ1`). */
    fun onPageJumpAnnouncementShown() {
        if (!showPageJumpAnnouncement) return
        showPageJumpAnnouncement = false
        publishUiState(historySnapshots.value)
    }

    /** Updates the view-only [Viewport] in saved state without writing any op or setting (ADR 0010). */
    fun onViewportChange(viewport: Viewport) {
        updateViewport(viewport.clamped())
    }

    /** Steps to the next higher zoom level around the centre of the visible region (`Z4`). */
    fun onZoomIn() {
        if (isCorruptFlow.value) return
        updateViewport(currentViewport.nextZoomIn())
    }

    /** Steps to the next lower zoom level around the centre of the visible region (`Z4`). */
    fun onZoomOut() {
        if (isCorruptFlow.value) return
        updateViewport(currentViewport.nextZoomOut())
    }

    /** Resets the viewport to 100% fit (`Z4`). */
    fun onFitPage() {
        if (isCorruptFlow.value) return
        updateViewport(Viewport.FIT)
    }

    /** Moves the zoomed viewport by half the visible area in [direction] (`Z5`). */
    fun onMovePage(direction: PanDirection) {
        if (isCorruptFlow.value || currentViewport.isFit) return
        updateViewport(currentViewport.move(direction))
    }

    private fun updateViewport(next: Viewport) {
        if (next == currentViewport) return
        currentViewport = next
        BoardSavedState.writeViewport(savedStateHandle, next)
        publishUiState(historySnapshots.value)
    }

    private suspend fun applyHistoryStep(
        snapshot: UndoRedoHistory.Snapshot,
        targetGroup: UndoRedoHistory.PendingGroup,
        mutate: suspend (BoardId) -> List<CanvasOp>,
    ) {
        val boardId = currentBoardId ?: return
        val transition = planHistoryPageTransition(targetGroup, snapshot.board.pages, selectedPageId)
        if (transition is HistoryPageTransition.SwitchBeforeMutation) {
            selectPage(boardId, transition.pageId)
            yield()
        }
        runGroupWrite {
            val written = mutate(boardId)
            if (written.isNotEmpty()) {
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
        }
    }

    private suspend fun <T> runGroupWrite(block: suspend () -> T): T {
        isWritingGroup = true
        publishUiState(historySnapshots.value)
        return try {
            block()
        } finally {
            isWritingGroup = false
            publishUiState(historySnapshots.value)
        }
    }

    private suspend fun initialize() {
        val persisted = readSettingsSafely() ?: SessionSettings()
        val savedBoardId = BoardSavedState.readSavedBoardId(savedStateHandle)
        val savedPageId = BoardSavedState.readSavedPageId(savedStateHandle)
        val resolvedToolSettings = toolEditsBeforeInit.fold(
            BoardSavedState.mergeToolSettings(savedStateHandle, persisted),
        ) { settings, edit -> edit(settings) }
        toolEditsBeforeInit.clear()
        currentSettings = resolvedToolSettings

        val targetBoardId = savedBoardId ?: persisted.lastBoardId
        val targetPageId = savedPageId ?: targetBoardId?.let(persisted::lastPageFor)
        if (targetBoardId != null && targetPageId != null) {
            publishPendingSavedImageState(targetBoardId, targetPageId, resolvedToolSettings)
            publishPageFirstPreviewIfAvailable(targetBoardId, targetPageId)
        }

        val openedBoard = try {
            openOrCreateBoard(targetBoardId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: CorruptOpLogException) {
            markCorrupt(targetBoardId)
            return
        }

        if (hintBoardId != openedBoard.id) {
            hintBoardId = openedBoard.id
            stylusOnlyHintShownForOpen = false
            showStylusOnlyHint = false
        }

        startObservingHistory(openedBoard.id)

        val (initialSnapshot, corrupt) = combine(historySnapshots, isCorruptFlow) { snap, isCorrupt ->
            snap to isCorrupt
        }.first { (snap, isCorrupt) -> isCorrupt || snap != null }
        if (corrupt || initialSnapshot == null) return

        finishInitialization(
            initialSnapshot = initialSnapshot,
            savedBoardId = savedBoardId,
            savedPageId = savedPageId,
            persisted = persisted,
            resolvedToolSettings = resolvedToolSettings,
        )
    }

    private fun startObservingHistory(boardId: BoardId) {
        viewModelScope.launch {
            observeBoardHistory(boardId)
                .catch { error ->
                    if (error is CorruptOpLogException) {
                        markCorrupt(boardId)
                    } else {
                        throw error
                    }
                }
                .collect { snapshot ->
                    onHistoryCollected(snapshot)
                }
        }
    }

    private suspend fun finishInitialization(
        initialSnapshot: UndoRedoHistory.Snapshot,
        savedBoardId: BoardId?,
        savedPageId: PageId?,
        persisted: SessionSettings,
        resolvedToolSettings: SessionSettings,
    ) {
        val resolvedPageId = resolvePageIdForBoard(initialSnapshot.board, savedPageId, persisted)
        val latestToolSettings = toolEditsBeforeInit.fold(resolvedToolSettings) { settings, edit -> edit(settings) }
        toolEditsBeforeInit.clear()
        val resolvedSettings = latestToolSettings.withLastLocation(initialSnapshot.board.id, resolvedPageId)

        if (savedBoardId != initialSnapshot.board.id) {
            currentViewport = Viewport.FIT
            BoardSavedState.writeViewport(savedStateHandle, currentViewport)
        }
        currentBoardId = initialSnapshot.board.id
        selectedPageId = resolvedPageId
        pendingPageId = null
        pageFirstPreview = null
        currentPageRevision =
            readPageRevisionSafely(pageRevisionReader, initialSnapshot.board.id, resolvedPageId)?.lastSeq
        currentSettings = resolvedSettings
        initialized = true
        BoardSavedState.writeAll(savedStateHandle, resolvedSettings)
        publishUiState(initialSnapshot)

        if (resolvedSettings != persisted) {
            persistLatestSettings()
        }
        startObservingSettings()
    }

    private fun startObservingSettings() {
        viewModelScope.launch {
            var lastObservedStylusOnly: Boolean? = null
            sessionSettingsRepository.observeSettings()
                .catch { error ->
                    if (error is CancellationException) throw error
                }
                .collect { emitted ->
                    val updated = mergeExternalSessionSettings(currentSettings, emitted, lastObservedStylusOnly)
                    lastObservedStylusOnly = emitted.stylusOnly
                    if (updated != currentSettings) {
                        val stylusChanged = updated.stylusOnly != currentSettings.stylusOnly
                        currentSettings = updated
                        if (stylusChanged) BoardSavedState.writeAll(savedStateHandle, currentSettings)
                        publishUiState(historySnapshots.value)
                    }
                }
        }
    }

    private suspend fun publishPageFirstPreviewIfAvailable(boardId: BoardId, pageId: PageId) {
        if (currentPageRevision == null) return
        val preview = readPageFirstPreviewSafely(pageOpReader, computeDispatcher, boardId, pageId) ?: return
        pageFirstPreview = preview
        pendingPageId = null
        publishUiState(null)
    }

    private suspend fun publishPendingSavedImageState(
        targetBoardId: BoardId,
        targetPageId: PageId,
        baseToolSettings: SessionSettings,
    ) {
        currentBoardId = targetBoardId
        selectedPageId = targetPageId
        pendingPageId = targetPageId
        currentPageRevision = readPageRevisionSafely(pageRevisionReader, targetBoardId, targetPageId)?.lastSeq
        currentSettings = baseToolSettings.copy(lastBoardId = targetBoardId, lastPageId = targetPageId)
        publishUiState(null)
    }

    private suspend fun onHistoryCollected(snapshot: UndoRedoHistory.Snapshot?) {
        historySnapshots.value = snapshot
        if (!initialized || snapshot == null) return

        val pending = pendingCreatedPageId
        if (pending != null && snapshot.board.pages.any { it.id == pending }) {
            pendingCreatedPageId = null
        } else if (shouldFallbackStalePage(snapshot)) {
            val fallbackId = pendingDeleteTargetPageId
                ?.takeIf { target -> snapshot.board.pages.any { it.id == target } }
                ?: snapshot.board.pages.first().id
            selectedPageId = fallbackId
            currentSettings = currentSettings.withLastLocation(snapshot.board.id, fallbackId)
            BoardSavedState.writeAll(savedStateHandle, currentSettings)
        }
        val activePageId = selectedPageId?.takeIf { id -> snapshot.board.pages.any { it.id == id } }
        currentPageRevision =
            activePageId?.let { readPageRevisionSafely(pageRevisionReader, snapshot.board.id, it)?.lastSeq }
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
        val pageChanged = selectedPageId != null && selectedPageId != pageId
        selectedPageId = pageId
        currentPageRevision = null
        showPageJumpAnnouncement = false
        if (pageChanged) {
            currentViewport = currentViewport.forPageSwitch()
            BoardSavedState.writeViewport(savedStateHandle, currentViewport)
        }
        val updated = currentSettings.withLastLocation(boardId, pageId)
        currentSettings = updated
        BoardSavedState.writeAll(savedStateHandle, updated)
        publishUiState(historySnapshots.value)
        viewModelScope.launch {
            val revision = readPageRevisionSafely(pageRevisionReader, boardId, pageId)?.lastSeq
            if (currentBoardId == boardId && selectedPageId == pageId) {
                currentPageRevision = revision
                publishUiState(historySnapshots.value)
            }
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

    private fun markCorrupt(boardId: BoardId? = currentBoardId) {
        if (boardId != null) {
            currentBoardId = boardId
            currentSettings = currentSettings.copy(lastBoardId = boardId)
        }
        isCorruptFlow.value = true
        pendingPageId = null
        pageFirstPreview = null
        currentPageRevision = null
        initialized = true
        publishUiState(historySnapshots.value)
    }

    private fun publishUiState(snapshot: UndoRedoHistory.Snapshot?) {
        _uiState.value = projectBoardUiState(
            snapshot = snapshot,
            selectedPageId = selectedPageId,
            settings = currentSettings,
            isReady = initialized,
            isWritingGroup = isWritingGroup,
            showStylusOnlyHint = showStylusOnlyHint,
            deletedPageNumber = deletedPageNumber,
            isCorrupt = isCorruptFlow.value,
            pendingPageId = pendingPageId,
            pageRevision = currentPageRevision,
            viewport = currentViewport,
            pageFirstPreview = pageFirstPreview,
            showPageJumpAnnouncement = showPageJumpAnnouncement,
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
     * board stays usable and shows the log as it is, instead of the whole app crashing. A
     * [CorruptOpLogException] switches the board to its read-only error state (`Q5`).
     */
    @Suppress("TooGenericExceptionCaught") // A failed command must not tear down the board session.
    private fun launchCommand(block: suspend () -> Unit) {
        launchSerialized {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: CorruptOpLogException) {
                markCorrupt()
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
                sessionSettingsRepository.updateSettings { existing -> applyBoardOwnedSettingsOnto(existing, latest) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // SavedStateHandle retains latest UI state for the current session even if disk persistence fails.
            }
        }
    }
}

private object NoOpPageRevisionReader : PageRevisionReader {
    override suspend fun getPageRevision(boardId: BoardId, pageId: PageId): PageRevision? = null
}
