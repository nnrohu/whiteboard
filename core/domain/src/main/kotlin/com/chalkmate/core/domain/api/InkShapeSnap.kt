package com.chalkmate.core.domain.api

import com.chalkmate.core.domain.internal.ClosedShapeMetrics
import com.chalkmate.core.domain.internal.Point2D
import com.chalkmate.core.domain.internal.ShapeGeometry
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import kotlinx.coroutines.CancellationException
import kotlin.math.max
import kotlin.time.Clock

private const val MIN_SHAPE_SPAN_PAGE_UNITS: Double = 32.0
private const val MIN_ARROW_HEAD_LENGTH: Double = 12.0
private const val MIN_ARROW_HEAD_RATIO: Double = 0.08
private const val MAX_ARROW_HEAD_RATIO: Double = 0.65
private const val ARROW_MIN_TIP_PATH_FRACTION: Double = 0.50
private const val ARROW_MAX_TAIL_SPREAD_RATIO: Double = 0.50
private const val LINE_STRAIGHTNESS_MIN: Double = 0.90
private const val LINE_MAX_DEVIATION_RATIO: Double = 0.12
private const val MAX_PERIMETER_BBOX_RATIO: Double = 1.45
private const val MIN_PERIMETER_BBOX_RATIO: Double = 0.60
private const val RESAMPLE_COUNT: Int = 64
private const val MAX_CLOSED_BOUNDARY_ERROR: Double = 0.11
private const val TRIANGLE_AREA_MAX_RATIO: Double = 0.64
private const val TRIANGLE_AREA_MIN_RATIO: Double = 0.22
private const val ELLIPSE_AREA_MIN_RATIO: Double = 0.60
private const val RECTANGLE_AREA_MIN_RATIO: Double = 0.80
private const val RECTANGLE_CORNER_ERROR_LIMIT: Double = 0.085
private const val MIN_SNAPPED_STROKE_WIDTH: Double = 1.0
private const val TWO: Double = 2.0
private const val TWO_PI: Double = TWO * Math.PI
private const val MAX_ABS_WINDING_RAD: Double = 3.2 * TWO_PI
private const val MIN_CLOSED_POINTS: Int = 4
private const val MIN_ARROW_POINTS: Int = 4
private const val TRIANGLE_CORNER_COUNT: Int = 3

/** Result produced by [InkShapeRecognizer] for a recognized single-stroke shape (`IS1`). */
data class RecognizedShape(val kind: ShapeKind, val bounds: Bounds)

/** Classifies a single freehand [Element.Stroke] into a canonical [ShapeKind] (`IS1`). */
fun interface InkShapeRecognizer {
    /** Returns a [RecognizedShape] when [stroke] cleanly matches a supported shape, else `null`. */
    fun recognize(stroke: Element.Stroke): RecognizedShape?
}

/**
 * Pure-Kotlin geometric recognizer for single-stroke `LINE`, `ARROW`, `RECTANGLE`, `ELLIPSE`, and
 * `TRIANGLE` shapes (`IS1`). Returns `null` on tiny taps, open arcs, or noisy scribbles.
 */
class DefaultInkShapeRecognizer : InkShapeRecognizer {
    override fun recognize(stroke: Element.Stroke): RecognizedShape? {
        val points = ShapeGeometry.deduplicateConsecutive(stroke.points.map { Point2D(it.x, it.y) })
        val bbox = if (points.size >= 2) ShapeGeometry.computeBounds(points) else null
        val pathLength = if (bbox != null) ShapeGeometry.polylineLength(points) else 0.0
        return when {
            bbox == null || pathLength < MIN_SHAPE_SPAN_PAGE_UNITS -> null
            ShapeGeometry.isClosedLoop(points, bbox, pathLength) -> classifyClosedShape(points, bbox, pathLength)
            else -> classifyOpenShape(points, bbox, pathLength)
        }
    }

    private fun classifyOpenShape(points: List<Point2D>, bbox: Bounds, pathLength: Double): RecognizedShape? =
        detectLine(points, pathLength) ?: detectArrow(points, pathLength) ?: run {
            val chord = ShapeGeometry.distance(points.first(), points.last())
            if (chord >= MIN_SHAPE_SPAN_PAGE_UNITS && chord / pathLength >= LINE_STRAIGHTNESS_MIN) {
                RecognizedShape(ShapeKind.LINE, ShapeGeometry.clampBoundsToPage(bbox))
            } else {
                null
            }
        }

    private fun detectLine(points: List<Point2D>, pathLength: Double): RecognizedShape? {
        val start = points.first()
        val end = points.last()
        val chord = ShapeGeometry.distance(start, end)
        val straight = chord >= MIN_SHAPE_SPAN_PAGE_UNITS &&
            chord / pathLength >= LINE_STRAIGHTNESS_MIN &&
            ShapeGeometry.maxDistanceToSegment(points, start, end) <= chord * LINE_MAX_DEVIATION_RATIO
        return if (straight) RecognizedShape(ShapeKind.LINE, ShapeGeometry.boundsFromEndpoints(start, end)) else null
    }

    private fun detectArrow(points: List<Point2D>, totalLength: Double): RecognizedShape? {
        if (points.size < MIN_ARROW_POINTS) return null
        val start = points.first()
        val tipIdx = (1 until points.size - 1).maxByOrNull { ShapeGeometry.distance(start, points[it]) } ?: 0
        val tip = points[tipIdx]
        val maxDist = ShapeGeometry.distance(start, tip)
        val shaft = points.subList(0, tipIdx + 1)
        val tail = points.subList(tipIdx, points.size)
        val shaftLen = ShapeGeometry.polylineLength(shaft)
        val tailLen = ShapeGeometry.polylineLength(tail)
        val validShaft = maxDist >= MIN_SHAPE_SPAN_PAGE_UNITS &&
            shaftLen / totalLength >= ARROW_MIN_TIP_PATH_FRACTION &&
            maxDist / shaftLen >= LINE_STRAIGHTNESS_MIN &&
            ShapeGeometry.maxDistanceToSegment(shaft, start, tip) <= maxDist * LINE_MAX_DEVIATION_RATIO
        val validTail = tailLen >= max(MIN_ARROW_HEAD_LENGTH, maxDist * MIN_ARROW_HEAD_RATIO) &&
            tailLen <= maxDist * MAX_ARROW_HEAD_RATIO &&
            tail.all { ShapeGeometry.distance(tip, it) <= maxDist * ARROW_MAX_TAIL_SPREAD_RATIO } &&
            ShapeGeometry.tailAnglesBackTowardStart(start, tip, tail)
        return if (validShaft && validTail) {
            RecognizedShape(ShapeKind.ARROW, ShapeGeometry.boundsFromEndpoints(start, tip))
        } else {
            null
        }
    }

    private fun classifyClosedShape(points: List<Point2D>, bbox: Bounds, openLength: Double): RecognizedShape? {
        val validSize = points.size >= MIN_CLOSED_POINTS &&
            bbox.w >= MIN_SHAPE_SPAN_PAGE_UNITS &&
            bbox.h >= MIN_SHAPE_SPAN_PAGE_UNITS
        val perimeter = openLength + ShapeGeometry.distance(points.last(), points.first())
        val perimRatio = if (validSize) perimeter / (TWO * (bbox.w + bbox.h)) else 0.0
        if (!validSize || perimRatio !in MIN_PERIMETER_BBOX_RATIO..MAX_PERIMETER_BBOX_RATIO) return null

        val resampled = ClosedShapeMetrics.resampleClosed(points + points.first(), perimeter, RESAMPLE_COUNT)
        return if (ClosedShapeMetrics.totalAbsoluteTurn(resampled) > MAX_ABS_WINDING_RAD) {
            null
        } else {
            val normalized = resampled.map { p -> Point2D((p.x - bbox.x) / bbox.w, (p.y - bbox.y) / bbox.h) }
            pickClosedShapeKind(normalized)?.let { RecognizedShape(it, ShapeGeometry.clampBoundsToPage(bbox)) }
        }
    }

    private fun pickClosedShapeKind(normalized: List<Point2D>): ShapeKind? {
        val area = ClosedShapeMetrics.polygonArea(normalized)
        val rectErr = ClosedShapeMetrics.meanDistanceToRectangle(normalized)
        val ellipseErr = ClosedShapeMetrics.meanDistanceToEllipse(normalized)
        val triErr = ClosedShapeMetrics.meanDistanceToUprightTriangle(normalized)
        val isTriArea = area in TRIANGLE_AREA_MIN_RATIO..TRIANGLE_AREA_MAX_RATIO
        val bestKind = bestCandidateShape(area, rectErr, ellipseErr, triErr, isTriArea)
        val isCornerTriangle = isTriArea &&
            ClosedShapeMetrics.simplifyClosedCorners(normalized) == TRIANGLE_CORNER_COUNT &&
            rectErr > MAX_CLOSED_BOUNDARY_ERROR
        return bestKind ?: if (isCornerTriangle) ShapeKind.TRIANGLE else null
    }

    private fun bestCandidateShape(
        area: Double,
        rectErr: Double,
        ellipseErr: Double,
        triErr: Double,
        isTriArea: Boolean,
    ): ShapeKind? {
        val candidates = buildList {
            if (area >= RECTANGLE_AREA_MIN_RATIO && rectErr <= RECTANGLE_CORNER_ERROR_LIMIT) {
                add(ShapeKind.RECTANGLE to rectErr)
            }
            if (area >= ELLIPSE_AREA_MIN_RATIO) add(ShapeKind.ELLIPSE to ellipseErr)
            if (isTriArea) add(ShapeKind.TRIANGLE to triErr)
        }
        return candidates.minByOrNull { it.second }?.takeIf { it.second <= MAX_CLOSED_BOUNDARY_ERROR }?.first
    }
}

/**
 * Replaces one selected [Element.Stroke] with its recognized [Element.Shape] atomically via
 * `remove_element` + `add_element` sharing one page-scoped `groupId` (`IS1`, ADR 0008).
 * Single-step `Undo` restores the exact original freehand stroke.
 */
class SnapSelectionToShapeUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val shapeRecognizer: InkShapeRecognizer = DefaultInkShapeRecognizer(),
    private val clock: Clock = Clock.System,
) {
    /**
     * Attempts to recognize and snap [elementId] on [boardId]/[pageId]. Returns
     * `Result.success(null)` without writing when the element is not a stroke or cannot be
     * confidently recognized, and `Result.failure` on corrupt/missing board errors.
     */
    suspend operator fun invoke(boardId: BoardId, pageId: PageId, elementId: ElementId): Result<Element.Shape?> {
        val pageResult = try {
            val board = requireNotNull(boardReader.getBoard(boardId)) { "Board ${boardId.value} does not exist" }
            Result.success(
                requireNotNull(board.pages.find { it.id == pageId }) {
                    "Page ${pageId.value} does not exist on board ${boardId.value}"
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: CorruptOpLogException) {
            Result.failure(e)
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        }
        val page = pageResult.getOrNull() ?: return Result.failure(requireNotNull(pageResult.exceptionOrNull()))
        val stroke = page.elements.find { it.id == elementId } as? Element.Stroke
        val recognized = stroke?.let(shapeRecognizer::recognize)
        return if (stroke == null || recognized == null) {
            Result.success(null)
        } else {
            appendSnapGroup(boardId, pageId, stroke, recognized)
        }
    }

    private suspend fun appendSnapGroup(
        boardId: BoardId,
        pageId: PageId,
        stroke: Element.Stroke,
        recognized: RecognizedShape,
    ): Result<Element.Shape?> {
        val width = stroke.brush.size.coerceIn(MIN_SNAPPED_STROKE_WIDTH, ShapeStyle.MAX_WIDTH)
        val shape = Element.Shape(
            id = idGenerator.nextElementId(),
            bounds = recognized.bounds,
            shape = recognized.kind,
            style = ShapeStyle(stroke = stroke.brush.color, strokeWidth = width),
        )
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val createdAt = clock.now()
        val groupId = idGenerator.nextGroupId()
        val ops = listOf(
            CanvasOp.RemoveElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = author,
                elementId = stroke.id,
                createdAt = createdAt,
                groupId = groupId,
            ),
            CanvasOp.AddElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = author,
                element = shape,
                createdAt = createdAt,
                groupId = groupId,
            ),
        )
        return try {
            opLogWriter.appendAll(ops)
            Result.success(shape)
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidCanvasOpException) {
            Result.failure(e)
        } catch (e: CorruptOpLogException) {
            Result.failure(e)
        }
    }
}
