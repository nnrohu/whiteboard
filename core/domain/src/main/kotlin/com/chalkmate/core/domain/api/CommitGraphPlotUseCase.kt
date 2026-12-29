package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import kotlin.math.abs
import kotlin.time.Clock

private const val AXIS_STROKE_WIDTH = 3.0
private const val CURVE_STROKE_WIDTH = 4.0
private const val TICK_HALF = 8.0
private const val LABEL_FONT_SIZE = 22.0
private const val LEGEND_FONT_SIZE = 24.0
private const val LABEL_W = 84.0
private const val LABEL_H = 34.0
private const val LEGEND_H = 44.0
private const val LEGEND_TOP_GAP = 36.0
private const val ZERO_EPS = 1e-9
private const val POINT_TIME_STEP_MS = 8L
private const val HALF = 2.0

/**
 * Stamps axes, ticks, numeric labels, discontinuity-safe [Element.Stroke] curves, and an
 * optional equation legend inside `1600×900` as one atomic undoable `GroupId` (`S25-03`).
 */
class CommitGraphPlotUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Appends all elements for [state] onto [pageId] sharing one `GroupId`. */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        state: GraphPlotterState,
        axisColor: ColorToken,
    ): List<CanvasOp.AddElement> {
        val board = requireNotNull(boardReader.getBoard(boardId)) { "Board ${boardId.value} does not exist" }
        require(board.pages.any { it.id == pageId }) { "Page ${pageId.value} does not exist on board ${boardId.value}" }
        val sample = GraphPlotterMath.sample(state)
        val elements = mutableListOf<Element>()
        elements += buildAxesAndTicks(sample.viewport, axisColor)
        sample.sampledSeries.forEach { entry ->
            val brush = Brush(BrushFamily.PEN, CURVE_STROKE_WIDTH, entry.series.color)
            entry.segments.forEach { seg ->
                val pts = seg.mapIndexed { idx, gp ->
                    val (px, py) = GraphPlotterMath.toPlotCoords(gp, sample.viewport, PLOT_BOUNDS)
                    StrokePoint(px, py, p = 0.5, t = idx * POINT_TIME_STEP_MS)
                }
                elements += Element.Stroke(idGenerator.nextElementId(), boundsForGeometryPoints(pts), brush, pts)
            }
        }
        if (state.includeLegend) {
            buildLegend(state, axisColor)?.let { elements += it }
        }
        val groupId = idGenerator.nextGroupId()
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val now = clock.now()
        val ops = elements.map { el ->
            CanvasOp.AddElement(idGenerator.nextOpId(), boardId, pageId, author, el, now, groupId = groupId)
        }
        opLogWriter.appendAll(ops)
        return ops
    }

    private fun buildAxesAndTicks(vp: GraphViewport, color: ColorToken): List<Element> {
        val style = ShapeStyle(stroke = color, fill = null, strokeWidth = AXIS_STROKE_WIDTH)
        val textStyle = TextStyle(font = TextFont.PRINT, color = color, size = LABEL_FONT_SIZE)
        val yAxisX =
            GraphPlotterMath.toPlotCoords(GraphPoint(0.0.coerceIn(vp.minX, vp.maxX), 0.0), vp, PLOT_BOUNDS).first
        val xAxisY =
            GraphPlotterMath.toPlotCoords(GraphPoint(0.0, 0.0.coerceIn(vp.minY, vp.maxY)), vp, PLOT_BOUNDS).second
        val items = mutableListOf<Element>(
            Element.Shape(
                idGenerator.nextElementId(),
                Bounds(PLOT_BOUNDS.x, xAxisY, PLOT_BOUNDS.w, 0.0),
                ShapeKind.ARROW,
                style,
            ),
            Element.Shape(
                idGenerator.nextElementId(),
                Bounds(yAxisX, PLOT_BOUNDS.y, 0.0, PLOT_BOUNDS.h),
                ShapeKind.LINE,
                style,
            ),
            label(PLOT_BOUNDS.x + PLOT_BOUNDS.w + TICK_HALF, xAxisY - LABEL_H / HALF, "x", textStyle),
            label(yAxisX + TICK_HALF, PLOT_BOUNDS.y - LABEL_H, "y", textStyle),
        )
        GraphPlotterMath.computeNiceTicks(vp.minX, vp.maxX).filter { abs(it) > ZERO_EPS }.forEach { tick ->
            val tx = GraphPlotterMath.toPlotCoords(GraphPoint(tick, 0.0), vp, PLOT_BOUNDS).first
            items += Element.Shape(
                idGenerator.nextElementId(),
                Bounds(tx, xAxisY - TICK_HALF, 0.0, TICK_HALF * HALF),
                ShapeKind.LINE,
                style,
            )
            items += label(
                tx - LABEL_W / HALF,
                xAxisY + TICK_HALF,
                MathExpressionEvaluator.formatNumber(tick),
                textStyle,
            )
        }
        GraphPlotterMath.computeNiceTicks(vp.minY, vp.maxY).filter { abs(it) > ZERO_EPS }.forEach { tick ->
            val ty = GraphPlotterMath.toPlotCoords(GraphPoint(0.0, tick), vp, PLOT_BOUNDS).second
            items += Element.Shape(
                idGenerator.nextElementId(),
                Bounds(yAxisX - TICK_HALF, ty, TICK_HALF * HALF, 0.0),
                ShapeKind.LINE,
                style,
            )
            items += label(
                yAxisX - LABEL_W - TICK_HALF,
                ty - LABEL_H / HALF,
                MathExpressionEvaluator.formatNumber(tick),
                textStyle,
            )
        }
        return items
    }

    private fun buildLegend(state: GraphPlotterState, color: ColorToken): Element.Text? {
        val equations = state.series.filter { it.expression.isNotBlank() }
            .joinToString("   ") { "${it.id}(x) = ${it.expression.trim()}" }
        if (equations.isEmpty()) return null
        val params = GraphPlotterMath.detectedParameters(state)
            .joinToString(", ") { name -> "$name=${MathExpressionEvaluator.formatNumber(state.params[name] ?: 1.0)}" }
        val text = if (params.isEmpty()) equations else "$equations  |  $params"
        return Element.Text(
            id = idGenerator.nextElementId(),
            bounds = Bounds(
                PLOT_BOUNDS.x,
                (PLOT_BOUNDS.y + PLOT_BOUNDS.h + LEGEND_TOP_GAP).coerceAtMost(Page.HEIGHT - LEGEND_H),
                PLOT_BOUNDS.w,
                LEGEND_H,
            ),
            text = text.take(Element.Text.MAX_LENGTH),
            style = TextStyle(TextFont.PRINT, color, LEGEND_FONT_SIZE),
        )
    }

    private fun label(x: Double, y: Double, text: String, style: TextStyle): Element.Text = Element.Text(
        id = idGenerator.nextElementId(),
        bounds = Bounds(
            x.coerceIn(0.0, Page.WIDTH - LABEL_W),
            y.coerceIn(0.0, Page.HEIGHT - LABEL_H),
            LABEL_W,
            LABEL_H,
        ),
        text = text,
        style = style,
    )

    companion object {
        val PLOT_BOUNDS: Bounds = Bounds(x = 220.0, y = 120.0, w = 1160.0, h = 640.0)
    }
}
