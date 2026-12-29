package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.StrokePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Interactive ephemeral drafting tools in the offline Geometry Box (`S23-02`). */
enum class GeometryToolKind {
    RULER,
    PROTRACTOR,
    PERIGON,
    COMPASS,
    SET_SQUARE,
}

/** Page-space state for the interactive Ruler straightedge (`1600×900` coordinates). */
data class RulerState(
    val centerX: Double = DEFAULT_CENTER_X,
    val centerY: Double = DEFAULT_CENTER_Y,
    val length: Double = DEFAULT_RULER_LENGTH,
    val angleDegrees: Double = 0.0,
) {
    init {
        require(length.isFinite() && length >= MIN_RULER_LENGTH) { "Ruler length must be >= $MIN_RULER_LENGTH" }
    }
}

/** Page-space state for the shared Protractor (`180°`) and Perigon (`360°`) angle tool. */
data class AngleToolState(
    val centerX: Double = DEFAULT_CENTER_X,
    val centerY: Double = DEFAULT_ANGLE_CENTER_Y,
    val radius: Double = DEFAULT_ANGLE_RADIUS,
    val baseAngleDegrees: Double = 0.0,
    val measureAngleDegrees: Double = DEFAULT_MEASURE_ANGLE_DEGREES,
    val isPerigon: Boolean = false,
) {
    init {
        require(radius.isFinite() && radius >= MIN_TOOL_RADIUS) { "Angle tool radius must be >= $MIN_TOOL_RADIUS" }
    }
}

/** Page-space state for the interactive Compass arc/circle tool. */
data class CompassState(
    val pivotX: Double = DEFAULT_CENTER_X,
    val pivotY: Double = DEFAULT_CENTER_Y,
    val radius: Double = DEFAULT_COMPASS_RADIUS,
    val startAngleDegrees: Double = 0.0,
    val sweepAngleDegrees: Double = FULL_CIRCLE_DEGREES,
) {
    init {
        require(radius.isFinite() && radius >= MIN_TOOL_RADIUS) { "Compass radius must be >= $MIN_TOOL_RADIUS" }
    }
}

/** Parameters describing an arc sampled into page-space [StrokePoint] coordinates (`S23-02`, `S24-03`). */
data class ArcSamplingSpec(
    val cx: Double,
    val cy: Double,
    val radius: Double,
    val startAngleDeg: Double,
    val sweepAngleDeg: Double,
    val stepDegrees: Double = DEFAULT_ARC_STEP_DEGREES,
)

/** Right-triangle presets supported by the offline Set Square drafting tool (`S24-04`). */
enum class SetSquarePreset {
    SQUARE_45,
    SQUARE_30_60,
}

/** Page-space state for the interactive Set Square right-triangle tool (`S24-04`). */
data class SetSquareState(
    val originX: Double = DEFAULT_CENTER_X,
    val originY: Double = DEFAULT_ANGLE_CENTER_Y,
    val baseLength: Double = DEFAULT_SET_SQUARE_BASE_LENGTH,
    val angleDegrees: Double = 0.0,
    val preset: SetSquarePreset = SetSquarePreset.SQUARE_45,
) {
    init {
        require(baseLength.isFinite() && baseLength >= MIN_SET_SQUARE_BASE_LENGTH) {
            "Set square base length must be >= $MIN_SET_SQUARE_BASE_LENGTH"
        }
    }
}

/** Combined ephemeral Geometry Box state held by the board screen (`S23-02`–`S23-04`, `S24-04`). */
data class GeometryToolboxState(
    val activeTool: GeometryToolKind? = null,
    val snapEnabled: Boolean = true,
    val ruler: RulerState = RulerState(),
    val angleTool: AngleToolState = AngleToolState(),
    val compass: CompassState = CompassState(),
    val setSquare: SetSquareState = SetSquareState(),
)

private const val DEFAULT_CENTER_X = 800.0
private const val DEFAULT_CENTER_Y = 450.0
private const val DEFAULT_ANGLE_CENTER_Y = 540.0
private const val DEFAULT_RULER_LENGTH = 600.0
private const val DEFAULT_ANGLE_RADIUS = 220.0
private const val DEFAULT_COMPASS_RADIUS = 180.0
private const val DEFAULT_SET_SQUARE_BASE_LENGTH = 320.0
private const val DEFAULT_MEASURE_ANGLE_DEGREES = 60.0
private const val MIN_RULER_LENGTH = 120.0
private const val MIN_SET_SQUARE_BASE_LENGTH = 80.0
private const val MIN_TOOL_RADIUS = 40.0
private const val RIGHT_ANGLE_DEGREES = 90
private const val HALF_RIGHT_ANGLE_DEGREES = 45
private const val ACUTE_30_DEGREES = 30
private const val ACUTE_60_DEGREES = 60
private const val SQRT_3 = 1.7320508075688772
private const val FULL_CIRCLE_DEGREES = 360.0
private const val HALF_CIRCLE_DEGREES = 180.0
private const val RADIANS_PER_DEGREE = PI / HALF_CIRCLE_DEGREES
private const val HALF_DIVISOR = 2.0
private const val MIN_ARC_STEP_DEGREES = 2.0
private const val DEFAULT_ARC_STEP_DEGREES = 6.0
private const val POINT_TIME_STEP_MS = 8L
private const val RULER_SNAP_TOLERANCE_DEGREES = 5.0
private val RULER_SNAP_ANGLES = doubleArrayOf(
    0.0, 15.0, 45.0, 90.0, 135.0, 165.0, 180.0, -165.0, -135.0, -90.0, -45.0, -15.0,
)

/**
 * Pure-Kotlin geometry calculations for the interactive Geometry Box (`S23-02`).
 * All committed coordinates are clamped inside `[0, Page.WIDTH] × [0, Page.HEIGHT]`.
 */
object GeometryToolboxMath {
    const val FULL_CIRCLE_THRESHOLD_DEGREES: Double = 359.5
    const val DEFAULT_SNAP_STEP_DEGREES: Double = 5.0

    /** Normalizes [degrees] to `[0.0, 360.0)`. */
    fun normalizeAngle360(degrees: Double): Double {
        val modded = degrees % FULL_CIRCLE_DEGREES
        return if (modded < 0.0) modded + FULL_CIRCLE_DEGREES else modded
    }

    /** Normalizes [degrees] to `[-180.0, 180.0]`. */
    fun normalizeAngleSigned(degrees: Double): Double {
        var norm = degrees % FULL_CIRCLE_DEGREES
        if (norm > HALF_CIRCLE_DEGREES) norm -= FULL_CIRCLE_DEGREES
        if (norm < -HALF_CIRCLE_DEGREES) norm += FULL_CIRCLE_DEGREES
        return norm
    }

    /** Snaps [degrees] to the nearest multiple of [stepDegrees] when [enabled] is true. */
    fun snapAngle(degrees: Double, stepDegrees: Double = DEFAULT_SNAP_STEP_DEGREES, enabled: Boolean = true): Double =
        if (!enabled || stepDegrees <= 0.0) {
            degrees
        } else {
            (degrees / stepDegrees).roundToInt() * stepDegrees
        }

    /** Snaps a ruler rotation near canonical classroom guide angles (`0°/15°/45°/90°` multiples). */
    fun snapRulerAngle(degrees: Double, toleranceDegrees: Double = RULER_SNAP_TOLERANCE_DEGREES): Double {
        val signed = normalizeAngleSigned(degrees)
        return RULER_SNAP_ANGLES
            .minByOrNull { abs(normalizeAngleSigned(it - signed)) }
            ?.takeIf { abs(normalizeAngleSigned(it - signed)) <= toleranceDegrees }
            ?: signed
    }

    /** Clamped start and end page-space points along the top edge of [state]. */
    fun rulerEndpoints(state: RulerState): Pair<Pair<Double, Double>, Pair<Double, Double>> {
        val rad = state.angleDegrees * RADIANS_PER_DEGREE
        val half = state.length / HALF_DIVISOR
        val dx = cos(rad) * half
        val dy = sin(rad) * half
        return clampPoint(state.centerX - dx, state.centerY - dy) to
            clampPoint(state.centerX + dx, state.centerY + dy)
    }

    /** Projects an arbitrary point `(x, y)` onto the clamped segment of [state]. */
    fun projectOntoRulerEdge(x: Double, y: Double, state: RulerState): Pair<Double, Double> {
        val rad = state.angleDegrees * RADIANS_PER_DEGREE
        val ux = cos(rad)
        val uy = sin(rad)
        val half = state.length / HALF_DIVISOR
        val along = ((x - state.centerX) * ux + (y - state.centerY) * uy).coerceIn(-half, half)
        return clampPoint(state.centerX + ux * along, state.centerY + uy * along)
    }

    /** Returns the teacher-facing readout angle (`0..180` for Protractor, `0..360` for Perigon). */
    fun angleDisplayDegrees(state: AngleToolState): Double = if (state.isPerigon) {
        normalizeAngle360(state.measureAngleDegrees)
    } else {
        state.measureAngleDegrees.coerceIn(0.0, HALF_CIRCLE_DEGREES)
    }

    /** Returns clamped outer endpoints `(baseRayEnd, measureRayEnd)` for [state]. */
    fun angleRayEndpoints(state: AngleToolState): Pair<Pair<Double, Double>, Pair<Double, Double>> {
        val baseRad = state.baseAngleDegrees * RADIANS_PER_DEGREE
        val measureDeg = angleDisplayDegrees(state)
        val endRad = (state.baseAngleDegrees - measureDeg) * RADIANS_PER_DEGREE
        val baseEnd = clampPoint(
            state.centerX + cos(baseRad) * state.radius,
            state.centerY + sin(baseRad) * state.radius,
        )
        val measureEnd = clampPoint(
            state.centerX + cos(endRad) * state.radius,
            state.centerY + sin(endRad) * state.radius,
        )
        return baseEnd to measureEnd
    }

    /** Samples an arc described by [spec] with positive sweeps going counter-clockwise in math space. */
    fun sampleArcPoints(spec: ArcSamplingSpec): List<StrokePoint> {
        val safeStep = spec.stepDegrees.coerceAtLeast(MIN_ARC_STEP_DEGREES)
        val segments = (abs(spec.sweepAngleDeg) / safeStep).roundToInt().coerceAtLeast(1)
        return (0..segments).map { idx ->
            val fraction = idx.toDouble() / segments.toDouble()
            val rad = (spec.startAngleDeg - spec.sweepAngleDeg * fraction) * RADIANS_PER_DEGREE
            val (px, py) = clampPoint(spec.cx + cos(rad) * spec.radius, spec.cy + sin(rad) * spec.radius)
            StrokePoint(x = px, y = py, p = 0.5, t = idx * POINT_TIME_STEP_MS)
        }
    }

    /** Computes a clamped bounding box for a circle centered at `(cx, cy)` inside `1600×900`. */
    fun clampCircleBounds(cx: Double, cy: Double, radius: Double): Bounds {
        val maxDiameter = minOf(Page.WIDTH, Page.HEIGHT)
        val diameter = (radius * HALF_DIVISOR).coerceIn(1.0, maxDiameter)
        val left = (cx - diameter / HALF_DIVISOR).coerceIn(0.0, Page.WIDTH - diameter)
        val top = (cy - diameter / HALF_DIVISOR).coerceIn(0.0, Page.HEIGHT - diameter)
        return Bounds(x = left, y = top, w = diameter, h = diameter)
    }

    /** Clamps a single page-space coordinate pair inside `[0, Page.WIDTH] × [0, Page.HEIGHT]`. */
    fun clampPoint(x: Double, y: Double): Pair<Double, Double> =
        x.coerceIn(0.0, Page.WIDTH) to y.coerceIn(0.0, Page.HEIGHT)
}

/** Pure-Kotlin geometry calculations for the interactive Set Square right-triangle tool (`S24-04`). */
object SetSquareMath {
    /** Computes clamped `(rightVertex, baseVertex, perpVertex)` page-space points for [state]. */
    fun vertices(state: SetSquareState): Triple<Pair<Double, Double>, Pair<Double, Double>, Pair<Double, Double>> {
        val rad = state.angleDegrees * RADIANS_PER_DEGREE
        val height = height(state)
        val rightVertex = GeometryToolboxMath.clampPoint(state.originX, state.originY)
        val baseVertex = GeometryToolboxMath.clampPoint(
            state.originX + cos(rad) * state.baseLength,
            state.originY + sin(rad) * state.baseLength,
        )
        val perpVertex = GeometryToolboxMath.clampPoint(
            state.originX + sin(rad) * height,
            state.originY - cos(rad) * height,
        )
        return Triple(rightVertex, baseVertex, perpVertex)
    }

    /** Returns the perpendicular leg length for [state]. */
    fun height(state: SetSquareState): Double = when (state.preset) {
        SetSquarePreset.SQUARE_45 -> state.baseLength
        SetSquarePreset.SQUARE_30_60 -> state.baseLength / SQRT_3
    }

    /** Returns interior angles `(right, baseVertex, perpVertex)` in degrees for [preset]. */
    fun angles(preset: SetSquarePreset): Triple<Int, Int, Int> = when (preset) {
        SetSquarePreset.SQUARE_45 -> Triple(RIGHT_ANGLE_DEGREES, HALF_RIGHT_ANGLE_DEGREES, HALF_RIGHT_ANGLE_DEGREES)
        SetSquarePreset.SQUARE_30_60 -> Triple(RIGHT_ANGLE_DEGREES, ACUTE_30_DEGREES, ACUTE_60_DEGREES)
    }
}

/** Computes axis-aligned [Bounds] containing all [points]. */
internal fun boundsForGeometryPoints(points: List<StrokePoint>): Bounds {
    val minX = points.minOf { it.x }
    val maxX = points.maxOf { it.x }
    val minY = points.minOf { it.y }
    val maxY = points.maxOf { it.y }
    return Bounds(x = minX, y = minY, w = (maxX - minX).coerceAtLeast(0.0), h = (maxY - minY).coerceAtLeast(0.0))
}
