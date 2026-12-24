package com.chalkmate.app

import androidx.compose.ui.graphics.Color
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.ink.api.InkLassoStyle
import com.chalkmate.core.ink.api.InkPlaceholderColors
import com.chalkmate.core.ink.api.InkShapeTool
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.ink.api.InkSurfaceTool
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.Viewport
import com.chalkmate.feature.board.api.BoardPageSlotState
import com.chalkmate.feature.board.api.DEFAULT_BOARD_PALETTE_VERSION
import com.chalkmate.feature.present.api.PresentPageSlotState
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BoardInkSurfaceMappingTest {
    @Test
    fun `toInkSurfaceTool preserves selected tool and colour token`() {
        val penColor = ColorToken("ink.blue")
        val highlighterColor = ColorToken("highlight.pink")

        assertEquals(
            InkSurfaceTool.Pen(penColor),
            sampleSlotState(selectedTool = DrawingTool.PEN, selectedColor = penColor).toInkSurfaceTool(),
        )
        assertEquals(
            InkSurfaceTool.Highlighter(highlighterColor),
            sampleSlotState(selectedTool = DrawingTool.HIGHLIGHTER, selectedColor = highlighterColor)
                .toInkSurfaceTool(),
        )
        assertEquals(
            InkSurfaceTool.Eraser,
            sampleSlotState(selectedTool = DrawingTool.ERASER, selectedColor = penColor).toInkSurfaceTool(),
        )
    }

    @Test
    fun `toInkSurfacePalette carries light and dark theme colours verbatim`() {
        val lightColors = ChalkmateTheme.colors(darkTheme = false)
        val lightPalette = sampleSlotState(
            pageColor = lightColors.board.page,
            isDarkTheme = lightColors.isDark,
            strokeColors = lightColors.strokeColors,
        ).toInkSurfacePalette()

        assertEquals(
            InkSurfacePalette(
                pageColor = lightColors.board.page,
                isDarkTheme = false,
                strokeColors = lightColors.strokeColors,
                placeholderColors = InkPlaceholderColors.defaultFor(false),
            ),
            lightPalette,
        )
        assertFalse(lightPalette.isDarkTheme)

        val darkColors = ChalkmateTheme.colors(darkTheme = true)
        val darkPalette = sampleSlotState(
            pageColor = darkColors.board.page,
            isDarkTheme = darkColors.isDark,
            strokeColors = darkColors.strokeColors,
        ).toInkSurfacePalette()

        assertEquals(
            InkSurfacePalette(
                pageColor = darkColors.board.page,
                isDarkTheme = true,
                strokeColors = darkColors.strokeColors,
                placeholderColors = InkPlaceholderColors.defaultFor(true),
            ),
            darkPalette,
        )
        assertTrue(darkPalette.isDarkTheme)
    }

    @Test
    fun `slotState forwards stylusOnly, onFingerIgnored, and onDryPageDrawn`() {
        var ignoredCount = 0
        val drawnPages = mutableListOf<PageId?>()
        val pageId = PageId("p_01MA462BM0A92QP5MEK5NJE573")

        val slotState = sampleSlotState(
            stylusOnly = true,
            onFingerIgnored = { ignoredCount += 1 },
            onDryPageDrawn = { drawnPages += it },
        )

        assertTrue(slotState.stylusOnly)
        slotState.onFingerIgnored()
        slotState.onDryPageDrawn(pageId)
        slotState.onDryPageDrawn(null)
        assertEquals(1, ignoredCount)
        assertEquals(listOf(pageId, null), drawnPages)
    }

    @Test
    fun `slotState carries Sprint 3 saved-image-first fields`() {
        val boardId = BoardId("b_01MA462BM0A92QP5MEK5NJE573")
        val slotState = sampleSlotState().copy(
            boardId = boardId,
            pageRevision = 42L,
            strokesLoaded = false,
            paletteVersion = DEFAULT_BOARD_PALETTE_VERSION,
        )

        assertEquals(boardId, slotState.boardId)
        assertEquals(42L, slotState.pageRevision)
        assertFalse(slotState.strokesLoaded)
        assertEquals("1", slotState.paletteVersion)
    }

    @Test
    fun `slotState forwards viewport and onViewportChange`() {
        val initial = Viewport.FIT.zoomAroundCenter(2.0)
        val received = mutableListOf<Viewport>()
        val slotState = sampleSlotState().copy(
            viewport = initial,
            onViewportChange = { received += it },
        )

        assertEquals(initial, slotState.viewport)
        val moved = initial.panByPageDelta(100.0, 50.0)
        slotState.onViewportChange(moved)
        assertEquals(listOf(moved), received)
    }

    @Test
    fun `toInkLassoStyle maps light and dark designsystem tokens and dimensions`() {
        listOf(false, true).forEach { dark ->
            val colors = ChalkmateTheme.colors(darkTheme = dark)
            assertEquals(
                InkLassoStyle(
                    lassoStrokeColor = colors.board.lassoStroke,
                    lassoFillColor = colors.board.lassoFill,
                    selectionStrokeColor = colors.board.selectionStroke,
                    selectionFillColor = colors.board.selectionFill,
                    strokeWidth = ChalkmateDimensions.SelectionStrokeWidth,
                    dashLength = ChalkmateDimensions.LassoDashLength,
                    dashGap = ChalkmateDimensions.LassoDashGap,
                    resizeHandleFillColor = colors.board.resizeHandleFill,
                    resizeHandleStrokeColor = colors.board.resizeHandleStroke,
                    resizeHandleVisualSize = ChalkmateDimensions.ResizeHandleVisualSize,
                    resizeHandleStrokeWidth = ChalkmateDimensions.ResizeHandleStrokeWidth,
                    resizeHandleTouchTarget = ChalkmateDimensions.ResizeHandleTouchTarget,
                ),
                colors.toInkLassoStyle(),
            )
        }
    }

    @Test
    fun `toInkShapeTool maps active shape kind colour and fill token`() {
        val blue = ColorToken("ink.blue")
        assertEquals(
            InkShapeTool(ShapeKind.ARROW, strokeColor = blue, fillColor = blue, strokeWidth = 4.0),
            sampleSlotState(selectedColor = blue).copy(
                activeShapeKind = ShapeKind.ARROW,
                shapeFillColor = blue,
            ).toInkShapeTool(),
        )
        assertEquals(null, sampleSlotState().toInkShapeTool())
    }

    @Test
    fun `ChalkmateColors toInkSurfacePalette includes pattern colours for light and dark themes`() {
        listOf(false, true).forEach { dark ->
            val colors = ChalkmateTheme.colors(darkTheme = dark)
            assertEquals(
                InkSurfacePalette(
                    pageColor = colors.board.page,
                    isDarkTheme = dark,
                    strokeColors = colors.strokeColors,
                    patternLineColor = colors.board.patternLine,
                    patternDotColor = colors.board.patternDot,
                    placeholderColors = InkPlaceholderColors(
                        surface = colors.board.imagePlaceholderSurface,
                        border = colors.board.imagePlaceholderBorder,
                        icon = colors.board.imagePlaceholderIcon,
                    ),
                ),
                colors.toInkSurfacePalette(),
            )
        }
    }

    @Test
    fun `slotState forwards lasso selection state and callbacks`() {
        val selected = listOf(ElementId("e_01MA462BM0A92QP5MEK5NJE573"))
        val selectionEvents = mutableListOf<List<ElementId>>()
        var movedArgs: Triple<List<ElementId>, Double, Double>? = null
        val slotState = sampleSlotState().copy(
            lassoEnabled = true,
            selectedElementIds = selected,
            onSelectionChanged = { selectionEvents += it },
            onMoveSelectionCommit = { ids, dx, dy -> movedArgs = Triple(ids, dx, dy) },
        )

        assertTrue(slotState.lassoEnabled)
        assertEquals(selected, slotState.selectedElementIds)
        slotState.onSelectionChanged(selected)
        slotState.onMoveSelectionCommit(selected, 12.5, -4.0)
        assertEquals(listOf(selected), selectionEvents)
        assertEquals(Triple(selected, 12.5, -4.0), movedArgs)
    }

    @Test
    fun `slotState forwards pen and highlighter width presets`() {
        val defaultSlot = sampleSlotState()
        assertEquals(PenWidthPreset.MEDIUM, defaultSlot.penWidthPreset)
        assertEquals(HighlighterWidthPreset.MEDIUM, defaultSlot.highlighterWidthPreset)

        val customSlot = defaultSlot.copy(
            penWidthPreset = PenWidthPreset.BOLD,
            highlighterWidthPreset = HighlighterWidthPreset.WIDE,
        )
        assertEquals(PenWidthPreset.BOLD.widthPageUnits, customSlot.penWidthPreset.widthPageUnits)
        assertEquals(HighlighterWidthPreset.WIDE.widthPageUnits, customSlot.highlighterWidthPreset.widthPageUnits)
    }

    @Test
    fun `present slot carries board, page, revision, laser and tap callback`() {
        val boardId = BoardId("b_01MA462BM0A92QP5MEK5NJE573")
        val page = Page(
            id = PageId("p_01MA462BM0A92QP5MEK5NJE573"),
            background = PageBackground.GRID,
        )
        var tapped = 0
        val slot = PresentPageSlotState(
            boardId = boardId,
            page = page,
            pageRevision = 7L,
            laserEnabled = true,
            onCanvasTap = { tapped += 1 },
        )

        assertEquals(boardId, slot.boardId)
        assertEquals(page, slot.page)
        assertEquals(7L, slot.pageRevision)
        assertTrue(slot.laserEnabled)
        slot.onCanvasTap()
        assertEquals(1, tapped)
    }

    private fun sampleSlotState(
        selectedTool: DrawingTool = DrawingTool.PEN,
        selectedColor: ColorToken = ColorToken("ink.default"),
        pageColor: Color = Color.White,
        isDarkTheme: Boolean = false,
        strokeColors: Map<String, Color> = emptyMap(),
        stylusOnly: Boolean = false,
        onFingerIgnored: () -> Unit = {},
        onDryPageDrawn: (PageId?) -> Unit = {},
    ): BoardPageSlotState = BoardPageSlotState(
        pageId = PageId("p_01MA462BM0A92QP5MEK5NJE573"),
        strokes = emptyList(),
        pageColor = pageColor,
        isDarkTheme = isDarkTheme,
        strokeColors = strokeColors,
        selectedTool = selectedTool,
        selectedColor = selectedColor,
        onStrokesFinished = { _, _ -> },
        onEraseHits = {},
        stylusOnly = stylusOnly,
        onFingerIgnored = onFingerIgnored,
        onDryPageDrawn = onDryPageDrawn,
    )
}
