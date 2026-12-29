package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.AddEquationUseCase
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddShapeUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.AddTextUseCase
import com.chalkmate.core.domain.api.CalculatorState
import com.chalkmate.core.domain.api.ClassroomDiagramKind
import com.chalkmate.core.domain.api.ClearPageUseCase
import com.chalkmate.core.domain.api.CommitGeometryUseCase
import com.chalkmate.core.domain.api.CommitGraphPlotUseCase
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DEFAULT_EQUATION_SIZE
import com.chalkmate.core.domain.api.DeleteElementsUseCase
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.DuplicateElementsUseCase
import com.chalkmate.core.domain.api.DuplicatePageUseCase
import com.chalkmate.core.domain.api.ElementClipboard
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.FlipAxis
import com.chalkmate.core.domain.api.FlipSelectionUseCase
import com.chalkmate.core.domain.api.GeometryToolKind
import com.chalkmate.core.domain.api.GeometryToolboxState
import com.chalkmate.core.domain.api.GraphPlotterState
import com.chalkmate.core.domain.api.ImportPdfPagesUseCase
import com.chalkmate.core.domain.api.InsertClassroomDiagramUseCase
import com.chalkmate.core.domain.api.InsertImageUseCase
import com.chalkmate.core.domain.api.InsertSolvedStepsUseCase
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.domain.api.MathSolver
import com.chalkmate.core.domain.api.MoveElementsUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.PageDeleter
import com.chalkmate.core.domain.api.PageOpReader
import com.chalkmate.core.domain.api.PageRevision
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.domain.api.PageThumbnailProvider
import com.chalkmate.core.domain.api.PasteElementsUseCase
import com.chalkmate.core.domain.api.RecognizeStrokesToTextUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.ReorderElementsUseCase
import com.chalkmate.core.domain.api.ReorderPagesUseCase
import com.chalkmate.core.domain.api.ResizeElementsUseCase
import com.chalkmate.core.domain.api.RotateSelectionUseCase
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.SetPageBackgroundUseCase
import com.chalkmate.core.domain.api.SetPageTitleUseCase
import com.chalkmate.core.domain.api.SetSquarePreset
import com.chalkmate.core.domain.api.SnapSelectionToShapeUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.domain.api.UpdateEquationUseCase
import com.chalkmate.core.domain.api.UpdateImageAltUseCase
import com.chalkmate.core.domain.api.UpdateTextUseCase
import com.chalkmate.core.domain.api.withHighlighterWidthPreset
import com.chalkmate.core.domain.api.withPenWidthPreset
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PanDirection
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.Viewport
import com.chalkmate.feature.board.internal.BoardClassroomV2Controller
import com.chalkmate.feature.board.internal.BoardElementsController
import com.chalkmate.feature.board.internal.BoardEquationController
import com.chalkmate.feature.board.internal.BoardGeometryController
import com.chalkmate.feature.board.internal.BoardHandwritingController
import com.chalkmate.feature.board.internal.BoardLassoController
import com.chalkmate.feature.board.internal.BoardRotationController
import com.chalkmate.feature.board.internal.BoardSavedState
import com.chalkmate.feature.board.internal.BoardSessionHelpers
import com.chalkmate.feature.board.internal.BoardShapeSnapController
import com.chalkmate.feature.board.internal.BoardStemToolsController
import com.chalkmate.feature.board.internal.BoardViewModelDependencies
import com.chalkmate.feature.board.internal.NoOpPageOpReader
import com.chalkmate.feature.board.internal.computeEquationInsertBounds
import com.chalkmate.feature.board.internal.projectBoardUiState
import com.chalkmate.feature.board.internal.readPageFirstPreviewSafely
import com.chalkmate.feature.board.internal.readPageRevisionSafely
import com.chalkmate.feature.board.internal.resolvePageIdForBoard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Single source of truth for the board screen's pages, active tool, per-tool colours, stylus-only
 * mode, error state, and ADR 0008 two-stack group undo/redo state (`S1-17`, `S2-11`).
 */
@HiltViewModel
@Suppress("LongParameterList", "TooManyFunctions", "LargeClass")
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
    private val setPageTitle: SetPageTitleUseCase? = null,
    private val moveElements: MoveElementsUseCase? = null,
    private val duplicateElements: DuplicateElementsUseCase? = null,
    private val deleteElements: DeleteElementsUseCase? = null,
    private val addShape: AddShapeUseCase? = null,
    private val addText: AddTextUseCase? = null,
    private val updateText: UpdateTextUseCase? = null,
    private val insertImage: InsertImageUseCase? = null,
    private val updateImageAlt: UpdateImageAltUseCase? = null,
    private val resizeElements: ResizeElementsUseCase? = null,
    private val reorderPages: ReorderPagesUseCase? = null,
    private val duplicatePage: DuplicatePageUseCase? = null,
    private val clearPage: ClearPageUseCase? = null,
    private val reorderElements: ReorderElementsUseCase? = null,
    private val importPdfPages: ImportPdfPagesUseCase? = null,
    private val elementClipboard: ElementClipboard? = null,
    private val pasteElements: PasteElementsUseCase? = null,
    private val snapSelectionToShape: SnapSelectionToShapeUseCase? = null,
    private val recognizeStrokesToText: RecognizeStrokesToTextUseCase? = null,
    private val addEquation: AddEquationUseCase? = null,
    private val updateEquation: UpdateEquationUseCase? = null,
    private val rotateSelection: RotateSelectionUseCase? = null,
    private val flipSelection: FlipSelectionUseCase? = null,
    private val pageThumbnailProvider: PageThumbnailProvider? = null,
    private val mathSolver: MathSolver? = null,
    private val insertSolvedSteps: InsertSolvedStepsUseCase? = null,
    private val insertDiagram: InsertClassroomDiagramUseCase? = null,
    private val commitGeometry: CommitGeometryUseCase? = null,
    private val commitGraphPlot: CommitGraphPlotUseCase? = null,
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
        setPageTitle = dependencies.setPageTitle,
        moveElements = dependencies.moveElements,
        duplicateElements = dependencies.duplicateElements,
        deleteElements = dependencies.deleteElements,
        addShape = dependencies.addShape,
        addText = dependencies.addText,
        updateText = dependencies.updateText,
        insertImage = dependencies.insertImage,
        updateImageAlt = dependencies.updateImageAlt,
        resizeElements = dependencies.resizeElements,
        reorderPages = dependencies.reorderPages,
        duplicatePage = dependencies.duplicatePage,
        clearPage = dependencies.clearPage,
        reorderElements = dependencies.reorderElements,
        importPdfPages = dependencies.importPdfPages,
        elementClipboard = dependencies.elementClipboard,
        pasteElements = dependencies.pasteElements,
        snapSelectionToShape = dependencies.snapSelectionToShape,
        recognizeStrokesToText = dependencies.recognizeStrokesToText,
        addEquation = dependencies.addEquation,
        updateEquation = dependencies.updateEquation,
        rotateSelection = dependencies.rotateSelection,
        flipSelection = dependencies.flipSelection,
        pageThumbnailProvider = dependencies.pageThumbnailProvider,
        mathSolver = dependencies.mathSolver,
        insertSolvedSteps = dependencies.insertSolvedSteps,
        insertDiagram = dependencies.insertDiagram,
        commitGeometry = dependencies.commitGeometry,
        commitGraphPlot = dependencies.commitGraphPlot,
    )

    private val ioDispatcher = dispatchers.io
    private val computeDispatcher = dispatchers.default
    private var thumbnailLoadJob: Job? = null
    private val _pageThumbnails = MutableStateFlow<Map<PageId, ByteArray>>(emptyMap())

    /** Transient cache-only PNG previews loaded on demand when the `"Pages"` sheet opens (`PG1`). */
    val pageThumbnails: StateFlow<Map<PageId, ByteArray>> = _pageThumbnails.asStateFlow()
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
    private val lasso = BoardLassoController()
    private val shapeSnap = BoardShapeSnapController()
    private val rotation = BoardRotationController()
    private val handwriting = BoardHandwritingController()
    private val elements = BoardElementsController()
    private val equation = BoardEquationController()
    private val classroomV2 = BoardClassroomV2Controller()
    private val geometry = BoardGeometryController()
    private val stemTools = BoardStemToolsController()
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
        elementClipboard?.let { clipboard ->
            classroomV2.syncClipboardPresence(clipboard.get() != null)
            viewModelScope.launch {
                clipboard.snapshotFlow.collect { clip ->
                    if (classroomV2.syncClipboardPresence(clip != null)) {
                        publishUiState(historySnapshots.value)
                    }
                }
            }
        }
        launchSerialized {
            initialize()
        }
    }

    /** Appends finished wet strokes immediately onto [pageId] reported by the ink surface (`D4`). */
    fun onStrokesFinished(pageId: PageId, strokes: List<Element.Stroke>) {
        if (strokes.isEmpty()) return
        runReadyGroupCommand { boardId, previous ->
            if (previous?.board?.pages?.none { it.id == pageId } != true &&
                addStroke(boardId, pageId, strokes).isNotEmpty()
            ) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Appends one `remove_element` op per distinct erased id on the active page (`E1`, `G1`). */
    fun onEraseHits(elementIds: List<ElementId>) {
        val pageId = _uiState.value.currentPage?.id ?: return
        if (elementIds.isEmpty()) return
        runReadyGroupCommand { boardId, previous ->
            if (previous?.board?.pages?.none { it.id == pageId } != true &&
                eraseStrokes(boardId, pageId, elementIds).isNotEmpty()
            ) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Inserts a new page using [SessionSettings.defaultPageBackground] after the active page (`P2`, `Q3`). */
    fun onAddPage() {
        runReadyGroupCommand { boardId, previous ->
            val afterPageId = selectedPageId ?: previous?.board?.pages?.lastOrNull()?.id ?: return@runReadyGroupCommand
            val createdOp = addPage(boardId, afterPageId, background = currentSettings.defaultPageBackground)
            pendingCreatedPageId = createdOp.pageId
            selectPage(boardId, createdOp.pageId)
            historySnapshots.first { snap -> snap != null && snap.board.pages.any { it.id == createdOp.pageId } }
        }
    }

    /** Changes the active page's paper background via `set_page_background` (`1.3`, ADR 0011). */
    fun onPageBackgroundSelected(background: PageBackground) {
        val useCase = setPageBackground ?: return
        val pageId = selectedPageId ?: return
        runReadyGroupCommand { boardId, previous ->
            val currentPage = previous?.board?.pages?.firstOrNull { it.id == pageId } ?: return@runReadyGroupCommand
            if (currentPage.background != background && useCase(boardId, pageId, background) != null) {
                waitForNextSnapshot(previous)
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
        val plan = BoardSessionHelpers.resolveDeletePagePlan(
            boardId = currentBoardId,
            snapshot = historySnapshots.value,
            selectedPageId = selectedPageId,
            isCorrupt = isCorruptFlow.value,
            isWritingGroup = isWritingGroup,
        ) ?: return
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

    /** Sets or clears [pageId]'s title via `set_page_title` (`1.4`, ADR 0012, `PT2`). */
    fun onSetPageTitle(pageId: PageId, rawTitle: String?) {
        val useCase = setPageTitle ?: return
        runReadyGroupCommand { boardId, previous ->
            lasso.setPageTitleIfChanged(useCase, boardId, pageId, rawTitle, previous) { waitForNextSnapshot(previous) }
        }
    }

    /** Activates Lasso mode without mutating persisted `SessionSettings.selectedTool`. */
    fun onSelectLasso() {
        if (isCorruptFlow.value) return
        elements.exitTools()
        geometry.close()
        if (lasso.activate() || !isCorruptFlow.value) publishUiState(historySnapshots.value)
    }

    /** Activates [kind] shape drawing mode without mutating persisted tool settings (`EL1`). */
    fun onSelectShape(kind: ShapeKind) {
        if (isCorruptFlow.value) return
        lasso.exit()
        geometry.close()
        elements.selectShape(kind)
        publishUiState(historySnapshots.value)
    }

    /** Toggles optional translucent fill for newly drawn shapes (`EL1`). */
    fun onToggleShapeFilled() {
        elements.toggleShapeFilled()
        publishUiState(historySnapshots.value)
    }

    /** Commits a dragged shape on the active page via `add_element` (`EL1`). */
    fun onShapeCreated(kind: ShapeKind, bounds: Bounds) {
        val useCase = addShape ?: return
        val pageId = selectedPageId ?: return
        val strokeColor = _uiState.value.selectedColor
        val fillColor = _uiState.value.activeShapeFillColor
        runReadyGroupCommand { boardId, previous ->
            elements.createShape(useCase, boardId, pageId, kind, bounds, strokeColor, fillColor, previous) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Inserts an offline classroom diagram preset as one undoable op group (`S22-05`). */
    fun onInsertDiagram(kind: ClassroomDiagramKind) {
        val useCase = insertDiagram ?: return
        val pageId = selectedPageId ?: return
        val strokeColor = _uiState.value.selectedColor
        runReadyGroupCommand { boardId, previous ->
            useCase(boardId, pageId, kind, strokeColor)
            waitForNextSnapshot(previous)
        }
    }

    /** Opens the offline Geometry Box overlay on its last active tool or Ruler (`S23-04`). */
    fun onOpenGeometryBox() {
        if (isCorruptFlow.value) return
        lasso.exit()
        elements.exitTools()
        geometry.openDefault()
        publishUiState(historySnapshots.value)
    }

    /** Switches the active drafting tool inside the Geometry Box (`S23-04`). */
    fun onSelectGeometryTool(kind: GeometryToolKind) {
        if (isCorruptFlow.value) return
        geometry.selectTool(kind)
        publishUiState(historySnapshots.value)
    }

    /** Updates ephemeral page-space coordinates/angles from `InkGeometryOverlay` (`S23-04`). */
    fun onGeometryToolboxChange(state: GeometryToolboxState) {
        if (isCorruptFlow.value) return
        geometry.updateState(state)
        publishUiState(historySnapshots.value)
    }

    /** Toggles `5°` snapping across Ruler, Protractor, Perigon, and Compass (`S23-04`). */
    fun onToggleGeometrySnap() {
        geometry.toggleSnap()
        publishUiState(historySnapshots.value)
    }

    /** Sets the quick Compass sweep preset (`90°`, `180°`, or `360°`) (`S23-04`). */
    fun onSetCompassSweep(sweepDegrees: Double) {
        geometry.setCompassSweep(sweepDegrees)
        publishUiState(historySnapshots.value)
    }

    /** Switches the Set Square preset between `45°–45°–90°` and `30°–60°–90°` (`S24-06`). */
    fun onSetSquarePreset(preset: SetSquarePreset) {
        geometry.setPreset(preset)
        publishUiState(historySnapshots.value)
    }

    /** Commits the active drafting tool mark as one undoable op group (`S23-04`). */
    fun onCommitGeometry() {
        val useCase = commitGeometry ?: return
        val pageId = selectedPageId ?: return
        val color = _uiState.value.selectedColor
        runReadyGroupCommand { boardId, previous ->
            if (geometry.commitActive(useCase, boardId, pageId, color)) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Closes the ephemeral Geometry Box overlay without modifying the board (`S23-04`). */
    fun onCloseGeometryToolbox() {
        geometry.close()
        publishUiState(historySnapshots.value)
    }

    /** Opens the offline Function Graph Plotter dialog (`S25-07`). */
    fun onOpenGraphPlotter() {
        if (isCorruptFlow.value) return
        lasso.exit()
        elements.exitTools()
        geometry.close()
        stemTools.openGraphPlotter()
        publishUiState(historySnapshots.value)
    }

    /** Updates ephemeral Function Graph Plotter state (`S25-07`). */
    fun onGraphPlotterStateChange(state: GraphPlotterState) {
        stemTools.updateGraph(state)
        publishUiState(historySnapshots.value)
    }

    /** Stamps the plotted graph as one undoable `GroupId` and closes the plotter (`S25-07`). */
    fun onInsertGraphPlot(state: GraphPlotterState) {
        val useCase = commitGraphPlot ?: return
        val pageId = selectedPageId ?: return
        val axisColor = _uiState.value.penColor
        stemTools.updateGraph(state)
        stemTools.closeGraphPlotter()
        runReadyGroupCommand { boardId, previous ->
            if (useCase(boardId, pageId, state, axisColor).isNotEmpty()) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Hands the active graph expression off to `EquationElementDialog` with zero auto-send (`S25-07`). */
    fun onSolveGraphWithSymPy(expression: String) {
        if (isCorruptFlow.value) return
        stemTools.closeGraphPlotter()
        equation.openCreatorWithPrefill(currentViewport, expression)
        publishUiState(historySnapshots.value)
    }

    /** Closes the Function Graph Plotter without modifying the board (`S25-07`). */
    fun onCloseGraphPlotter() {
        stemTools.closeGraphPlotter()
        publishUiState(historySnapshots.value)
    }

    /** Opens the adaptive offline Scientific Calculator (`S25-07`). */
    fun onOpenCalculator() {
        if (isCorruptFlow.value) return
        stemTools.openCalculator()
        publishUiState(historySnapshots.value)
    }

    /** Updates ephemeral Scientific Calculator state (`S25-07`). */
    fun onCalculatorStateChange(state: CalculatorState) {
        stemTools.updateCalculator(state)
        publishUiState(historySnapshots.value)
    }

    /** Inserts a formatted calculator equation via `addEquation` as one undoable step (`S25-07`). */
    fun onInsertCalculatorResult(equationText: String) {
        val useCase = addEquation ?: return
        val pageId = selectedPageId ?: return
        val color = _uiState.value.penColor
        val bounds = computeEquationInsertBounds(currentViewport)
        stemTools.closeCalculator()
        runReadyGroupCommand { boardId, previous ->
            useCase(boardId, pageId, bounds, equationText, color, DEFAULT_EQUATION_SIZE)
            waitForNextSnapshot(previous)
        }
    }

    /** Closes the offline Scientific Calculator without modifying the board (`S25-07`). */
    fun onCloseCalculator() {
        stemTools.closeCalculator()
        publishUiState(historySnapshots.value)
    }

    /** Activates Text tool mode for tapping the page to add or edit text blocks (`EL2`). */
    fun onSelectTextTool() {
        if (isCorruptFlow.value) return
        lasso.exit()
        geometry.close()
        elements.activateTextTool()
        publishUiState(historySnapshots.value)
    }

    /** Opens the text dialog for an existing [Element.Text] or a new text block at `(x, y)` (`EL2`). */
    fun onPageTap(x: Double, y: Double, tappedElementId: ElementId?) {
        if (!initialized || isCorruptFlow.value) return
        elements.openTextEditorOrCreator(historySnapshots.value, selectedPageId, x, y, tappedElementId)
        publishUiState(historySnapshots.value)
    }

    /** Saves the active create/edit text dialog via `add_element` or `update_element` (`EL2`). */
    fun onSaveText(rawText: String, font: TextFont, color: ColorToken, size: Double) {
        val pageId = selectedPageId ?: return
        runReadyGroupCommand { boardId, previous ->
            elements.saveText(addText, updateText, boardId, pageId, rawText, font, color, size, previous) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Closes the text create/edit dialog without committing an op (`EL2`). */
    fun onDismissTextDialog() {
        elements.dismissTextDialog()
        publishUiState(historySnapshots.value)
    }

    /** Opens the offline Equation create dialog centered on the visible viewport (`EQ1`). */
    fun onInsertEquationClick() {
        if (!initialized || isCorruptFlow.value) return
        elements.clearTransientDialogs()
        equation.openCreator(currentViewport)
        publishUiState(historySnapshots.value)
    }

    /** Saves the active create/edit equation dialog via `add_element` or `update_element` (`EQ1`). */
    fun onSaveEquation(rawLatex: String, color: ColorToken, size: Double) {
        val pageId = selectedPageId ?: return
        runReadyGroupCommand { boardId, previous ->
            equation.saveEquation(addEquation, updateEquation, boardId, pageId, rawLatex, color, size, previous) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Closes the equation create/edit dialog without committing an op (`EQ1`). */
    fun onDismissEquationDialog() {
        equation.dismissDialog()
        publishUiState(historySnapshots.value)
    }

    /** Selects the symbolic operation for the Equation dialog SymPy solver (`S22-04`, ADR 0020). */
    fun onSelectSolverOperation(operation: MathOperation) {
        equation.selectSolverOperation(operation)
        publishUiState(historySnapshots.value)
    }

    /** Clears stale SymPy solver feedback after the user edits the LaTeX field (`S22-04`). */
    fun onSolverInputChanged() {
        val before = equation.solverState
        equation.clearSolverFeedback()
        if (equation.solverState != before) publishUiState(historySnapshots.value)
    }

    /** Solves [rawLatex] deterministically via [MathSolver] without modifying the board (`S22-04`). */
    fun onSolveEquation(rawLatex: String) {
        viewModelScope.launch {
            equation.solve(mathSolver, rawLatex) { publishUiState(historySnapshots.value) }
        }
    }

    /** Inserts the last SymPy result and numbered steps as one undoable op group (`S22-04`). */
    fun onInsertSolvedSteps(color: ColorToken, size: Double) {
        val pageId = selectedPageId ?: return
        runReadyGroupCommand { boardId, previous ->
            equation.insertSolvedSteps(insertSolvedSteps, boardId, pageId, color, size, previous) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Stages normalized PNG bytes returned by Photo Picker and opens the required `alt` dialog (`EL3`). */
    fun onImagePicked(pngBytes: ByteArray, pixelWidth: Int, pixelHeight: Int) {
        if (!initialized || isCorruptFlow.value) return
        elements.stagePickedImage(pngBytes, pixelWidth, pixelHeight)
        publishUiState(historySnapshots.value)
    }

    /** Commits either a newly picked image or an updated `alt` description for an existing image (`EL3`). */
    fun onConfirmImageAlt(rawAlt: String) {
        val pageId = selectedPageId ?: return
        runReadyGroupCommand { boardId, previous ->
            elements.confirmImageAlt(
                insertImage = insertImage,
                updateImageAlt = updateImageAlt,
                boardId = boardId,
                pageId = pageId,
                rawAlt = rawAlt,
                snapshot = previous,
                onCorrupt = ::markCorrupt,
                awaitNext = { waitForNextSnapshot(previous) },
            )
        }
    }

    /** Closes the image `alt` dialog without inserting or modifying an image (`EL3`). */
    fun onDismissImageAltDialog() {
        elements.dismissImageAltDialog()
        publishUiState(historySnapshots.value)
    }

    /** Opens the matching editor dialog when a single `Text`, `Equation`, or `Image` element is selected. */
    fun onEditSelectedElement() {
        if (!initialized || isCorruptFlow.value) return
        val singleId = lasso.selectedElementIds.singleOrNull()
        val single = singleId?.let { id ->
            historySnapshots.value?.board?.pages?.firstOrNull { it.id == selectedPageId }
                ?.elements?.firstOrNull { it.id == id }
        }
        if (single is Element.Equation) {
            elements.clearTransientDialogs()
            equation.openEditor(single.id)
            publishUiState(historySnapshots.value)
        } else if (
            elements.openSelectedElementEditor(historySnapshots.value, selectedPageId, lasso.selectedElementIds)
        ) {
            equation.dismissDialog()
            publishUiState(historySnapshots.value)
        }
    }

    /** Commits a corner-handle resize batch across selected elements as one undoable step (`LS6`). */
    fun onResizeSelectionCommit(elementIds: List<ElementId>, fromBounds: Bounds, toBounds: Bounds) {
        val useCase = resizeElements?.takeIf { elementIds.isNotEmpty() } ?: return
        val pageId = selectedPageId ?: return
        runReadyGroupCommand { boardId, previous ->
            elements.resizeSelection(useCase, boardId, pageId, elementIds, fromBounds, toBounds, previous) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Reorders [pageId] by [delta] (`-1` up, `+1` down) while keeping the active page selected (`RO2`). */
    fun onReorderPage(pageId: PageId, delta: Int) {
        val useCase = reorderPages ?: return
        runReadyGroupCommand { boardId, previous ->
            elements.reorderPage(useCase, boardId, pageId, delta, previous) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Duplicates the active page right after it and switches to the copy (`PP1`). */
    fun onDuplicatePage() {
        val useCase = duplicatePage ?: return
        val pageId = selectedPageId ?: return
        runReadyGroupCommand { boardId, previous ->
            val ops = useCase(boardId, pageId)
            val createdPageId = (ops.firstOrNull() as? CanvasOp.CreatePage)?.pageId ?: return@runReadyGroupCommand
            pendingCreatedPageId = createdPageId
            selectPage(boardId, createdPageId)
            historySnapshots.first { snap ->
                snap != null && snap !== previous && snap.board.pages.any { it.id == createdPageId }
            }
        }
    }

    /** Clears every element on the active page top-down in one undoable group (`PP2`). */
    fun onClearPage() {
        val useCase = clearPage ?: return
        val pageId = selectedPageId ?: return
        runReadyGroupCommand { boardId, previous ->
            val ops = useCase(boardId, pageId)
            if (ops.isNotEmpty()) {
                lasso.clearSelection()
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Brings selected elements to the front preserving relative order (`ZO2`). */
    fun onBringSelectionToFront() = reorderSelectedElements(toFront = true)

    /** Sends selected elements to the back preserving relative order (`ZO2`). */
    fun onSendSelectionToBack() = reorderSelectedElements(toFront = false)

    /** Copies selected elements into the session [ElementClipboard] (`CP1`). */
    fun onCopySelection() {
        val clipboard = elementClipboard
        val boardId = currentBoardId
        val pageId = selectedPageId
        val eligible = clipboard != null && boardId != null && pageId != null &&
            initialized && !isCorruptFlow.value && lasso.selectedElementIds.isNotEmpty()
        if (eligible &&
            classroomV2.copySelection(clipboard, boardId, pageId, lasso.selectedElementIds, historySnapshots.value)
        ) {
            publishUiState(historySnapshots.value)
        }
    }

    /** Pastes copied elements from [ElementClipboard] onto the active page as one undoable batch (`CP1`). */
    fun onPasteClipboard() {
        val useCase = pasteElements ?: return
        val pageId = selectedPageId ?: return
        if (!isWritingGroup) {
            runReadyGroupCommand { boardId, previous ->
                classroomV2.pasteClipboard(
                    useCase = useCase,
                    boardId = boardId,
                    pageId = pageId,
                    snapshot = previous,
                    awaitNext = { awaitNextSnapshot(previous) },
                    selectPasted = { ids, nextSnap, targetPage ->
                        lasso.selectCopiesInSnapshot(ids, nextSnap, targetPage)
                    },
                )
            }
        }
    }

    /** Imports up to 20 pages from a picked `content://` PDF document URI (`PI1`). */
    fun onPdfPicked(uri: String) {
        val useCase = importPdfPages ?: return
        val afterPageId = selectedPageId
        runReadyGroupCommand { boardId, previous ->
            classroomV2.importPdf(
                useCase = useCase,
                boardId = boardId,
                afterPageId = afterPageId,
                uri = uri,
                onStateChanged = { publishUiState(historySnapshots.value) },
                onCorrupt = ::markCorrupt,
                onImportedPageReady = { firstPageId ->
                    pendingCreatedPageId = firstPageId
                    selectPage(boardId, firstPageId)
                    historySnapshots.first { snap ->
                        snap != null && snap !== previous && snap.board.pages.any { it.id == firstPageId }
                    }
                },
            )
        }
    }

    /** Clears the one-shot PDF import status announcement after accessibility announces it (`PI1`). */
    fun onPdfImportFeedbackShown() {
        if (classroomV2.clearPdfImportFeedback()) publishUiState(historySnapshots.value)
    }

    /** Clears the one-shot clipboard status announcement after accessibility announces it (`CP1`). */
    fun onClipboardFeedbackShown() {
        if (classroomV2.clearClipboardFeedback()) publishUiState(historySnapshots.value)
    }

    /** Snaps the single selected stroke into a canonical shape in one undoable group (`IS1`). */
    fun onSnapSelectionToShape() {
        val useCase = snapSelectionToShape
        val strokeId = _uiState.value.singleSelectedStrokeId
        val pageId = selectedPageId
        if (!isWritingGroup && useCase != null && strokeId != null) {
            if (pageId != null) {
                runReadyGroupCommand { boardId, previous ->
                    shapeSnap.snapSelectedStroke(
                        useCase,
                        boardId,
                        pageId,
                        strokeId,
                        previous,
                        ::markCorrupt,
                        awaitNext = { awaitNextSnapshot(previous) },
                        onSnapped = { id, snap, targetPage ->
                            lasso.selectCopiesInSnapshot(listOf(id), snap, targetPage)
                        },
                    )
                }
            }
        }
    }

    /** Clears the one-shot Ink-to-Shape announcement after accessibility announces it (`IS1`). */
    fun onShapeSnapFeedbackShown() {
        if (shapeSnap.clearFeedback()) publishUiState(historySnapshots.value)
    }

    /** Rotates the single selected element by [deltaDegrees] clockwise in one undoable step (`RT1`). */
    fun onRotateSelection(deltaDegrees: Double) {
        val useCase = rotateSelection
        val elementId = _uiState.value.singleSelectedElementId
        val pageId = selectedPageId
        if (!isWritingGroup && useCase != null && elementId != null) {
            if (pageId != null) {
                runReadyGroupCommand { boardId, previous ->
                    rotation.rotateSelectedElement(
                        useCase,
                        boardId,
                        pageId,
                        elementId,
                        deltaDegrees,
                        previous,
                        ::markCorrupt,
                        awaitNext = { awaitNextSnapshot(previous) },
                        onRotated = { id, snap, targetPage ->
                            lasso.selectCopiesInSnapshot(listOf(id), snap, targetPage)
                        },
                    )
                }
            }
        }
    }

    /** Resets the single selected element's rotation to `0°` (`RT1`). */
    fun onResetSelectionRotation() {
        val useCase = rotateSelection
        val elementId = _uiState.value.singleSelectedElementId
        val pageId = selectedPageId
        if (!isWritingGroup && useCase != null && elementId != null) {
            if (pageId != null) {
                runReadyGroupCommand { boardId, previous ->
                    rotation.resetSelectedElement(
                        useCase,
                        boardId,
                        pageId,
                        elementId,
                        previous,
                        ::markCorrupt,
                        awaitNext = { awaitNextSnapshot(previous) },
                        onRotated = { id, snap, targetPage ->
                            lasso.selectCopiesInSnapshot(listOf(id), snap, targetPage)
                        },
                    )
                }
            }
        }
    }

    /** Clears the one-shot rotation announcement after accessibility announces it (`RT1`). */
    fun onRotationFeedbackShown() {
        if (rotation.clearFeedback()) publishUiState(historySnapshots.value)
    }

    /** Flips the current lasso selection across [axis] in one undoable step (`S24-07`). */
    fun onFlipSelection(axis: FlipAxis) {
        val useCase = flipSelection
        val elementIds = _uiState.value.selectedElementIds.toSet()
        val pageId = selectedPageId
        val eligible = !isWritingGroup && useCase != null && elementIds.isNotEmpty()
        if (eligible && pageId != null) {
            runReadyGroupCommand { boardId, previous ->
                if (previous?.board?.pages?.none { it.id == pageId } == true) return@runReadyGroupCommand
                val ops = useCase(boardId, pageId, elementIds, axis)
                if (ops.isNotEmpty()) {
                    val snap = awaitNextSnapshot(previous)
                    lasso.selectCopiesInSnapshot(ops.map { it.elementId }, snap, pageId)
                }
            }
        }
    }

    /** Converts the pure-stroke lasso selection into one editable text element (`HR2`). */
    fun onConvertSelectionToText() {
        val useCase = recognizeStrokesToText
        val strokeIds = _uiState.value.selectedPureStrokeIds.toSet()
        val pageId = selectedPageId
        if (!isWritingGroup && useCase != null && strokeIds.isNotEmpty()) {
            if (pageId != null) {
                runReadyGroupCommand { boardId, previous ->
                    handwriting.convertSelectionToText(
                        useCase = useCase,
                        boardId = boardId,
                        pageId = pageId,
                        strokeIds = strokeIds,
                        snapshot = previous,
                        onStateChanged = { publishUiState(historySnapshots.value) },
                        onCorrupt = ::markCorrupt,
                        awaitNext = { awaitNextSnapshot(previous) },
                        onConverted = { id, snap, targetPage ->
                            lasso.selectCopiesInSnapshot(listOf(id), snap, targetPage)
                        },
                    )
                }
            }
        }
    }

    /** Clears the one-shot Handwriting-to-Text announcement after it is shown or dismissed (`HR2`). */
    fun onHandwritingFeedbackShown() {
        if (handwriting.clearFeedback()) publishUiState(historySnapshots.value)
    }

    private fun reorderSelectedElements(toFront: Boolean) {
        val useCase = reorderElements
        val pageId = selectedPageId
        val targetIds = lasso.selectedElementIds.toSet()
        if (useCase != null && pageId != null && targetIds.isNotEmpty()) {
            runReadyGroupCommand { boardId, previous ->
                val result = if (toFront) {
                    useCase.bringToFront(boardId, pageId, targetIds)
                } else {
                    useCase.sendToBack(boardId, pageId, targetIds)
                }
                if (result != null) waitForNextSnapshot(previous)
            }
        }
    }

    /** Updates the persisted pen width preset without altering existing strokes (`PP3`). */
    fun onSelectPenWidthPreset(preset: PenWidthPreset) {
        updateToolSettings { settings -> settings.withPenWidthPreset(preset) }
    }

    /** Updates the persisted highlighter width preset without altering existing strokes (`PP3`). */
    fun onSelectHighlighterWidthPreset(preset: HighlighterWidthPreset) {
        updateToolSettings { settings -> settings.withHighlighterWidthPreset(preset) }
    }

    /** Replaces the active lasso selection with distinct element IDs currently on the active page. */
    fun onSelectionChanged(elementIds: List<ElementId>) {
        if (initialized && !isCorruptFlow.value &&
            lasso.updateSelection(elementIds, historySnapshots.value, selectedPageId)
        ) {
            publishUiState(historySnapshots.value)
        }
    }

    /** Clears the current lasso selection without leaving Lasso mode. */
    fun onClearSelection() {
        if (lasso.clearSelection()) publishUiState(historySnapshots.value)
    }

    /** Commits a dragged lasso selection translation as one undoable batch (`LS2`, `LS4`). */
    fun onMoveSelectionCommit(elementIds: List<ElementId>, dx: Double, dy: Double) {
        val useCase = moveElements?.takeIf { elementIds.isNotEmpty() } ?: return
        val pageId = selectedPageId ?: return
        runReadyGroupCommand { boardId, previous ->
            lasso.moveSelection(useCase, boardId, pageId, elementIds, dx, dy, previous) {
                waitForNextSnapshot(previous)
            }
        }
    }

    /** Duplicates the selected strokes and moves selection onto the newly created copies (`LS3`, `LS4`). */
    fun onDuplicateSelection() {
        val useCase = duplicateElements
        val targetIds = lasso.selectedElementIds
        val pageId = selectedPageId
        if (!isWritingGroup) {
            if (useCase != null && targetIds.isNotEmpty() && pageId != null) {
                runReadyGroupCommand { boardId, previous ->
                    lasso.duplicateSelection(useCase, boardId, pageId, targetIds, previous, ::markCorrupt) {
                        awaitNextSnapshot(previous)
                    }
                }
            }
        }
    }

    /** Deletes the selected elements in one undoable batch and clears selection (`LS3`, `LS4`). */
    fun onDeleteSelection() {
        val useCase = deleteElements
        val targetIds = lasso.selectedElementIds
        val pageId = selectedPageId
        if (!isWritingGroup) {
            if (useCase != null && targetIds.isNotEmpty() && pageId != null) {
                runReadyGroupCommand { boardId, previous ->
                    lasso.deleteSelection(useCase, boardId, pageId, targetIds, previous) {
                        waitForNextSnapshot(previous)
                    }
                }
            }
        }
    }

    private fun runReadyGroupCommand(block: suspend (BoardId, UndoRedoHistory.Snapshot?) -> Unit) {
        if (!initialized || isCorruptFlow.value) return
        launchCommand {
            val boardId = currentBoardId?.takeIf { initialized && !isCorruptFlow.value } ?: return@launchCommand
            val previous = historySnapshots.value
            runGroupWrite { block(boardId, previous) }
        }
    }

    /** Switches the active [DrawingTool], keeping each inking tool's remembered colour (`C4`). */
    fun onSelectTool(tool: DrawingTool) {
        lasso.exit()
        elements.exitTools()
        updateToolSettings { settings -> settings.withSelectedTool(tool) }
    }

    /** Selects the active palette's inking tool together with [color] (`C4`, palette rule). */
    fun onSelectColor(color: ColorToken) {
        lasso.exit()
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

    /** Loads cached per-page PNG thumbnails on `io` when the `"Pages"` sheet opens (`PG1`). */
    @Suppress("TooGenericExceptionCaught") // Cache lookup failures must degrade to paper placeholders.
    fun onLoadPageThumbnails() {
        val provider = pageThumbnailProvider
        val boardId = currentBoardId
        if (provider == null || boardId == null) return
        val pageIds = _uiState.value.pages.map { it.id }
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
                if (currentBoardId == boardId) {
                    _pageThumbnails.value = loaded
                }
            }
        }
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
        lasso.clearSelection()
        BoardSavedState.writeViewport(savedStateHandle, next)
        publishUiState(historySnapshots.value)
    }

    private suspend fun applyHistoryStep(
        snapshot: UndoRedoHistory.Snapshot,
        targetGroup: UndoRedoHistory.PendingGroup,
        mutate: suspend (BoardId) -> List<CanvasOp>,
    ) {
        val boardId = currentBoardId ?: return
        BoardSessionHelpers.runHistoryStepTransition(
            boardId = boardId,
            snapshot = snapshot,
            targetGroup = targetGroup,
            selectedPageId = selectedPageId,
            onSelectPage = { pageId -> selectPage(boardId, pageId) },
            onPendingCreatedPage = { pageId -> pendingCreatedPageId = pageId },
            runWrite = ::runGroupWrite,
            mutate = mutate,
            awaitPageVisible = { pageId ->
                historySnapshots.first { s -> s != null && s !== snapshot && s.board.pages.any { it.id == pageId } }
            },
            awaitNext = { waitForNextSnapshot(snapshot) },
        )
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
        val persisted = BoardSessionHelpers.readSettingsSafely(sessionSettingsRepository) ?: SessionSettings()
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

        val openedBoard = BoardSessionHelpers.openBoardOrNull(
            open = { openOrCreateBoard(targetBoardId) },
            onCorrupt = { markCorrupt(targetBoardId) },
        ) ?: return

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
            BoardSessionHelpers.collectExternalSettings(
                repository = sessionSettingsRepository,
                getCurrent = { currentSettings },
                onUpdated = { updated, stylusChanged ->
                    currentSettings = updated
                    if (stylusChanged) BoardSavedState.writeAll(savedStateHandle, currentSettings)
                    publishUiState(historySnapshots.value)
                },
            )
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
        } else if (BoardSessionHelpers.shouldFallbackFromStalePage(snapshot, selectedPageId, pendingCreatedPageId)) {
            val fallbackId = pendingDeleteTargetPageId
                ?.takeIf { target -> snapshot.board.pages.any { it.id == target } }
                ?: snapshot.board.pages.first().id
            selectedPageId = fallbackId
            currentSettings = currentSettings.withLastLocation(snapshot.board.id, fallbackId)
            BoardSavedState.writeAll(savedStateHandle, currentSettings)
        }
        val activePageId = selectedPageId?.takeIf { id -> snapshot.board.pages.any { it.id == id } }
        lasso.clearIfAnyMissing(snapshot, activePageId)
        elements.pruneMissingEditingTargets(snapshot, activePageId)
        equation.pruneMissingTarget(snapshot, activePageId)
        currentPageRevision =
            activePageId?.let { readPageRevisionSafely(pageRevisionReader, snapshot.board.id, it)?.lastSeq }
        publishUiState(snapshot)
    }

    private fun stepPage(delta: Int) {
        val boardId = currentBoardId ?: return
        val nextPageId = BoardSessionHelpers.resolveSteppedPageId(historySnapshots.value, selectedPageId, delta)
            ?: return
        selectPage(boardId, nextPageId)
    }

    private fun selectPage(boardId: BoardId, pageId: PageId) {
        val pageChanged = selectedPageId != null && selectedPageId != pageId
        selectedPageId = pageId
        currentPageRevision = null
        showPageJumpAnnouncement = false
        if (pageChanged) {
            lasso.clearSelection()
            elements.clearTransientDialogs()
            equation.dismissDialog()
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
        thumbnailLoadJob?.cancel()
        _pageThumbnails.value = emptyMap()
        lasso.exit()
        elements.exitTools()
        equation.dismissDialog()
        geometry.close()
        stemTools.closeAll()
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
            isLassoActive = lasso.isLassoActive,
            selectedElementIds = lasso.selectedElementIds,
            activeShapeKind = elements.activeShapeKind,
            shapeFilled = elements.shapeFilled,
            isTextToolActive = elements.isTextToolActive,
            pendingTextInsertBounds = elements.pendingTextInsertBounds,
            editingTextElementId = elements.editingTextElementId,
            pendingEquationInsertBounds = equation.pendingInsertBounds,
            pendingEquationInitialLatex = equation.pendingInitialLatex,
            editingEquationElementId = equation.editingElementId,
            editingImageAltElementId = elements.editingImageAltElementId,
            hasPendingImageInsert = elements.hasPendingImageInsert,
            isImportingPdf = classroomV2.isImportingPdf,
            hasClipboardItems = classroomV2.hasClipboardItems,
            pdfImportFeedback = classroomV2.pdfImportFeedback,
            clipboardFeedback = classroomV2.clipboardFeedback,
            shapeSnapFeedback = shapeSnap.feedback,
            isCheckingHandwritingModel = handwriting.isCheckingModel,
            handwritingFeedback = handwriting.feedback,
            rotationFeedback = rotation.feedback,
            equationSolver = equation.solverState,
            geometryToolbox = geometry.state,
            isGraphPlotterOpen = stemTools.isGraphPlotterOpen,
            graphPlotter = stemTools.graphPlotter,
            isCalculatorOpen = stemTools.isCalculatorOpen,
            calculator = stemTools.calculator,
        )
    }

    private suspend fun awaitNextSnapshot(previousSnapshot: UndoRedoHistory.Snapshot?): UndoRedoHistory.Snapshot =
        historySnapshots.filterNotNull().first { it !== previousSnapshot }

    private suspend fun waitForNextSnapshot(previousSnapshot: UndoRedoHistory.Snapshot?) {
        historySnapshots.first { it != null && it !== previousSnapshot }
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

    private suspend fun persistLatestSettings() {
        settingsWriteMutex.withLock {
            BoardSessionHelpers.persistBoardSettingsSafely(sessionSettingsRepository, currentSettings)
        }
    }
}

private object NoOpPageRevisionReader : PageRevisionReader {
    override suspend fun getPageRevision(boardId: BoardId, pageId: PageId): PageRevision? = null
}
