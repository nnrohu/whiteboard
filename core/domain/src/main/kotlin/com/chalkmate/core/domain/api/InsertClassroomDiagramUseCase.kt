package com.chalkmate.core.domain.api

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
private const val TABLE_LEFT = 340.0
private const val TABLE_TOP = 210.0
private const val TABLE_WIDTH = 920.0
private const val TABLE_HEIGHT = 480.0
private const val TABLE_ROWS = 3
private const val TABLE_COLS = 3
private const val LABEL_FONT_SIZE = 28.0
private const val LABEL_BOX_W = 52.0
private const val LABEL_BOX_H = 44.0
private const val LABEL_OFFSET = 12.0

/** Pre-built 100% offline classroom diagram templates (`S22-05`, `canvas-ops` `1.6`). */
enum class ClassroomDiagramKind {
    COORDINATE_AXES,
    NUMBER_LINE,
    TABLE_3X3,
}

/**
 * Inserts editable offline classroom diagrams (`Coordinate axes`, `Number line`, `3×3 Table`)
 * using existing `add_shape` and `add_text` ops sharing one undoable `GroupId` (`S22-05`, ADR 0002).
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
        val elements = when (kind) {
            ClassroomDiagramKind.COORDINATE_AXES -> buildCoordinateAxes(color)
            ClassroomDiagramKind.NUMBER_LINE -> buildNumberLine(color)
            ClassroomDiagramKind.TABLE_3X3 -> buildTable3x3(color)
        }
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

    private fun buildTable3x3(color: ColorToken): List<Element> {
        val stroke = ShapeStyle(stroke = color, fill = null, strokeWidth = DIAGRAM_STROKE_WIDTH)
        val textStyle = TextStyle(font = TextFont.PRINT, color = color, size = LABEL_FONT_SIZE)
        val colW = TABLE_WIDTH / TABLE_COLS
        val rowH = TABLE_HEIGHT / TABLE_ROWS
        val items = mutableListOf<Element>(
            shape(Bounds(TABLE_LEFT, TABLE_TOP, TABLE_WIDTH, TABLE_HEIGHT), ShapeKind.RECTANGLE, stroke),
        )
        for (c in 1 until TABLE_COLS) {
            items.add(shape(Bounds(TABLE_LEFT + c * colW, TABLE_TOP, 0.0, TABLE_HEIGHT), ShapeKind.LINE, stroke))
        }
        for (r in 1 until TABLE_ROWS) {
            items.add(shape(Bounds(TABLE_LEFT, TABLE_TOP + r * rowH, TABLE_WIDTH, 0.0), ShapeKind.LINE, stroke))
        }
        for (c in 0 until TABLE_COLS) {
            items.add(
                Element.Text(
                    id = idGenerator.nextElementId(),
                    bounds = Bounds(
                        x = TABLE_LEFT + c * colW + LABEL_OFFSET,
                        y = TABLE_TOP + LABEL_OFFSET,
                        w = colW - LABEL_OFFSET * 2.0,
                        h = LABEL_BOX_H,
                    ),
                    text = "Col ${c + 1}",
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
