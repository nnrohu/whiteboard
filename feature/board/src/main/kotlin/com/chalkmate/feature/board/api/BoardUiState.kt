package com.chalkmate.feature.board.api

import androidx.compose.runtime.Immutable
import com.chalkmate.core.designsystem.ChalkmateStrokeTokens
import com.chalkmate.core.domain.api.CalculatorState
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.GeometryToolKind
import com.chalkmate.core.domain.api.GeometryToolboxState
import com.chalkmate.core.domain.api.GraphPlotterState
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SetSquarePreset
import com.chalkmate.core.domain.api.canFlipSelection
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ElementRotation
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.Viewport

/** Callbacks driving the ephemeral offline Geometry Box tray and overlay (`S23-04`). */
data class BoardGeometryActions(
    val onOpenGeometryBox: () -> Unit = {},
    val onSelectTool: (GeometryToolKind) -> Unit = {},
    val onStateChange: (GeometryToolboxState) -> Unit = {},
    val onToggleSnap: () -> Unit = {},
    val onSetCompassSweep: (Double) -> Unit = {},
    val onSetSquarePreset: (SetSquarePreset) -> Unit = {},
    val onCommit: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** Callbacks driving the ephemeral Graph Plotter and Scientific Calculator (`S25-07`). */
data class BoardStemToolsActions(
    val onOpenGraphPlotter: () -> Unit = {},
    val onGraphStateChange: (GraphPlotterState) -> Unit = {},
    val onInsertGraph: (GraphPlotterState) -> Unit = {},
    val onSolveGraphWithSymPy: (String) -> Unit = {},
    val onCloseGraphPlotter: () -> Unit = {},
    val onOpenCalculator: () -> Unit = {},
    val onCalculatorStateChange: (CalculatorState) -> Unit = {},
    val onInsertCalculatorResult: (String) -> Unit = {},
    val onCloseCalculator: () -> Unit = {},
)

/** Polite announcement state for PDF import (`PI1`). */
@Immutable
sealed interface PdfImportFeedback {
    /** Completed import of [importedCount] pages out of [totalSourcePages]. */
    data class Imported(val importedCount: Int, val totalSourcePages: Int, val truncated: Boolean) : PdfImportFeedback

    /** Failed to read, decode, or save the selected PDF. */
    data object Failed : PdfImportFeedback
}

/** Polite announcement state for copy/paste across pages (`CP1`). */
@Immutable
sealed interface ClipboardFeedback {
    /** Copied [count] elements into the session clipboard. */
    data class Copied(val count: Int) : ClipboardFeedback

    /** Pasted [count] elements onto the active page. */
    data class Pasted(val count: Int) : ClipboardFeedback
}

/** Polite announcement state for single-stroke Ink-to-Shape snapping (`IS1`). */
@Immutable
sealed interface ShapeSnapFeedback {
    /** Replaced the selected stroke with a recognized [shapeKind]. */
    data class Snapped(val shapeKind: ShapeKind) : ShapeSnapFeedback

    /** The selected stroke could not be confidently recognized as a supported shape. */
    data object Unrecognized : ShapeSnapFeedback
}

/** Polite announcement state for on-device Handwriting-to-Text conversion (`HR2`). */
@Immutable
sealed interface HandwritingFeedback {
    /** Replaced the selected strokes atomically with an editable text element. */
    data object Converted : HandwritingFeedback

    /** The active [language] pack must be downloaded in Settings before converting. */
    data class ModelNotDownloaded(val language: HandwritingLanguage) : HandwritingFeedback

    /** Recognition produced no text or failed; selected strokes remain untouched. */
    data object Unrecognized : HandwritingFeedback
}

/** Polite announcement state for single-element rotation (`RT1`). */
@Immutable
sealed interface RotationFeedback {
    /** Rotated the selected element to [angleDegrees] (`(-180, 180]`). */
    data class Rotated(val angleDegrees: Int) : RotationFeedback

    /** Reset the selected element's rotation back to `0°`. */
    data object Reset : RotationFeedback
}

/**
 * Immutable UI state exposed by [BoardViewModel] for the board screen (`S1-17`, `S2-11`, `S3-10`).
 */
@Immutable
data class BoardUiState(
    val boardId: BoardId? = null,
    val pages: List<Page> = emptyList(),
    val currentPage: Page? = null,
    val currentPageIndex: Int = -1,
    val selectedTool: DrawingTool = DrawingTool.PEN,
    val lastInkingTool: DrawingTool = DrawingTool.PEN,
    val penColor: ColorToken = SessionSettings.DEFAULT_PEN_COLOR,
    val highlighterColor: ColorToken = SessionSettings.DEFAULT_HIGHLIGHTER_COLOR,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isReady: Boolean = false,
    val canDeletePage: Boolean = false,
    val isWritingGroup: Boolean = false,
    val stylusOnly: Boolean = false,
    val showStylusOnlyHint: Boolean = false,
    val deletedPageNumber: Int? = null,
    val isCorrupt: Boolean = false,
    val pendingPageId: PageId? = null,
    val pageRevision: Long? = null,
    val strokesLoaded: Boolean = isReady,
    val viewport: Viewport = Viewport.FIT,
    val defaultPageBackground: PageBackground = PageBackground.PLAIN,
    val showPageJumpAnnouncement: Boolean = false,
    val isLassoActive: Boolean = false,
    val selectedElementIds: List<ElementId> = emptyList(),
    val activeShapeKind: ShapeKind? = null,
    val shapeFilled: Boolean = false,
    val isTextToolActive: Boolean = false,
    val pendingTextInsertBounds: Bounds? = null,
    val editingTextElementId: ElementId? = null,
    val pendingEquationInsertBounds: Bounds? = null,
    val pendingEquationInitialLatex: String = "",
    val editingEquationElementId: ElementId? = null,
    val editingImageAltElementId: ElementId? = null,
    val hasPendingImageInsert: Boolean = false,
    val penWidthPreset: PenWidthPreset = PenWidthPreset.MEDIUM,
    val highlighterWidthPreset: HighlighterWidthPreset = HighlighterWidthPreset.MEDIUM,
    val isImportingPdf: Boolean = false,
    val hasClipboardItems: Boolean = false,
    val pdfImportFeedback: PdfImportFeedback? = null,
    val clipboardFeedback: ClipboardFeedback? = null,
    val shapeSnapFeedback: ShapeSnapFeedback? = null,
    val isCheckingHandwritingModel: Boolean = false,
    val handwritingFeedback: HandwritingFeedback? = null,
    val rotationFeedback: RotationFeedback? = null,
    val aiAuthoredElementIds: Set<ElementId> = emptySet(),
    val equationSolver: EquationSolverUiState = EquationSolverUiState(),
    val geometryToolbox: GeometryToolboxState = GeometryToolboxState(),
    val isGraphPlotterOpen: Boolean = false,
    val graphPlotter: GraphPlotterState = GraphPlotterState(),
    val isCalculatorOpen: Boolean = false,
    val calculator: CalculatorState = CalculatorState(),
) {
    init {
        require(lastInkingTool != DrawingTool.ERASER) {
            "lastInkingTool must be PEN or HIGHLIGHTER, got $lastInkingTool"
        }
    }

    /** 1-based current page number for 'Page n of m' labels, or 0 before the board loads. */
    val pageNumber: Int
        get() = if (currentPageIndex >= 0) currentPageIndex + 1 else 0

    /** Total number of pages on the active board. */
    val pageCount: Int
        get() = pages.size

    /** Number of elements on [currentPage] for accessibility announcements ('Page n of m, k items'). */
    val itemCount: Int
        get() = currentPage?.elements?.size ?: 0

    /** Dry strokes on [currentPage] in z-order. */
    val currentStrokes: List<Element.Stroke>
        get() = currentPage?.elements?.filterIsInstance<Element.Stroke>().orEmpty()

    /** All elements on [currentPage] in stacking order (`EL1`–`EL3`). */
    val currentElements: List<Element>
        get() = currentPage?.elements.orEmpty()

    /** Elements on [currentPage] attributed to `Author.Ai` via the op log (`ADR 0018`). */
    val currentPageAiElements: List<Element>
        get() = if (aiAuthoredElementIds.isEmpty()) {
            emptyList()
        } else {
            currentElements.filter { it.id in aiAuthoredElementIds }
        }

    /** Fill colour token when shape fill is enabled (`EL1`). */
    val activeShapeFillColor: ColorToken?
        get() = if (shapeFilled) selectedColor else null

    /** Single selected editable `Text`, `Equation`, or `Image` element, or `null` otherwise (`EL2`, `EQ1`, `EL3`). */
    val singleSelectedEditableElement: Element?
        get() {
            val singleId = selectedElementIds.singleOrNull() ?: return null
            return currentPage?.elements?.firstOrNull {
                it.id == singleId && (it is Element.Text || it is Element.Equation || it is Element.Image)
            }
        }

    /** Whether the contextual selection bar shows an enabled `Edit` action. */
    val canEditSelectedElement: Boolean
        get() = singleSelectedEditableElement != null && isReady && !isWritingGroup && !isCorrupt

    /** Single selected [Element.Stroke] ID eligible for `Snap to shape`, or `null` otherwise (`IS1`). */
    val singleSelectedStrokeId: ElementId?
        get() {
            val singleId = selectedElementIds.singleOrNull() ?: return null
            return currentPage?.elements?.firstOrNull { it.id == singleId && it is Element.Stroke }?.id
        }

    /** Whether the contextual selection bar shows an enabled `Snap to shape` action (`IS1`). */
    val canSnapSelectedStroke: Boolean
        get() = singleSelectedStrokeId != null && isReady && !isWritingGroup && !isCorrupt

    /** Single selected element on [currentPage], or `null` when zero or multiple elements are selected (`RT1`). */
    val singleSelectedElement: Element?
        get() {
            val singleId = selectedElementIds.singleOrNull() ?: return null
            return currentPage?.elements?.firstOrNull { it.id == singleId }
        }

    /** ID of the single selected element eligible for rotation, or `null` otherwise (`RT1`). */
    val singleSelectedElementId: ElementId?
        get() = singleSelectedElement?.id

    /** Stored rotation in degrees of the single selected element, or `null` when unset (`RT1`). */
    val singleSelectedElementRotation: Double?
        get() = singleSelectedElement?.rotation

    /** Whether the contextual selection bar enables element rotation controls (`RT1`). */
    val canRotateSelectedElement: Boolean
        get() = singleSelectedElementId != null && isReady && !isWritingGroup && !isCorrupt

    /** Whether the single selected element currently has a non-zero rotation that can be reset (`RT1`). */
    val canResetSelectedElementRotation: Boolean
        get() = canRotateSelectedElement && !ElementRotation.isZero(singleSelectedElementRotation)

    /** Whether the current lasso selection supports horizontal or vertical flipping (`S24-07`). */
    val canFlipSelectedElements: Boolean
        get() {
            val writable = isReady && !isWritingGroup && !isCorrupt
            if (!writable || selectedElementIds.isEmpty()) return false
            val byId = currentPage?.elements?.associateBy { it.id } ?: return false
            return canFlipSelection(selectedElementIds.mapNotNull { byId[it] })
        }

    /** Selected IDs when at least one element is selected and all of them are [Element.Stroke] (`HR2`). */
    val selectedPureStrokeIds: List<ElementId>
        get() {
            if (selectedElementIds.isEmpty()) return emptyList()
            val byId = currentPage?.elements?.associateBy { it.id } ?: return emptyList()
            return if (selectedElementIds.all { id -> byId[id] is Element.Stroke }) selectedElementIds else emptyList()
        }

    /** Whether the contextual selection bar shows an enabled `Convert to text` action (`HR2`). */
    val canConvertSelectedStrokesToText: Boolean
        get() = selectedPureStrokeIds.isNotEmpty() && isReady && !isWritingGroup && !isCorrupt

    /** Active [Element.Text] being edited by the text dialog, or `null` when creating or closed. */
    val editingTextElement: Element.Text?
        get() = editingTextElementId?.let { id ->
            currentPage?.elements?.firstOrNull { it.id == id } as? Element.Text
        }

    /** Active [Element.Equation] being edited by the equation dialog, or `null` when creating or closed. */
    val editingEquationElement: Element.Equation?
        get() = editingEquationElementId?.let { id ->
            currentPage?.elements?.firstOrNull { it.id == id } as? Element.Equation
        }

    /** Active [Element.Image] whose `alt` text is being edited, or `null` when inserting or closed. */
    val editingImageElement: Element.Image?
        get() = editingImageAltElementId?.let { id ->
            currentPage?.elements?.firstOrNull { it.id == id } as? Element.Image
        }

    /** Whether page reordering (`Move up` / `Move down`) is enabled (`RO2`). */
    val canReorderPages: Boolean
        get() = isReady && !isCorrupt && !isWritingGroup && pages.size >= 2

    /** Whether duplicating the active page is enabled (`PP1`). */
    val canDuplicatePage: Boolean
        get() = isReady && !isCorrupt && !isWritingGroup && currentPage != null

    /** Whether clearing all elements on the active page is enabled (`PP2`). */
    val canClearPage: Boolean
        get() = isReady && !isCorrupt && !isWritingGroup && itemCount > 0

    /** Whether z-order buttons (`Bring to front` / `Send to back`) should show on the lasso bar (`ZO2`). */
    val canReorderSelectedElements: Boolean
        get() = isReady && !isCorrupt && !isWritingGroup && selectedElementIds.isNotEmpty() && itemCount >= 2

    /** Whether importing a PDF from the Pages sheet is enabled (`PI1`). */
    val canImportPdf: Boolean
        get() = isReady && !isCorrupt && !isWritingGroup && !isImportingPdf

    /** Whether pasting copied items onto the active page is enabled (`CP1`). */
    val canPaste: Boolean
        get() = hasClipboardItems && isReady && !isCorrupt && !isWritingGroup && currentPage != null

    /** Active page id, falling back to [pendingPageId] while the op log is still loading (`F5`). */
    val activePageId: PageId?
        get() = currentPage?.id ?: pendingPageId

    /** Active paper background for [currentPage], defaulting to [PageBackground.PLAIN]. */
    val currentPageBackground: PageBackground
        get() = currentPage?.background ?: PageBackground.PLAIN

    /** Whether changing the current page's background is enabled. */
    val canChangeBackground: Boolean
        get() = isReady && !isCorrupt && currentPage != null

    /** Whether opening the direct page-jump sheet is enabled. */
    val canJumpToPage: Boolean
        get() = isReady && !isCorrupt && pages.isNotEmpty()

    /** Whether editing page titles in the page-jump sheet is enabled. */
    val canEditPageTitle: Boolean
        get() = isReady && !isCorrupt && pages.isNotEmpty()

    /** Number of currently selected lasso elements on [currentPage]. */
    val selectedElementCount: Int
        get() = selectedElementIds.size

    /** Whether the floating contextual lasso selection bar should be shown. */
    val hasSelection: Boolean
        get() = selectedElementIds.isNotEmpty() && currentPage != null && !isCorrupt

    /** Whether moving to the previous page is enabled. */
    val canGoPrevious: Boolean
        get() = isReady && !isCorrupt && currentPageIndex > 0

    /** Whether moving to the next page is enabled. */
    val canGoNext: Boolean
        get() = isReady && !isCorrupt && currentPageIndex in 0 until pages.lastIndex

    /** Inking tool whose palette is displayed (keeps [lastInkingTool] while [DrawingTool.ERASER] is active). */
    val paletteTool: DrawingTool
        get() = if (selectedTool == DrawingTool.ERASER) lastInkingTool else selectedTool

    /** Remembered colour token for [paletteTool]. */
    val selectedColor: ColorToken
        get() = if (paletteTool == DrawingTool.HIGHLIGHTER) highlighterColor else penColor

    /** Ordered colour swatch tokens shown for [paletteTool]. */
    val paletteColors: List<ColorToken>
        get() = when (paletteTool) {
            DrawingTool.HIGHLIGHTER -> HIGHLIGHTER_PALETTE_COLORS
            DrawingTool.PEN, DrawingTool.ERASER -> PEN_PALETTE_COLORS
        }

    companion object {
        val PEN_PALETTE_COLORS: List<ColorToken> = ChalkmateStrokeTokens.penTokens.map(::ColorToken)
        val HIGHLIGHTER_PALETTE_COLORS: List<ColorToken> = ChalkmateStrokeTokens.highlighterTokens.map(::ColorToken)
    }
}
