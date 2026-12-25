package com.chalkmate.core.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Kotlin helpers for element rotation angles and coordinate transforms (`RT1`, `S14-02`).
 * Angles follow `canvas-ops` (`contracts/canvas-ops.schema.json`): clockwise degrees in
 * `[-360.0, 360.0]` around the element's [Bounds] centre.
 */
object ElementRotation {
    private const val FULL_TURN_DEGREES: Double = 360.0
    private const val HALF_TURN_DEGREES: Double = 180.0
    private const val DEGREES_TO_RADIANS: Double = PI / HALF_TURN_DEGREES
    private const val ZERO_EPSILON: Double = 1e-6

    /** Returns `true` when [rotationDegrees] is `null` or effectively zero. */
    fun isZero(rotationDegrees: Double?): Boolean = rotationDegrees == null || abs(rotationDegrees) < ZERO_EPSILON

    /** Normalizes any finite angle in degrees into `(-180.0, 180.0]`, snapping tiny values to `0.0`. */
    fun normalizeDegrees(degrees: Double): Double {
        require(degrees.isFinite()) { "Rotation degrees must be finite, got $degrees" }
        var wrapped = degrees % FULL_TURN_DEGREES
        if (wrapped <= -HALF_TURN_DEGREES) wrapped += FULL_TURN_DEGREES
        if (wrapped > HALF_TURN_DEGREES) wrapped -= FULL_TURN_DEGREES
        return if (abs(wrapped) < ZERO_EPSILON) 0.0 else wrapped
    }

    /** Adds [deltaDegrees] to [current] (`null` treated as `0.0`) and normalizes into `(-180.0, 180.0]`. */
    fun rotatedAngle(current: Double?, deltaDegrees: Double): Double = normalizeDegrees((current ?: 0.0) + deltaDegrees)

    /** Returns a copy of [element] with updated [id] and [rotationDegrees]. */
    fun withRotation(element: Element, rotationDegrees: Double, id: ElementId = element.id): Element {
        val normalized = normalizeDegrees(rotationDegrees)
        return when (element) {
            is Element.Stroke -> element.copy(id = id, rotation = normalized)
            is Element.Text -> element.copy(id = id, rotation = normalized)
            is Element.Shape -> element.copy(id = id, rotation = normalized)
            is Element.Equation -> element.copy(id = id, rotation = normalized)
            is Element.Image -> element.copy(id = id, rotation = normalized)
        }
    }

    /**
     * Rotates `(px, py)` by [angleDegrees] clockwise in page coordinates (Y-down) around
     * [bounds]'s centre.
     */
    fun rotatePointAroundBoundsCenter(
        px: Double,
        py: Double,
        bounds: Bounds,
        angleDegrees: Double,
    ): Pair<Double, Double> {
        val cx = bounds.x + bounds.w / 2.0
        val cy = bounds.y + bounds.h / 2.0
        val rad = angleDegrees * DEGREES_TO_RADIANS
        val cosA = cos(rad)
        val sinA = sin(rad)
        val dx = px - cx
        val dy = py - cy
        return (cx + dx * cosA - dy * sinA) to (cy + dx * sinA + dy * cosA)
    }

    /** Maps a page-space point into an element's unrotated local coordinates for hit-testing. */
    fun inverseRotatePoint(px: Double, py: Double, bounds: Bounds, rotationDegrees: Double?): Pair<Double, Double> =
        if (isZero(rotationDegrees)) {
            px to py
        } else {
            rotatePointAroundBoundsCenter(px, py, bounds, -checkNotNull(rotationDegrees))
        }

    /** Returns the 4 corners of [bounds] rotated clockwise by [rotationDegrees] around its centre. */
    fun rotatedCorners(bounds: Bounds, rotationDegrees: Double?): List<StrokePoint> {
        val raw = listOf(
            bounds.x to bounds.y,
            (bounds.x + bounds.w) to bounds.y,
            (bounds.x + bounds.w) to (bounds.y + bounds.h),
            bounds.x to (bounds.y + bounds.h),
        )
        return if (isZero(rotationDegrees)) {
            raw.map { (x, y) -> StrokePoint(x, y, t = 0L) }
        } else {
            val angle = checkNotNull(rotationDegrees)
            raw.map { (x, y) ->
                val (rx, ry) = rotatePointAroundBoundsCenter(x, y, bounds, angle)
                StrokePoint(rx, ry, t = 0L)
            }
        }
    }
}
