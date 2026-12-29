package com.chalkmate.core.ink.internal

import com.chalkmate.core.ink.api.GeometryOverlayState
import com.chalkmate.core.ink.api.GeometryOverlayTool
import com.chalkmate.core.model.Page
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val UNITS_PER_CM: Double = 100.0
internal const val HANDLE_HIT_RADIUS_UNITS: Double = 52.0
internal const val RULER_HALF_WIDTH_UNITS: Double = 46.0
internal const val MIN_RULER_LENGTH_UNITS: Double = 120.0
internal const val MAX_RULER_LENGTH_UNITS: Double = 1400.0
internal const val MIN_RADIUS_UNITS: Double = 40.0
internal const val MAX_RADIUS_UNITS: Double = 420.0
private const val GEOMETRY_FULL_CIRCLE_DEGREES: Double = 360.0
private const val GEOMETRY_HALF_CIRCLE_DEGREES: Double = 180.0
private const val FULL_CIRCLE_THRESHOLD: Double = 359.5
private const val RADIANS_PER_DEGREE: Double = PI / GEOMETRY_HALF_CIRCLE_DEGREES
private const val DEGREES_PER_RADIAN: Double = GEOMETRY_HALF_CIRCLE_DEGREES / PI
private const val SNAP_STEP_DEGREES: Double = 5.0
private const val RULER_SNAP_TOLERANCE: Double = 5.0
private const val MIN_COMPASS_SWEEP: Double = 15.0
private const val HALF_DIVISOR: Double = 2.0
private const val COMPASS_SWEEP_SNAP_THRESHOLD: Double = 352.0
private val RULER_CANONICAL_ANGLES = doubleArrayOf(
    0.0, 15.0, 45.0, 90.0, 135.0, 165.0, 180.0, -165.0, -135.0, -90.0, -45.0, -15.0,
)

internal enum class GeometryDragHandle {
    NONE,
    BODY,
    PRIMARY_KNOB,
    SECONDARY_KNOB,
}

/** Sampled page-space drag position and delta from the previous pointer event (`S23-03`, `S24-03`). */
internal data class GeometryDragSample(val pageX: Double, val pageY: Double, val deltaX: Double, val deltaY: Double)

/** Pure hit-test, drag, and live calculation readout helpers for `InkGeometryOverlay` (`S23-03`). */
internal object GeometryOverlayMath {
    fun hitTestHandle(state: GeometryOverlayState, pageX: Double, pageY: Double): GeometryDragHandle =
        when (state.tool) {
            GeometryOverlayTool.RULER -> hitTestRuler(state, pageX, pageY)
            GeometryOverlayTool.PROTRACTOR, GeometryOverlayTool.PERIGON -> hitTestAngleTool(state, pageX, pageY)
            GeometryOverlayTool.COMPASS -> hitTestCompass(state, pageX, pageY)
            GeometryOverlayTool.SET_SQUARE -> SetSquareOverlayMath.hitTestHandle(state, pageX, pageY)
        }

    fun applyDrag(
        state: GeometryOverlayState,
        handle: GeometryDragHandle,
        sample: GeometryDragSample,
    ): GeometryOverlayState = if (state.tool == GeometryOverlayTool.SET_SQUARE) {
        SetSquareOverlayMath.applyDrag(state, handle, sample)
    } else {
        when (handle) {
            GeometryDragHandle.NONE -> state

            GeometryDragHandle.BODY -> state.copy(
                centerX = (state.centerX + sample.deltaX).coerceIn(0.0, Page.WIDTH),
                centerY = (state.centerY + sample.deltaY).coerceIn(0.0, Page.HEIGHT),
            )

            GeometryDragHandle.PRIMARY_KNOB -> applyPrimaryKnobDrag(state, sample.pageX, sample.pageY)

            GeometryDragHandle.SECONDARY_KNOB -> applySecondaryKnobDrag(state, sample.pageX, sample.pageY)
        }
    }

    /** Formats the primary live readout badge displayed directly on the active drafting tool. */
    fun formatReadout(state: GeometryOverlayState): String = when (state.tool) {
        GeometryOverlayTool.RULER -> {
            val lengthCm = fmt(state.primarySize / UNITS_PER_CM)
            val angleDeg = normalizeSigned(state.primaryAngleDegrees).roundToInt()
            "L = $lengthCm cm · $angleDeg°"
        }

        GeometryOverlayTool.PROTRACTOR, GeometryOverlayTool.PERIGON -> {
            val deg = displayAngleDegrees(state)
            val rad = fmt2(deg * RADIANS_PER_DEGREE)
            val radiusCm = fmt(state.primarySize / UNITS_PER_CM)
            "θ = ${deg.roundToInt()}° · $rad rad · r = $radiusCm cm"
        }

        GeometryOverlayTool.COMPASS -> {
            val rCm = state.primarySize / UNITS_PER_CM
            val sweep = state.secondaryAngleDegrees.coerceIn(MIN_COMPASS_SWEEP, GEOMETRY_FULL_CIRCLE_DEGREES)
            if (sweep >= FULL_CIRCLE_THRESHOLD) {
                "r = ${fmt(rCm)} cm · d = ${fmt(rCm * HALF_DIVISOR)} cm · C = ${fmt(HALF_DIVISOR * PI * rCm)} cm"
            } else {
                val arcLen = rCm * (sweep * RADIANS_PER_DEGREE)
                "r = ${fmt(rCm)} cm · θ = ${sweep.roundToInt()}° · s = ${fmt(arcLen)} cm"
            }
        }

        GeometryOverlayTool.SET_SQUARE -> SetSquareOverlayMath.formatReadout(state)
    }

    fun rulerEndPoint(state: GeometryOverlayState): Pair<Double, Double> {
        val rad = state.primaryAngleDegrees * RADIANS_PER_DEGREE
        val half = state.primarySize / HALF_DIVISOR
        return (state.centerX + cos(rad) * half) to (state.centerY + sin(rad) * half)
    }

    fun angleEndPoint(state: GeometryOverlayState, degreesOffset: Double): Pair<Double, Double> {
        val rad = (state.primaryAngleDegrees - degreesOffset) * RADIANS_PER_DEGREE
        return (state.centerX + cos(rad) * state.primarySize) to (state.centerY + sin(rad) * state.primarySize)
    }

    fun compassHandlePoint(state: GeometryOverlayState, angleDeg: Double): Pair<Double, Double> {
        val rad = angleDeg * RADIANS_PER_DEGREE
        return (state.centerX + cos(rad) * state.primarySize) to (state.centerY + sin(rad) * state.primarySize)
    }

    fun displayAngleDegrees(state: GeometryOverlayState): Double = if (state.tool == GeometryOverlayTool.PERIGON) {
        normalize360(state.secondaryAngleDegrees)
    } else {
        state.secondaryAngleDegrees.coerceIn(0.0, GEOMETRY_HALF_CIRCLE_DEGREES)
    }
}

private fun hitTestRuler(state: GeometryOverlayState, pageX: Double, pageY: Double): GeometryDragHandle {
    val (endX, endY) = GeometryOverlayMath.rulerEndPoint(state)
    if (hypot(pageX - endX, pageY - endY) <= HANDLE_HIT_RADIUS_UNITS) return GeometryDragHandle.PRIMARY_KNOB
    val rad = state.primaryAngleDegrees * RADIANS_PER_DEGREE
    val dx = pageX - state.centerX
    val dy = pageY - state.centerY
    val along = dx * cos(rad) + dy * sin(rad)
    val perp = -dx * sin(rad) + dy * cos(rad)
    val onBody = abs(along) <= state.primarySize / HALF_DIVISOR &&
        perp in -HANDLE_HIT_RADIUS_UNITS..(RULER_HALF_WIDTH_UNITS * HALF_DIVISOR)
    return if (onBody) GeometryDragHandle.BODY else GeometryDragHandle.NONE
}

private fun hitTestAngleTool(state: GeometryOverlayState, pageX: Double, pageY: Double): GeometryDragHandle {
    val deg = GeometryOverlayMath.displayAngleDegrees(state)
    val (armX, armY) = GeometryOverlayMath.angleEndPoint(state, deg)
    return when {
        hypot(pageX - armX, pageY - armY) <= HANDLE_HIT_RADIUS_UNITS -> GeometryDragHandle.PRIMARY_KNOB
        hypot(pageX - state.centerX, pageY - state.centerY) <= state.primarySize -> GeometryDragHandle.BODY
        else -> GeometryDragHandle.NONE
    }
}

private fun hitTestCompass(state: GeometryOverlayState, pageX: Double, pageY: Double): GeometryDragHandle {
    val (pencilX, pencilY) = GeometryOverlayMath.compassHandlePoint(state, state.primaryAngleDegrees)
    val sweepEndDeg = state.primaryAngleDegrees - state.secondaryAngleDegrees
    val (sweepX, sweepY) = GeometryOverlayMath.compassHandlePoint(state, sweepEndDeg)
    val nearCenter = hypot(pageX - state.centerX, pageY - state.centerY) <= HANDLE_HIT_RADIUS_UNITS
    val nearPencil = hypot(pageX - pencilX, pageY - pencilY) <= HANDLE_HIT_RADIUS_UNITS
    val nearSweep = state.secondaryAngleDegrees < FULL_CIRCLE_THRESHOLD &&
        hypot(pageX - sweepX, pageY - sweepY) <= HANDLE_HIT_RADIUS_UNITS
    return when {
        nearSweep -> GeometryDragHandle.SECONDARY_KNOB
        nearPencil -> GeometryDragHandle.PRIMARY_KNOB
        nearCenter -> GeometryDragHandle.BODY
        else -> GeometryDragHandle.NONE
    }
}

private fun applyPrimaryKnobDrag(state: GeometryOverlayState, pageX: Double, pageY: Double): GeometryOverlayState {
    val dx = pageX - state.centerX
    val dy = pageY - state.centerY
    val dist = hypot(dx, dy)
    val rawDeg = atan2(dy, dx) * DEGREES_PER_RADIAN
    return when (state.tool) {
        GeometryOverlayTool.RULER -> {
            val snappedAngle = if (state.snapEnabled) snapRulerAngle(rawDeg) else normalizeSigned(rawDeg)
            state.copy(
                primarySize = (dist * HALF_DIVISOR).coerceIn(MIN_RULER_LENGTH_UNITS, MAX_RULER_LENGTH_UNITS),
                primaryAngleDegrees = snappedAngle,
            )
        }

        GeometryOverlayTool.PROTRACTOR, GeometryOverlayTool.PERIGON -> {
            val rawMeasure = normalize360(state.primaryAngleDegrees - rawDeg)
            val snapped = if (state.snapEnabled) snapStep(rawMeasure) else rawMeasure
            val clamped = if (state.tool == GeometryOverlayTool.PERIGON) {
                normalize360(snapped)
            } else {
                snapped.coerceIn(0.0, GEOMETRY_HALF_CIRCLE_DEGREES)
            }
            state.copy(
                primarySize = dist.coerceIn(MIN_RADIUS_UNITS * HALF_DIVISOR, MAX_RADIUS_UNITS),
                secondaryAngleDegrees = clamped,
            )
        }

        GeometryOverlayTool.COMPASS -> state.copy(
            primarySize = dist.coerceIn(MIN_RADIUS_UNITS, MAX_RADIUS_UNITS),
            primaryAngleDegrees = if (state.snapEnabled) snapStep(rawDeg) else rawDeg,
        )

        GeometryOverlayTool.SET_SQUARE -> state
    }
}

private fun applySecondaryKnobDrag(state: GeometryOverlayState, pageX: Double, pageY: Double): GeometryOverlayState {
    if (state.tool != GeometryOverlayTool.COMPASS) return state
    val rawDeg = atan2(pageY - state.centerY, pageX - state.centerX) * DEGREES_PER_RADIAN
    val rawSweep = normalize360(state.primaryAngleDegrees - rawDeg)
    val snapped = if (state.snapEnabled) snapStep(rawSweep) else rawSweep
    val finalSweep = if (snapped >= COMPASS_SWEEP_SNAP_THRESHOLD) {
        GEOMETRY_FULL_CIRCLE_DEGREES
    } else {
        snapped.coerceIn(MIN_COMPASS_SWEEP, GEOMETRY_FULL_CIRCLE_DEGREES)
    }
    return state.copy(secondaryAngleDegrees = finalSweep)
}

private fun snapStep(degrees: Double): Double = (degrees / SNAP_STEP_DEGREES).roundToInt() * SNAP_STEP_DEGREES

private fun snapRulerAngle(degrees: Double): Double {
    val signed = normalizeSigned(degrees)
    return RULER_CANONICAL_ANGLES
        .minByOrNull { abs(normalizeSigned(it - signed)) }
        ?.takeIf { abs(normalizeSigned(it - signed)) <= RULER_SNAP_TOLERANCE }
        ?: signed
}

private fun normalize360(degrees: Double): Double {
    val modded = degrees % GEOMETRY_FULL_CIRCLE_DEGREES
    return if (modded < 0.0) modded + GEOMETRY_FULL_CIRCLE_DEGREES else modded
}

private fun normalizeSigned(degrees: Double): Double {
    var norm = degrees % GEOMETRY_FULL_CIRCLE_DEGREES
    if (norm > GEOMETRY_HALF_CIRCLE_DEGREES) norm -= GEOMETRY_FULL_CIRCLE_DEGREES
    if (norm < -GEOMETRY_HALF_CIRCLE_DEGREES) norm += GEOMETRY_FULL_CIRCLE_DEGREES
    return norm
}

private fun fmt(value: Double): String = String.format(Locale.US, "%.1f", value)
private fun fmt2(value: Double): String = String.format(Locale.US, "%.2f", value)
