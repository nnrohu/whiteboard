package com.chalkmate.core.ink.internal

import com.chalkmate.core.model.ShapeKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val ANGLE_SNAP_TOLERANCE_DEGREES = 5.5
private const val MIN_SNAP_LENGTH = 6.0
private const val FULL_CIRCLE_DEGREES = 360.0
private const val HALF_CIRCLE_DEGREES = 180.0
private const val DEGREES_PER_RADIAN = HALF_CIRCLE_DEGREES / PI
private const val RADIANS_PER_DEGREE = PI / HALF_CIRCLE_DEGREES

private val SNAP_TARGET_ANGLES_DEGREES: DoubleArray = doubleArrayOf(
    0.0, 15.0, 45.0, 90.0, 135.0, 165.0, 180.0, -165.0, -135.0, -90.0, -45.0, -15.0,
)

/**
 * Snaps dragged endpoints for [ShapeKind.LINE] and [ShapeKind.ARROW] when the angle is within
 * `±5.5°` of canonical classroom guides (`0°`, `15°`, `45°`, `90°`, and mirrored quadrants),
 * leaving freehand angles and other shapes untouched (`S22-06`).
 */
internal fun snapLineEndpoint(
    kind: ShapeKind,
    startX: Double,
    startY: Double,
    endX: Double,
    endY: Double,
): Pair<Double, Double> {
    val dx = endX - startX
    val dy = endY - startY
    val length = hypot(dx, dy)
    val isLine = kind == ShapeKind.LINE || kind == ShapeKind.ARROW
    val target = if (isLine && length >= MIN_SNAP_LENGTH) {
        val angleDeg = atan2(dy, dx) * DEGREES_PER_RADIAN
        SNAP_TARGET_ANGLES_DEGREES
            .minByOrNull { abs(shortestAngleDelta(angleDeg, it)) }
            ?.takeIf { abs(shortestAngleDelta(angleDeg, it)) <= ANGLE_SNAP_TOLERANCE_DEGREES }
    } else {
        null
    }
    return if (target == null) {
        endX to endY
    } else {
        val snappedRad = target * RADIANS_PER_DEGREE
        (startX + cos(snappedRad) * length) to (startY + sin(snappedRad) * length)
    }
}

private fun shortestAngleDelta(fromDeg: Double, toDeg: Double): Double {
    var diff = (toDeg - fromDeg) % FULL_CIRCLE_DEGREES
    if (diff > HALF_CIRCLE_DEGREES) diff -= FULL_CIRCLE_DEGREES
    if (diff < -HALF_CIRCLE_DEGREES) diff += FULL_CIRCLE_DEGREES
    return diff
}
