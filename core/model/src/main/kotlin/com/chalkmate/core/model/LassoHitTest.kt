package com.chalkmate.core.model

import kotlin.math.abs

/**
 * Pure-Kotlin lasso selection hit-testing against a closed polygon in page units (spec `LS1`, Q1).
 *
 * Selects any [Element.Stroke] with at least one sampled point inside (or on the boundary of) the
 * closed lasso polygon, or any consecutive stroke segment intersecting a polygon edge. Non-stroke
 * elements are ignored.
 */
object LassoHitTest {
    private const val MIN_POLYGON_POINTS: Int = 3
    private const val EPSILON: Double = 1e-9

    /**
     * Returns the IDs of all [Element.Stroke] items in [elements] selected by the closed [polygon],
     * preserving input order. Returns an empty list when [polygon] has fewer than 3 points.
     */
    fun selectStrokes(elements: List<Element>, polygon: List<StrokePoint>): List<ElementId> {
        if (polygon.size < MIN_POLYGON_POINTS || elements.isEmpty()) return emptyList()
        return buildList {
            for (element in elements) {
                if (element is Element.Stroke && strokeMatchesPolygon(element, polygon)) {
                    add(element.id)
                }
            }
        }
    }

    private fun strokeMatchesPolygon(stroke: Element.Stroke, polygon: List<StrokePoint>): Boolean {
        val points = stroke.points
        return points.any { isPointInPolygon(it, polygon) } ||
            (0 until points.lastIndex).any { i -> segmentIntersectsPolygon(points[i], points[i + 1], polygon) }
    }

    private fun isPointInPolygon(point: StrokePoint, polygon: List<StrokePoint>): Boolean {
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[j]
            if (isPointOnSegment(point, a, b)) return true
            val crossesY = (a.y > point.y) != (b.y > point.y)
            if (crossesY) {
                val intersectX = a.x + (point.y - a.y) * (b.x - a.x) / (b.y - a.y)
                if (point.x < intersectX) inside = !inside
            }
            j = i
        }
        return inside
    }

    private fun segmentIntersectsPolygon(start: StrokePoint, end: StrokePoint, polygon: List<StrokePoint>): Boolean {
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            if (segmentsIntersect(start, end, polygon[j], polygon[i])) return true
            j = i
        }
        return false
    }

    private fun segmentsIntersect(a: StrokePoint, b: StrokePoint, c: StrokePoint, d: StrokePoint): Boolean {
        val o1 = orientation(a, b, c)
        val o2 = orientation(a, b, d)
        val o3 = orientation(c, d, a)
        val o4 = orientation(c, d, b)
        val properCross = oppositeSigns(o1, o2) && oppositeSigns(o3, o4)
        return properCross ||
            (abs(o1) <= EPSILON && isPointOnSegment(c, a, b)) ||
            (abs(o2) <= EPSILON && isPointOnSegment(d, a, b)) ||
            (abs(o3) <= EPSILON && isPointOnSegment(a, c, d)) ||
            (abs(o4) <= EPSILON && isPointOnSegment(b, c, d))
    }

    private fun oppositeSigns(first: Double, second: Double): Boolean =
        (first > EPSILON && second < -EPSILON) || (first < -EPSILON && second > EPSILON)

    private fun orientation(a: StrokePoint, b: StrokePoint, c: StrokePoint): Double =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    private fun isPointOnSegment(point: StrokePoint, a: StrokePoint, b: StrokePoint): Boolean {
        if (abs(orientation(a, b, point)) > EPSILON) return false
        val inX = point.x in (minOf(a.x, b.x) - EPSILON)..(maxOf(a.x, b.x) + EPSILON)
        val inY = point.y in (minOf(a.y, b.y) - EPSILON)..(maxOf(a.y, b.y) + EPSILON)
        return inX && inY
    }
}
