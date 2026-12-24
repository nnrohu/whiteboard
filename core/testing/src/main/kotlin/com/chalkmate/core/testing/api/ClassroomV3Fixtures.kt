package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.InkShapeRecognizer
import com.chalkmate.core.domain.api.RecognizedShape
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.StrokePoint
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val DEFAULT_FIXTURE_STROKE_SIZE: Double = 4.0
private const val RECT_FIXTURE_STROKE_SIZE: Double = 5.0
private const val RECT_MIN_X: Double = 120.0
private const val RECT_MIN_Y: Double = 120.0
private const val RECT_MAX_X: Double = 420.0
private const val RECT_MAX_Y: Double = 300.0
private const val RECT_STEPS_PER_EDGE: Int = 12
private const val ELLIPSE_STEPS: Int = 48
private const val ELLIPSE_CENTER_X: Double = 320.0
private const val ELLIPSE_CENTER_Y: Double = 260.0
private const val ELLIPSE_RADIUS_X: Double = 130.0
private const val ELLIPSE_RADIUS_Y: Double = 85.0
private const val SCRIBBLE_POINTS: Int = 40
private const val SCRIBBLE_ORIGIN: Double = 100.0
private const val SCRIBBLE_COLS: Int = 5
private const val SCRIBBLE_COL_STEP: Double = 45.0
private const val SCRIBBLE_FREQ: Double = 1.9
private const val SCRIBBLE_AMP: Double = 140.0
private const val SCRIBBLE_ROW_MOD: Int = 3
private const val SCRIBBLE_ROW_STEP: Double = 30.0
private const val SAMPLE_TIME_STEP_MS: Long = 8L

/**
 * Deterministic [InkShapeRecognizer] fake recording calls and optionally returning an overridden
 * [RecognizedShape] (or `null` when forcing unrecognized announcements) (`S11-03`, `IS1`).
 */
class FakeInkShapeRecognizer(private var nextResult: RecognizedShape? = null) : InkShapeRecognizer {
    /** Strokes passed to [recognize] in call order. */
    val calls: MutableList<Element.Stroke> = mutableListOf()

    /** Overrides the result returned on subsequent [recognize] calls. */
    fun setResult(result: RecognizedShape?) {
        nextResult = result
    }

    override fun recognize(stroke: Element.Stroke): RecognizedShape? {
        calls += stroke
        return nextResult
    }
}

/** Deterministic Sprint 11 fixtures for Ink-to-Shape snapping (`IS1`) and Home tags (`HT2`). */
object ClassroomV3Fixtures {
    /** Sample clean rectangle stroke (`120..420 x 120..300`) suitable for shape-snap tests. */
    fun rectangleStroke(
        id: ElementId = ElementId("e_rect_stroke_1"),
        color: ColorToken = ColorToken("ink.blue"),
        size: Double = RECT_FIXTURE_STROKE_SIZE,
    ): Element.Stroke = strokeFromCoords(
        id = id,
        coords = samplePolygon(
            listOf(
                RECT_MIN_X to RECT_MIN_Y,
                RECT_MAX_X to RECT_MIN_Y,
                RECT_MAX_X to RECT_MAX_Y,
                RECT_MIN_X to RECT_MAX_Y,
                RECT_MIN_X to RECT_MIN_Y,
            ),
            stepsPerEdge = RECT_STEPS_PER_EDGE,
        ),
        color = color,
        size = size,
    )

    /** Sample clean ellipse stroke centered at `(320, 260)` suitable for shape-snap tests. */
    fun ellipseStroke(
        id: ElementId = ElementId("e_ellipse_stroke_1"),
        color: ColorToken = ColorToken("ink.default"),
        size: Double = DEFAULT_FIXTURE_STROKE_SIZE,
    ): Element.Stroke = strokeFromCoords(
        id = id,
        coords = (0..ELLIPSE_STEPS).map { i ->
            val angle = i * 2.0 * Math.PI / ELLIPSE_STEPS.toDouble()
            (ELLIPSE_CENTER_X + ELLIPSE_RADIUS_X * cos(angle)) to (ELLIPSE_CENTER_Y + ELLIPSE_RADIUS_Y * sin(angle))
        },
        color = color,
        size = size,
    )

    /** Sample ambiguous scribble stroke rejected by `DefaultInkShapeRecognizer`. */
    fun ambiguousScribbleStroke(id: ElementId = ElementId("e_scribble_1")): Element.Stroke = strokeFromCoords(
        id = id,
        coords = (0..SCRIBBLE_POINTS).map { i ->
            val x = SCRIBBLE_ORIGIN + (i % SCRIBBLE_COLS) * SCRIBBLE_COL_STEP
            val y = SCRIBBLE_ORIGIN + sin(i * SCRIBBLE_FREQ) * SCRIBBLE_AMP + (i % SCRIBBLE_ROW_MOD) * SCRIBBLE_ROW_STEP
            x to y
        },
    )

    /** Sample per-board tag assignments covering multi-tag overflow (`+n`) and Unicode labels. */
    fun sampleBoardTags(firstBoard: BoardId, secondBoard: BoardId? = null): Map<BoardId, Set<String>> = buildMap {
        put(firstBoard, linkedSetOf("Math", "Grade 8", "Revision", "Term 1"))
        if (secondBoard != null) {
            put(secondBoard, linkedSetOf("Science", "गणित"))
        }
    }

    private fun samplePolygon(vertices: List<Pair<Double, Double>>, stepsPerEdge: Int): List<Pair<Double, Double>> =
        buildList {
            for (i in 0 until vertices.size - 1) {
                val (x0, y0) = vertices[i]
                val (x1, y1) = vertices[i + 1]
                for (s in 0 until stepsPerEdge) {
                    val t = s.toDouble() / stepsPerEdge
                    add((x0 + t * (x1 - x0)) to (y0 + t * (y1 - y0)))
                }
            }
            add(vertices.last())
        }

    private fun strokeFromCoords(
        id: ElementId,
        coords: List<Pair<Double, Double>>,
        color: ColorToken = ColorToken("ink.default"),
        size: Double = DEFAULT_FIXTURE_STROKE_SIZE,
    ): Element.Stroke {
        val minX = coords.minOf { it.first }
        val minY = coords.minOf { it.second }
        val maxX = coords.maxOf { it.first }
        val maxY = coords.maxOf { it.second }
        return Element.Stroke(
            id = id,
            bounds = Bounds(minX, minY, max(0.0, maxX - minX), max(0.0, maxY - minY)),
            brush = Brush(BrushFamily.PEN, size, color),
            points = coords.mapIndexed { i, (x, y) -> StrokePoint(x = x, y = y, t = i * SAMPLE_TIME_STEP_MS) },
        )
    }
}
