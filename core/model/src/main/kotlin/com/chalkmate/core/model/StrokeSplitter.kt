package com.chalkmate.core.model

/**
 * Splits long raw stroke point lists into schema-compliant [Element.Stroke] parts of at most
 * [Element.Stroke.MAX_POINTS] points each (spec D7).
 *
 * Neighbouring parts share their boundary point so rendered strokes stay continuous with no visible
 * gap, keep the same [Brush], recompute tight per-part [Bounds], and rebase each part's timestamps
 * so every part begins at `t = 0`.
 */
object StrokeSplitter {
    private const val MIN_PART_LIMIT: Int = 2

    /** Returns the axis-aligned [Bounds] enclosing all [points] in page units. */
    fun computeBounds(points: List<StrokePoint>): Bounds {
        require(points.isNotEmpty()) { "Cannot compute bounds for an empty point list" }
        var minX = points[0].x
        var minY = points[0].y
        var maxX = minX
        var maxY = minY
        for (i in 1 until points.size) {
            val pt = points[i]
            if (pt.x < minX) minX = pt.x
            if (pt.y < minY) minY = pt.y
            if (pt.x > maxX) maxX = pt.x
            if (pt.y > maxY) maxY = pt.y
        }
        return Bounds(x = minX, y = minY, w = maxX - minX, h = maxY - minY)
    }

    /**
     * Splits [points] into one or more consecutive [Element.Stroke] parts of at most
     * [maxPointsPerPart] points using [idProvider] for each generated [ElementId].
     */
    fun split(
        brush: Brush,
        points: List<StrokePoint>,
        idProvider: () -> ElementId,
        rotation: Double? = null,
        maxPointsPerPart: Int = Element.Stroke.MAX_POINTS,
    ): List<Element.Stroke> {
        require(points.isNotEmpty()) { "Stroke must contain at least one point" }
        requireValidRotation(rotation)
        require(maxPointsPerPart in MIN_PART_LIMIT..Element.Stroke.MAX_POINTS) {
            "maxPointsPerPart must be in $MIN_PART_LIMIT..${Element.Stroke.MAX_POINTS}, got $maxPointsPerPart"
        }

        val parts = mutableListOf<Element.Stroke>()
        var start = 0
        while (true) {
            val endExclusive = minOf(start + maxPointsPerPart, points.size)
            val baseT = points[start].t
            val partPoints = ArrayList<StrokePoint>(endExclusive - start)
            for (i in start until endExclusive) {
                val pt = points[i]
                require(pt.t >= baseT) {
                    "Stroke point timestamps must be non-decreasing within a part: ${pt.t} < $baseT at index $i"
                }
                partPoints += pt.copy(t = pt.t - baseT)
            }
            parts += Element.Stroke(
                id = idProvider(),
                bounds = computeBounds(partPoints),
                brush = brush,
                points = partPoints,
                rotation = rotation,
            )
            if (endExclusive == points.size) break
            start = endExclusive - 1
        }
        return parts
    }
}
