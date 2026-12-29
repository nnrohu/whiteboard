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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Clock

private const val DEFAULT_GEOMETRY_STROKE_WIDTH = 4.0
private const val ANGLE_ARC_RADIUS_FACTOR = 0.34
private const val ANGLE_LABEL_RADIUS_FACTOR = 0.52
private const val ANGLE_LABEL_WIDTH = 92.0
private const val ANGLE_LABEL_HEIGHT = 44.0
private const val ANGLE_LABEL_FONT_SIZE = 28.0
private const val SET_SQUARE_LABEL_INSET_RATIO = 0.22
private const val TRIANGLE_VERTEX_COUNT = 3.0
private const val HALF_CIRCLE_DEGREES = 180.0
private const val RADIANS_PER_DEGREE = PI / HALF_CIRCLE_DEGREES
private const val SECOND_POINT_TIME_MS = 8L
private const val HALF_DIVISOR = 2.0

/**
 * Commits marks produced by the interactive Geometry Box (`Ruler`, `Protractor`, `Perigon`,
 * `Compass`) through existing `add_element` ops under `canvas-ops` `1.6` (`S23-02`, ADR 0002).
 *
 * Straightedges and arcs emit uniform-pressure [Element.Stroke] items so every angle renders
 * identically across Board, Present, PDF, and PNG while staying editable and erasable; full
 * `360°` compass sweeps emit crisp vector [ShapeKind.ELLIPSE] shapes.
 */
class CommitGeometryUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Commits a crisp straightedge line matching [ruler]. */
    suspend fun commitRulerEdge(
        boardId: BoardId,
        pageId: PageId,
        ruler: RulerState,
        color: ColorToken,
        strokeWidth: Double = DEFAULT_GEOMETRY_STROKE_WIDTH,
    ): CanvasOp.AddElement {
        requireExistingPage(boardId, pageId)
        val (start, end) = GeometryToolboxMath.rulerEndpoints(ruler)
        val points = listOf(
            StrokePoint(start.first, start.second, p = 0.5, t = 0L),
            StrokePoint(end.first, end.second, p = 0.5, t = SECOND_POINT_TIME_MS),
        )
        val op = CanvasOp.AddElement(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
            element = Element.Stroke(
                id = idGenerator.nextElementId(),
                bounds = boundsForGeometryPoints(points),
                brush = Brush(BrushFamily.PEN, strokeWidth, color),
                points = points,
            ),
            createdAt = clock.now(),
        )
        opLogWriter.append(op)
        return op
    }

    /** Commits two rays, an inner angle arc, and a degree label sharing one undoable `GroupId`. */
    suspend fun commitAngleStamp(
        boardId: BoardId,
        pageId: PageId,
        angleTool: AngleToolState,
        color: ColorToken,
        strokeWidth: Double = DEFAULT_GEOMETRY_STROKE_WIDTH,
    ): List<CanvasOp.AddElement> {
        requireExistingPage(boardId, pageId)
        val origin = GeometryToolboxMath.clampPoint(angleTool.centerX, angleTool.centerY)
        val (baseEnd, measureEnd) = GeometryToolboxMath.angleRayEndpoints(angleTool)
        val displayDeg = GeometryToolboxMath.angleDisplayDegrees(angleTool)
        val brush = Brush(BrushFamily.PEN, strokeWidth, color)
        val groupId = idGenerator.nextGroupId()
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val now = clock.now()

        val arcPoints = GeometryToolboxMath.sampleArcPoints(
            ArcSamplingSpec(
                cx = origin.first,
                cy = origin.second,
                radius = angleTool.radius * ANGLE_ARC_RADIUS_FACTOR,
                startAngleDeg = angleTool.baseAngleDegrees,
                sweepAngleDeg = displayDeg,
            ),
        )
        val midRad = (angleTool.baseAngleDegrees - displayDeg / HALF_DIVISOR) * RADIANS_PER_DEGREE
        val labelCenterX = origin.first + cos(midRad) * angleTool.radius * ANGLE_LABEL_RADIUS_FACTOR
        val labelCenterY = origin.second + sin(midRad) * angleTool.radius * ANGLE_LABEL_RADIUS_FACTOR
        val elements = listOf(
            straightStroke(origin, baseEnd, brush),
            straightStroke(origin, measureEnd, brush),
            Element.Stroke(
                id = idGenerator.nextElementId(),
                bounds = boundsForGeometryPoints(arcPoints),
                brush = brush,
                points = arcPoints,
            ),
            Element.Text(
                id = idGenerator.nextElementId(),
                bounds = Bounds(
                    x = (labelCenterX - ANGLE_LABEL_WIDTH / HALF_DIVISOR).coerceIn(0.0, Page.WIDTH - ANGLE_LABEL_WIDTH),
                    y = (labelCenterY - ANGLE_LABEL_HEIGHT / HALF_DIVISOR)
                        .coerceIn(0.0, Page.HEIGHT - ANGLE_LABEL_HEIGHT),
                    w = ANGLE_LABEL_WIDTH,
                    h = ANGLE_LABEL_HEIGHT,
                ),
                text = "${displayDeg.roundToInt()}°",
                style = TextStyle(TextFont.PRINT, color, ANGLE_LABEL_FONT_SIZE),
            ),
        )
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

    /** Commits a full `360°` vector circle or a smooth partial-arc stroke from [compass]. */
    suspend fun commitCompassArc(
        boardId: BoardId,
        pageId: PageId,
        compass: CompassState,
        color: ColorToken,
        strokeWidth: Double = DEFAULT_GEOMETRY_STROKE_WIDTH,
    ): CanvasOp.AddElement {
        requireExistingPage(boardId, pageId)
        val isFullCircle = abs(compass.sweepAngleDegrees) >= GeometryToolboxMath.FULL_CIRCLE_THRESHOLD_DEGREES
        val element: Element = if (isFullCircle) {
            Element.Shape(
                id = idGenerator.nextElementId(),
                bounds = GeometryToolboxMath.clampCircleBounds(compass.pivotX, compass.pivotY, compass.radius),
                shape = ShapeKind.ELLIPSE,
                style = ShapeStyle(stroke = color, fill = null, strokeWidth = strokeWidth),
            )
        } else {
            val points = GeometryToolboxMath.sampleArcPoints(
                ArcSamplingSpec(
                    cx = compass.pivotX,
                    cy = compass.pivotY,
                    radius = compass.radius,
                    startAngleDeg = compass.startAngleDegrees,
                    sweepAngleDeg = compass.sweepAngleDegrees,
                ),
            )
            Element.Stroke(
                id = idGenerator.nextElementId(),
                bounds = boundsForGeometryPoints(points),
                brush = Brush(BrushFamily.PEN, strokeWidth, color),
                points = points,
            )
        }
        val op = CanvasOp.AddElement(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
            element = element,
            createdAt = clock.now(),
        )
        opLogWriter.append(op)
        return op
    }

    /**
     * Commits the 3 crisp edges and 3 interior-angle labels of [setSquare] sharing one
     * undoable `GroupId`, clamped inside `1600×900` (`S24-04`, ADR 0002).
     */
    suspend fun commitSetSquareTriangle(
        boardId: BoardId,
        pageId: PageId,
        setSquare: SetSquareState,
        color: ColorToken,
        strokeWidth: Double = DEFAULT_GEOMETRY_STROKE_WIDTH,
    ): List<CanvasOp.AddElement> {
        requireExistingPage(boardId, pageId)
        val (right, base, perp) = SetSquareMath.vertices(setSquare)
        val (rightDeg, baseDeg, perpDeg) = SetSquareMath.angles(setSquare.preset)
        val brush = Brush(BrushFamily.PEN, strokeWidth, color)
        val centroidX = (right.first + base.first + perp.first) / TRIANGLE_VERTEX_COUNT
        val centroidY = (right.second + base.second + perp.second) / TRIANGLE_VERTEX_COUNT
        val elements = listOf(
            straightStroke(right, base, brush),
            straightStroke(base, perp, brush),
            straightStroke(perp, right, brush),
            angleCornerLabel(right, centroidX, centroidY, "$rightDeg°", color),
            angleCornerLabel(base, centroidX, centroidY, "$baseDeg°", color),
            angleCornerLabel(perp, centroidX, centroidY, "$perpDeg°", color),
        )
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

    private fun angleCornerLabel(
        vertex: Pair<Double, Double>,
        centroidX: Double,
        centroidY: Double,
        text: String,
        color: ColorToken,
    ): Element.Text {
        val labelCenterX = vertex.first + (centroidX - vertex.first) * SET_SQUARE_LABEL_INSET_RATIO
        val labelCenterY = vertex.second + (centroidY - vertex.second) * SET_SQUARE_LABEL_INSET_RATIO
        return Element.Text(
            id = idGenerator.nextElementId(),
            bounds = Bounds(
                x = (labelCenterX - ANGLE_LABEL_WIDTH / HALF_DIVISOR).coerceIn(0.0, Page.WIDTH - ANGLE_LABEL_WIDTH),
                y = (labelCenterY - ANGLE_LABEL_HEIGHT / HALF_DIVISOR).coerceIn(0.0, Page.HEIGHT - ANGLE_LABEL_HEIGHT),
                w = ANGLE_LABEL_WIDTH,
                h = ANGLE_LABEL_HEIGHT,
            ),
            text = text,
            style = TextStyle(TextFont.PRINT, color, ANGLE_LABEL_FONT_SIZE),
        )
    }

    private suspend fun requireExistingPage(boardId: BoardId, pageId: PageId) {
        val board = requireNotNull(boardReader.getBoard(boardId)) { "Board ${boardId.value} does not exist" }
        require(board.pages.any { it.id == pageId }) { "Page ${pageId.value} does not exist on board ${boardId.value}" }
    }

    private fun straightStroke(start: Pair<Double, Double>, end: Pair<Double, Double>, brush: Brush): Element.Stroke {
        val points = listOf(
            StrokePoint(start.first, start.second, p = 0.5, t = 0L),
            StrokePoint(end.first, end.second, p = 0.5, t = SECOND_POINT_TIME_MS),
        )
        return Element.Stroke(
            id = idGenerator.nextElementId(),
            bounds = boundsForGeometryPoints(points),
            brush = brush,
            points = points,
        )
    }
}
