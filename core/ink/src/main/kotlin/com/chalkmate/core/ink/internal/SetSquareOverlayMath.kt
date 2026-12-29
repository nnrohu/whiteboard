package com.chalkmate.core.ink.internal

import com.chalkmate.core.ink.api.GeometryOverlayState
import com.chalkmate.core.model.Page
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val SET_SQUARE_MIN_BASE_UNITS: Double = 80.0
internal const val SET_SQUARE_MAX_BASE_UNITS: Double = 800.0
private const val SET_SQUARE_FULL_CIRCLE: Double = 360.0
private const val SET_SQUARE_HALF_CIRCLE: Double = 180.0
private const val SET_SQUARE_RAD_PER_DEG: Double = PI / SET_SQUARE_HALF_CIRCLE
private const val SET_SQUARE_DEG_PER_RAD: Double = SET_SQUARE_HALF_CIRCLE / PI
private const val SET_SQUARE_SNAP_TOLERANCE: Double = 5.0
private const val SET_SQUARE_SQRT_3: Double = 1.7320508075688772
private const val SET_SQUARE_CENTROID_DIVISOR: Double = 3.0
private val SET_SQUARE_SNAP_ANGLES = doubleArrayOf(
    0.0, 15.0, 45.0, 90.0, 135.0, 165.0, 180.0, -165.0, -135.0, -90.0, -45.0, -15.0,
)

/**
 * Pure hit-test, drag, and live readout helpers for the ephemeral **Set Square** overlay
 * (`45°–45°–90°` when `secondaryAngleDegrees < 1.0`, `30°–60°–90°` otherwise) (`S24-05`).
 */
internal object SetSquareOverlayMath {
    fun is3060(state: GeometryOverlayState): Boolean = state.secondaryAngleDegrees >= 1.0

    fun height(state: GeometryOverlayState): Double =
        if (is3060(state)) state.primarySize / SET_SQUARE_SQRT_3 else state.primarySize

    fun vertices(
        state: GeometryOverlayState,
    ): Triple<Pair<Double, Double>, Pair<Double, Double>, Pair<Double, Double>> {
        val rad = state.primaryAngleDegrees * SET_SQUARE_RAD_PER_DEG
        val h = height(state)
        val right = state.centerX to state.centerY
        val base = (state.centerX + cos(rad) * state.primarySize) to (state.centerY + sin(rad) * state.primarySize)
        val perp = (state.centerX + sin(rad) * h) to (state.centerY - cos(rad) * h)
        return Triple(right, base, perp)
    }

    fun hitTestHandle(state: GeometryOverlayState, pageX: Double, pageY: Double): GeometryDragHandle {
        val (right, base, perp) = vertices(state)
        val nearKnob = hypot(pageX - base.first, pageY - base.second) <= HANDLE_HIT_RADIUS_UNITS
        return when {
            nearKnob -> GeometryDragHandle.PRIMARY_KNOB
            pointInTriangle(pageX, pageY, right, base, perp) -> GeometryDragHandle.BODY
            else -> GeometryDragHandle.NONE
        }
    }

    fun applyDrag(
        state: GeometryOverlayState,
        handle: GeometryDragHandle,
        sample: GeometryDragSample,
    ): GeometryOverlayState = when (handle) {
        GeometryDragHandle.NONE, GeometryDragHandle.SECONDARY_KNOB -> state

        GeometryDragHandle.BODY -> state.copy(
            centerX = (state.centerX + sample.deltaX).coerceIn(0.0, Page.WIDTH),
            centerY = (state.centerY + sample.deltaY).coerceIn(0.0, Page.HEIGHT),
        )

        GeometryDragHandle.PRIMARY_KNOB -> {
            val dx = sample.pageX - state.centerX
            val dy = sample.pageY - state.centerY
            val dist = hypot(dx, dy).coerceIn(SET_SQUARE_MIN_BASE_UNITS, SET_SQUARE_MAX_BASE_UNITS)
            val rawDeg = atan2(dy, dx) * SET_SQUARE_DEG_PER_RAD
            val angle = if (state.snapEnabled) snapCanonical(rawDeg) else normalizeSigned(rawDeg)
            state.copy(primarySize = dist, primaryAngleDegrees = angle)
        }
    }

    fun formatReadout(state: GeometryOverlayState): String {
        val baseCm = String.format(Locale.US, "%.1f", state.primarySize / UNITS_PER_CM)
        val heightCm = String.format(Locale.US, "%.1f", height(state) / UNITS_PER_CM)
        val preset = if (is3060(state)) "30°–60°–90°" else "45°–45°–90°"
        val deg = normalizeSigned(state.primaryAngleDegrees).roundToInt()
        return "$preset · b = $baseCm cm · h = $heightCm cm · $deg°"
    }

    fun centroid(
        right: Pair<Double, Double>,
        base: Pair<Double, Double>,
        perp: Pair<Double, Double>,
    ): Pair<Double, Double> = ((right.first + base.first + perp.first) / SET_SQUARE_CENTROID_DIVISOR) to
        ((right.second + base.second + perp.second) / SET_SQUARE_CENTROID_DIVISOR)

    private fun pointInTriangle(
        px: Double,
        py: Double,
        a: Pair<Double, Double>,
        b: Pair<Double, Double>,
        c: Pair<Double, Double>,
    ): Boolean {
        val d1 = cross(px, py, a.first, a.second, b.first, b.second)
        val d2 = cross(px, py, b.first, b.second, c.first, c.second)
        val d3 = cross(px, py, c.first, c.second, a.first, a.second)
        val hasNeg = d1 < 0.0 || d2 < 0.0 || d3 < 0.0
        val hasPos = d1 > 0.0 || d2 > 0.0 || d3 > 0.0
        return !(hasNeg && hasPos)
    }

    private fun cross(px: Double, py: Double, x1: Double, y1: Double, x2: Double, y2: Double): Double =
        (px - x2) * (y1 - y2) - (x1 - x2) * (py - y2)

    private fun snapCanonical(degrees: Double): Double {
        val signed = normalizeSigned(degrees)
        return SET_SQUARE_SNAP_ANGLES
            .minByOrNull { abs(normalizeSigned(it - signed)) }
            ?.takeIf { abs(normalizeSigned(it - signed)) <= SET_SQUARE_SNAP_TOLERANCE }
            ?: signed
    }

    private fun normalizeSigned(degrees: Double): Double {
        var norm = degrees % SET_SQUARE_FULL_CIRCLE
        if (norm > SET_SQUARE_HALF_CIRCLE) norm -= SET_SQUARE_FULL_CIRCLE
        if (norm < -SET_SQUARE_HALF_CIRCLE) norm += SET_SQUARE_FULL_CIRCLE
        return norm
    }
}
