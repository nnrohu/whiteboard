package com.chalkmate.core.domain.internal

import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Page
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private const val HALF: Double = 0.5
private const val TWO: Double = 2.0
private const val MIN_DENOM: Double = 1e-6
private const val CLOSED_GAP_MAX_ABS: Double = 48.0
private const val CLOSED_GAP_MAX_SPAN_RATIO: Double = 0.35
private const val CLOSED_GAP_MAX_PERIMETER_RATIO: Double = 0.25
private const val ARROW_MAX_BACK_ANGLE_DEG: Double = 85.0
private const val MIN_ARROW_HEAD_LENGTH: Double = 12.0
private const val RAD_TO_DEG: Double = 180.0 / Math.PI
private const val CORNER_RDP_EPSILON: Double = 0.11
private const val MIN_CLOSED_POINTS: Int = 4
private const val MIN_POLYGON_POINTS: Int = 3

internal data class Point2D(val x: Double, val y: Double)

internal object ShapeGeometry {
    fun deduplicateConsecutive(points: List<Point2D>): List<Point2D> {
        if (points.isEmpty()) return emptyList()
        val result = ArrayList<Point2D>(points.size)
        result += points.first()
        for (i in 1 until points.size) {
            if (distance(result.last(), points[i]) > MIN_DENOM) result += points[i]
        }
        return result
    }

    fun isClosedLoop(points: List<Point2D>, bbox: Bounds, pathLength: Double): Boolean {
        val span = max(bbox.w, bbox.h)
        val gap = distance(points.first(), points.last())
        val gapLimit = max(CLOSED_GAP_MAX_ABS, span * CLOSED_GAP_MAX_SPAN_RATIO)
        return gap <= gapLimit && gap <= pathLength * CLOSED_GAP_MAX_PERIMETER_RATIO
    }

    fun tailAnglesBackTowardStart(start: Point2D, tip: Point2D, tail: List<Point2D>): Boolean {
        val backX = start.x - tip.x
        val backY = start.y - tip.y
        val backLen = hypot(backX, backY)
        if (backLen <= MIN_DENOM) return false
        var sawBackWing = false
        for (i in 1 until tail.size) {
            val dx = tail[i].x - tip.x
            val dy = tail[i].y - tip.y
            val len = hypot(dx, dy)
            if (len < MIN_ARROW_HEAD_LENGTH * HALF) continue
            val cos = ((dx * backX + dy * backY) / (len * backLen)).coerceIn(-1.0, 1.0)
            if (acos(cos) * RAD_TO_DEG <= ARROW_MAX_BACK_ANGLE_DEG) sawBackWing = true
        }
        return sawBackWing
    }

    fun computeBounds(points: List<Point2D>): Bounds {
        var minX = Double.POSITIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY
        for (p in points) {
            minX = min(minX, p.x)
            minY = min(minY, p.y)
            maxX = max(maxX, p.x)
            maxY = max(maxY, p.y)
        }
        return Bounds(minX, minY, max(0.0, maxX - minX), max(0.0, maxY - minY))
    }

    fun boundsFromEndpoints(a: Point2D, b: Point2D): Bounds = clampBoundsToPage(
        Bounds(min(a.x, b.x), min(a.y, b.y), abs(b.x - a.x), abs(b.y - a.y)),
    )

    fun clampBoundsToPage(bounds: Bounds): Bounds {
        val left = bounds.x.coerceIn(0.0, Page.WIDTH)
        val top = bounds.y.coerceIn(0.0, Page.HEIGHT)
        val right = (bounds.x + bounds.w).coerceIn(left, Page.WIDTH)
        val bottom = (bounds.y + bounds.h).coerceIn(top, Page.HEIGHT)
        return Bounds(left, top, right - left, bottom - top)
    }

    fun distance(a: Point2D, b: Point2D): Double = hypot(b.x - a.x, b.y - a.y)

    fun polylineLength(points: List<Point2D>): Double {
        var total = 0.0
        for (i in 1 until points.size) total += distance(points[i - 1], points[i])
        return total
    }

    fun maxDistanceToSegment(points: List<Point2D>, a: Point2D, b: Point2D): Double =
        points.maxOfOrNull { pointToSegmentDistance(it, a, b) } ?: 0.0

    fun pointToSegmentDistance(p: Point2D, a: Point2D, b: Point2D): Double {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lenSq = dx * dx + dy * dy
        return if (lenSq <= MIN_DENOM) {
            distance(p, a)
        } else {
            val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0.0, 1.0)
            hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
        }
    }
}

internal object ClosedShapeMetrics {
    fun resampleClosed(closed: List<Point2D>, perimeter: Double, count: Int): List<Point2D> {
        val step = perimeter / count
        val out = ArrayList<Point2D>(count)
        out += closed.first()
        var accumulated = 0.0
        var segIdx = 0
        var prev = closed.first()
        while (out.size < count && segIdx < closed.size - 1) {
            val next = closed[segIdx + 1]
            val segLen = ShapeGeometry.distance(prev, next)
            if (accumulated + segLen >= step && segLen > MIN_DENOM) {
                val ratio = (step - accumulated) / segLen
                val sampled = Point2D(prev.x + ratio * (next.x - prev.x), prev.y + ratio * (next.y - prev.y))
                out += sampled
                prev = sampled
                accumulated = 0.0
            } else {
                accumulated += segLen
                prev = next
                segIdx++
            }
        }
        while (out.size < count) out += closed.last()
        return out
    }

    fun totalAbsoluteTurn(loop: List<Point2D>): Double {
        if (loop.size < MIN_POLYGON_POINTS) return 0.0
        var total = 0.0
        for (i in loop.indices) {
            val a = loop[i]
            val b = loop[(i + 1) % loop.size]
            val c = loop[(i + 2) % loop.size]
            val v1x = b.x - a.x
            val v1y = b.y - a.y
            val v2x = c.x - b.x
            val v2y = c.y - b.y
            val denom = hypot(v1x, v1y) * hypot(v2x, v2y)
            if (denom > MIN_DENOM) {
                total += acos(((v1x * v2x + v1y * v2y) / denom).coerceIn(-1.0, 1.0))
            }
        }
        return total
    }

    fun polygonArea(loop: List<Point2D>): Double {
        var sum = 0.0
        for (i in loop.indices) {
            val a = loop[i]
            val b = loop[(i + 1) % loop.size]
            sum += a.x * b.y - b.x * a.y
        }
        return abs(sum) * HALF
    }

    fun meanDistanceToRectangle(normalized: List<Point2D>): Double =
        normalized.sumOf { p -> minOf(p.x, 1.0 - p.x, p.y, 1.0 - p.y) } / normalized.size

    fun meanDistanceToEllipse(normalized: List<Point2D>): Double = normalized.sumOf { p ->
        val dx = (p.x - HALF) * TWO
        val dy = (p.y - HALF) * TWO
        abs(hypot(dx, dy) - 1.0) * HALF
    } / normalized.size

    fun meanDistanceToUprightTriangle(normalized: List<Point2D>): Double {
        val top = Point2D(HALF, 0.0)
        val bottomRight = Point2D(1.0, 1.0)
        val bottomLeft = Point2D(0.0, 1.0)
        return normalized.sumOf { p ->
            minOf(
                ShapeGeometry.pointToSegmentDistance(p, top, bottomRight),
                ShapeGeometry.pointToSegmentDistance(p, bottomRight, bottomLeft),
                ShapeGeometry.pointToSegmentDistance(p, bottomLeft, top),
            )
        } / normalized.size
    }

    fun simplifyClosedCorners(normalized: List<Point2D>): Int {
        val farthestIdx = if (normalized.size < MIN_CLOSED_POINTS) {
            0
        } else {
            normalized.indices.maxByOrNull { ShapeGeometry.distance(normalized.first(), normalized[it]) } ?: 0
        }
        return if (farthestIdx == 0) {
            0
        } else {
            val part1 = rdp(normalized.subList(0, farthestIdx + 1), CORNER_RDP_EPSILON)
            val part2 = rdp(normalized.subList(farthestIdx, normalized.size) + normalized.first(), CORNER_RDP_EPSILON)
            (part1.dropLast(1) + part2.dropLast(1)).size
        }
    }

    private fun rdp(points: List<Point2D>, epsilon: Double): List<Point2D> {
        if (points.size <= 2) return points
        var maxDist = -1.0
        var splitIdx = 0
        for (i in 1 until points.size - 1) {
            val d = ShapeGeometry.pointToSegmentDistance(points[i], points.first(), points.last())
            if (d > maxDist) {
                maxDist = d
                splitIdx = i
            }
        }
        return if (maxDist > epsilon) {
            val left = rdp(points.subList(0, splitIdx + 1), epsilon)
            val right = rdp(points.subList(splitIdx, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(points.first(), points.last())
        }
    }
}
