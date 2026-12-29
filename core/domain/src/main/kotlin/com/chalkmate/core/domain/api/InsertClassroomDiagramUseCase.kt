package com.chalkmate.core.domain.api

import com.chalkmate.core.domain.internal.buildBarChartFrame
import com.chalkmate.core.domain.internal.buildBohrAtom
import com.chalkmate.core.domain.internal.buildFlowchartStarter
import com.chalkmate.core.domain.internal.buildLabeledCircle
import com.chalkmate.core.domain.internal.buildQuadrantGrid
import com.chalkmate.core.domain.internal.buildRightTriangle
import com.chalkmate.core.domain.internal.buildSimpleCircuit
import com.chalkmate.core.domain.internal.buildTChart
import com.chalkmate.core.domain.internal.buildTableGrid
import com.chalkmate.core.domain.internal.buildTimeline
import com.chalkmate.core.domain.internal.buildVenn2
import com.chalkmate.core.domain.internal.buildVenn3
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import kotlin.time.Clock

private const val DIAGRAM_STROKE_WIDTH = 3.0
private const val DIAGRAM_TICK_HALF = 10.0
private const val AXIS_CX = 800.0
private const val AXIS_CY = 450.0
private const val AXIS_HALF_SPAN = 300.0
private const val AXIS_STEP = 100.0
private val AXIS_TICKS = listOf(-2, -1, 1, 2)
private const val NUMBER_LINE_LEFT = 220.0
private const val NUMBER_LINE_RIGHT = 1380.0
private const val NUMBER_LINE_Y = 450.0
private const val NUMBER_LINE_UNITS = 10
private const val NUMBER_LINE_START_VALUE = -5
private const val NUMBER_LINE_LABEL_WIDTH = 64.0
private const val NUMBER_LINE_LABEL_HEIGHT = 48.0
private const val NUMBER_LINE_LABEL_OFFSET_Y = 18.0
private const val LABEL_FONT_SIZE = 28.0
private const val LABEL_BOX_W = 52.0
private const val LABEL_BOX_H = 44.0
private const val LABEL_OFFSET = 12.0

/** Subject category grouping for the offline classroom diagram picker (`S24-10`, `S24-11`). */
enum class DiagramCategory {
    MATH,
    ORGANIZERS,
    SCIENCE,
}

/** Pre-built 100% offline classroom diagram templates (`S22-05`, `S24-10`, `canvas-ops` `1.6`). */
enum class ClassroomDiagramKind(val category: DiagramCategory) {
    COORDINATE_AXES(DiagramCategory.MATH),
    NUMBER_LINE(DiagramCategory.MATH),
    QUADRANT_GRID(DiagramCategory.MATH),
    RIGHT_TRIANGLE(DiagramCategory.MATH),
    LABELED_CIRCLE(DiagramCategory.MATH),
    BAR_CHART_FRAME(DiagramCategory.MATH),
    TABLE_3X3(DiagramCategory.ORGANIZERS),
    TABLE_4X4(DiagramCategory.ORGANIZERS),
    VENN_2(DiagramCategory.ORGANIZERS),
    VENN_3(DiagramCategory.ORGANIZERS),
    FLOWCHART_STARTER(DiagramCategory.ORGANIZERS),
    T_CHART(DiagramCategory.ORGANIZERS),
    TIMELINE(DiagramCategory.ORGANIZERS),
    BOHR_ATOM(DiagramCategory.SCIENCE),
    SIMPLE_CIRCUIT(DiagramCategory.SCIENCE),
}

/**
 * Inserts editable offline classroom diagrams (`15` templates across Math, Organizers, and
 * Science) using existing `add_element` ops sharing one undoable `GroupId` (`S22-05`, `S24-10`).
 */
class InsertClassroomDiagramUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Appends all elements for [kind] onto [pageId] as one atomic undoable group. */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        kind: ClassroomDiagramKind,
        color: ColorToken,
    ): List<CanvasOp.AddElement> {
        val board = requireNotNull(boardReader.getBoard(boardId)) { "Board ${boardId.value} does not exist" }
        require(board.pages.any { it.id == pageId }) { "Page ${pageId.value} does not exist on board ${boardId.value}" }
        val elements = buildElements(kind, color)
        val groupId = idGenerator.nextGroupId()
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val now = clock.now()
        val ops = elements.map { element ->
            CanvasOp.AddElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = author,
                element = element,
                createdAt = now,
                groupId = groupId,
            )
        }
        opLogWriter.appendAll(ops)
        return ops
    }

    private fun buildElements(kind: ClassroomDiagramKind, color: ColorToken): List<Element> = when (kind.category) {
        DiagramCategory.MATH -> buildMathDiagram(kind, color)
        DiagramCategory.ORGANIZERS -> buildOrganizerDiagram(kind, color)
        DiagramCategory.SCIENCE -> buildScienceDiagram(kind, color)
    }

    private fun buildMathDiagram(kind: ClassroomDiagramKind, color: ColorToken): List<Element> = when (kind) {
        ClassroomDiagramKind.COORDINATE_AXES -> buildCoordinateAxes(color)
        ClassroomDiagramKind.NUMBER_LINE -> buildNumberLine(color)
        ClassroomDiagramKind.QUADRANT_GRID -> buildQuadrantGrid(color, idGenerator)
        ClassroomDiagramKind.RIGHT_TRIANGLE -> buildRightTriangle(color, idGenerator)
        ClassroomDiagramKind.LABELED_CIRCLE -> buildLabeledCircle(color, idGenerator)
        ClassroomDiagramKind.BAR_CHART_FRAME -> buildBarChartFrame(color, idGenerator)
        else -> error("Unexpected math diagram $kind")
    }

    private fun buildOrganizerDiagram(kind: ClassroomDiagramKind, color: ColorToken): List<Element> = when (kind) {
        ClassroomDiagramKind.TABLE_3X3 -> buildTableGrid(color, idGenerator, rows = 3, cols = 3)
        ClassroomDiagramKind.TABLE_4X4 -> buildTableGrid(color, idGenerator, rows = 4, cols = 4)
        ClassroomDiagramKind.VENN_2 -> buildVenn2(color, idGenerator)
        ClassroomDiagramKind.VENN_3 -> buildVenn3(color, idGenerator)
        ClassroomDiagramKind.FLOWCHART_STARTER -> buildFlowchartStarter(color, idGenerator)
        ClassroomDiagramKind.T_CHART -> buildTChart(color, idGenerator)
        ClassroomDiagramKind.TIMELINE -> buildTimeline(color, idGenerator)
        else -> error("Unexpected organizer diagram $kind")
    }

    private fun buildScienceDiagram(kind: ClassroomDiagramKind, color: ColorToken): List<Element> = when (kind) {
        ClassroomDiagramKind.BOHR_ATOM -> buildBohrAtom(color, idGenerator)
        ClassroomDiagramKind.SIMPLE_CIRCUIT -> buildSimpleCircuit(color, idGenerator)
        else -> error("Unexpected science diagram $kind")
    }

    private fun buildCoordinateAxes(color: ColorToken): List<Element> {
        val stroke = ShapeStyle(stroke = color, fill = null, strokeWidth = DIAGRAM_STROKE_WIDTH)
        val textStyle = TextStyle(font = TextFont.PRINT, color = color, size = LABEL_FONT_SIZE)
        val items = mutableListOf<Element>(
            shape(
                Bounds(AXIS_CX - AXIS_HALF_SPAN, AXIS_CY, AXIS_HALF_SPAN * 2.0, 0.0),
                ShapeKind.ARROW,
                stroke,
            ),
            shape(
                Bounds(AXIS_CX, AXIS_CY - AXIS_HALF_SPAN, 0.0, AXIS_HALF_SPAN * 2.0),
                ShapeKind.LINE,
                stroke,
            ),
            label(AXIS_CX + AXIS_HALF_SPAN + LABEL_OFFSET, AXIS_CY - LABEL_BOX_H / 2.0, "x", textStyle),
            label(AXIS_CX + LABEL_OFFSET, AXIS_CY - AXIS_HALF_SPAN - LABEL_BOX_H / 2.0, "y", textStyle),
            label(AXIS_CX + LABEL_OFFSET / 2.0, AXIS_CY + LABEL_OFFSET / 2.0, "0", textStyle),
        )
        AXIS_TICKS.forEach { step ->
            val offset = step * AXIS_STEP
            items.add(
                shape(
                    Bounds(AXIS_CX + offset, AXIS_CY - DIAGRAM_TICK_HALF, 0.0, DIAGRAM_TICK_HALF * 2.0),
                    ShapeKind.LINE,
                    stroke,
                ),
            )
            items.add(
                shape(
                    Bounds(AXIS_CX - DIAGRAM_TICK_HALF, AXIS_CY + offset, DIAGRAM_TICK_HALF * 2.0, 0.0),
                    ShapeKind.LINE,
                    stroke,
                ),
            )
        }
        return items
    }

    private fun buildNumberLine(color: ColorToken): List<Element> {
        val stroke = ShapeStyle(stroke = color, fill = null, strokeWidth = DIAGRAM_STROKE_WIDTH)
        val textStyle = TextStyle(font = TextFont.PRINT, color = color, size = LABEL_FONT_SIZE)
        val span = NUMBER_LINE_RIGHT - NUMBER_LINE_LEFT
        val stepPx = span / NUMBER_LINE_UNITS
        val items = mutableListOf<Element>(
            shape(Bounds(NUMBER_LINE_LEFT, NUMBER_LINE_Y, span, 0.0), ShapeKind.ARROW, stroke),
        )
        for (i in 0..NUMBER_LINE_UNITS) {
            val x = NUMBER_LINE_LEFT + i * stepPx
            items.add(
                shape(
                    Bounds(x, NUMBER_LINE_Y - DIAGRAM_TICK_HALF, 0.0, DIAGRAM_TICK_HALF * 2.0),
                    ShapeKind.LINE,
                    stroke,
                ),
            )
            val value = NUMBER_LINE_START_VALUE + i
            items.add(
                Element.Text(
                    id = idGenerator.nextElementId(),
                    bounds = Bounds(
                        x = (x - NUMBER_LINE_LABEL_WIDTH / 2.0).coerceIn(0.0, Page.WIDTH - NUMBER_LINE_LABEL_WIDTH),
                        y = NUMBER_LINE_Y + NUMBER_LINE_LABEL_OFFSET_Y,
                        w = NUMBER_LINE_LABEL_WIDTH,
                        h = NUMBER_LINE_LABEL_HEIGHT,
                    ),
                    text = value.toString(),
                    style = textStyle,
                ),
            )
        }
        return items
    }

    private fun shape(bounds: Bounds, kind: ShapeKind, style: ShapeStyle): Element.Shape =
        Element.Shape(id = idGenerator.nextElementId(), bounds = bounds, shape = kind, style = style)

    private fun label(x: Double, y: Double, text: String, style: TextStyle): Element.Text = Element.Text(
        id = idGenerator.nextElementId(),
        bounds = Bounds(
            x = x.coerceIn(0.0, Page.WIDTH - LABEL_BOX_W),
            y = y.coerceIn(0.0, Page.HEIGHT - LABEL_BOX_H),
            w = LABEL_BOX_W,
            h = LABEL_BOX_H,
        ),
        text = text,
        style = style,
    )
}
