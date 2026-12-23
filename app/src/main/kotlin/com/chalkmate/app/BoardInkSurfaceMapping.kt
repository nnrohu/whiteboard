package com.chalkmate.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.ink.api.InkDrawingSurface
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.ink.api.InkSurfaceTool
import com.chalkmate.feature.board.api.BoardPageSlotState

/**
 * Connects [BoardPageSlotState] emitted by `feature:board` to `core:ink`'s [InkDrawingSurface]
 * without introducing a dependency from `feature:board` to `core:ink` (`ADR 0007`).
 */
@Composable
internal fun BoardInkPageSlot(slotState: BoardPageSlotState, idGenerator: IdGenerator, modifier: Modifier = Modifier) {
    val activePageId = slotState.pageId ?: return
    val idProvider = remember(idGenerator) { idGenerator::nextElementId }
    InkDrawingSurface(
        strokes = slotState.strokes,
        tool = slotState.toInkSurfaceTool(),
        palette = slotState.toInkSurfacePalette(),
        onStrokesFinished = slotState.onStrokesFinished,
        onEraseHits = slotState.onEraseHits,
        modifier = modifier.fillMaxSize(),
        pageId = activePageId,
        idProvider = idProvider,
        stylusOnly = slotState.stylusOnly,
        onFingerIgnored = slotState.onFingerIgnored,
        onDryPageDrawn = slotState.onDryPageDrawn,
        boardId = slotState.boardId,
        pageRevision = slotState.pageRevision,
        strokesLoaded = slotState.strokesLoaded,
        paletteVersion = slotState.paletteVersion,
        viewport = slotState.viewport,
        onViewportChange = slotState.onViewportChange,
        pageBackground = slotState.pageBackground,
    )
}

internal fun BoardPageSlotState.toInkSurfaceTool(): InkSurfaceTool = when (selectedTool) {
    DrawingTool.PEN -> InkSurfaceTool.Pen(selectedColor)
    DrawingTool.HIGHLIGHTER -> InkSurfaceTool.Highlighter(selectedColor)
    DrawingTool.ERASER -> InkSurfaceTool.Eraser
}

internal fun BoardPageSlotState.toInkSurfacePalette(): InkSurfacePalette = InkSurfacePalette(
    pageColor = pageColor,
    isDarkTheme = isDarkTheme,
    strokeColors = strokeColors,
    patternLineColor = patternLineColor,
    patternDotColor = patternDotColor,
)
