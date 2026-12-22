package com.chalkmate.feature.board.api

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.chalkmate.core.designsystem.ChalkmateStrokeTokens
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.Viewport
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FixtureBoards
import kotlin.random.Random

internal object BoardScreenTestFixtures {
    const val FIRST_PAGE_ITEM_COUNT = 1
    const val RICH_PAGE_ITEM_COUNT = 6

    @Suppress("LongParameterList")
    fun sampleUiState(
        currentPageIndex: Int = 1,
        selectedTool: DrawingTool = DrawingTool.PEN,
        lastInkingTool: DrawingTool = DrawingTool.PEN,
        penColor: ColorToken = SessionSettings.DEFAULT_PEN_COLOR,
        highlighterColor: ColorToken = SessionSettings.DEFAULT_HIGHLIGHTER_COLOR,
        canUndo: Boolean = true,
        canRedo: Boolean = false,
        isReady: Boolean = true,
        stylusOnly: Boolean = false,
        showStylusOnlyHint: Boolean = false,
        deletedPageNumber: Int? = null,
        isCorrupt: Boolean = false,
        canDeletePage: Boolean = isReady && !isCorrupt,
        viewport: Viewport = Viewport.FIT,
    ): BoardUiState {
        val ids = FakeIdGenerator(FakeClock(), Random(FIXTURE_PAGE_SEED))
        val ops = FixtureBoards.onePageOfStrokesOps()
        val boardId = ops.first().boardId
        val richPage = BoardReducer.reduce(boardId, ops).pages.single()
        val firstPage = Page(
            id = ids.nextPageId(),
            elements = listOf(richPage.elements.first()),
        )
        val thirdPage = Page(id = ids.nextPageId())
        val pages = listOf(firstPage, richPage, thirdPage)
        return BoardUiState(
            boardId = boardId,
            pages = pages,
            currentPage = pages.getOrNull(currentPageIndex),
            currentPageIndex = currentPageIndex,
            selectedTool = selectedTool,
            lastInkingTool = lastInkingTool,
            penColor = penColor,
            highlighterColor = highlighterColor,
            canUndo = canUndo && !isCorrupt,
            canRedo = canRedo && !isCorrupt,
            isReady = isReady,
            canDeletePage = canDeletePage && pages.size > 1,
            stylusOnly = stylusOnly,
            showStylusOnlyHint = showStylusOnlyHint,
            deletedPageNumber = deletedPageNumber,
            isCorrupt = isCorrupt,
            viewport = viewport,
        )
    }

    private const val FIXTURE_PAGE_SEED = 707L
}

@Composable
internal fun TestStrokeCanvasStandIn(slotState: BoardPageSlotState, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val scaleX = size.width / Page.WIDTH.toFloat()
        val scaleY = size.height / Page.HEIGHT.toFloat()
        val scale = minOf(scaleX, scaleY) * slotState.viewport.zoom.toFloat()
        slotState.strokes.forEach { stroke ->
            drawSampleStroke(
                stroke = stroke,
                slotState = slotState,
                scale = scale,
            )
        }
    }
}

private fun DrawScope.drawSampleStroke(stroke: Element.Stroke, slotState: BoardPageSlotState, scale: Float) {
    val points = stroke.points
    if (points.isEmpty()) return
    val viewport = slotState.viewport
    val w = size.width.toDouble()
    val h = size.height.toDouble()
    val token = ChalkmateStrokeTokens.resolveOrFallback(stroke.brush.color.value)
    val isHighlighter = stroke.brush.family == BrushFamily.HIGHLIGHTER
    val strokeColor = slotState.strokeColors[token] ?: fallbackStrokeColor(slotState, isHighlighter)
    val blendMode = when {
        !isHighlighter -> BlendMode.SrcOver
        slotState.isDarkTheme -> BlendMode.Screen
        else -> BlendMode.Modulate
    }
    val widthPx = (stroke.brush.size.toFloat() * scale).coerceAtLeast(1f)
    if (points.size == 1) {
        val p = viewport.pageToScreen(points.first().x, points.first().y, w, h)
        drawCircle(
            color = strokeColor,
            radius = widthPx / 2f,
            center = Offset(p.x.toFloat(), p.y.toFloat()),
            blendMode = blendMode,
        )
        return
    }
    val path = Path().apply {
        val first = viewport.pageToScreen(points.first().x, points.first().y, w, h)
        moveTo(first.x.toFloat(), first.y.toFloat())
        for (index in 1 until points.size) {
            val point = viewport.pageToScreen(points[index].x, points[index].y, w, h)
            lineTo(point.x.toFloat(), point.y.toFloat())
        }
    }
    drawPath(
        path = path,
        color = strokeColor,
        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = blendMode,
    )
}

private fun fallbackStrokeColor(slotState: BoardPageSlotState, isHighlighter: Boolean): Color {
    val defaultInk = slotState.strokeColors[ChalkmateStrokeTokens.INK_DEFAULT]
        ?: slotState.strokeColors.values.firstOrNull()
        ?: Color.Black
    return if (isHighlighter) {
        slotState.strokeColors[ChalkmateStrokeTokens.HIGHLIGHT_YELLOW] ?: defaultInk
    } else {
        defaultInk
    }
}
