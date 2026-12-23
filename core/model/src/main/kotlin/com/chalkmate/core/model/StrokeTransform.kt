package com.chalkmate.core.model

/** Translation vector in page units used when moving or duplicating lasso selections. */
data class PageDelta(val dx: Double, val dy: Double) {
    init {
        require(dx.isFinite() && dy.isFinite()) { "PageDelta must be finite: ($dx, $dy)" }
    }
}

/**
 * Pure-Kotlin geometry helpers for moving and duplicating lasso selections inside the fixed
 * `1600 x 900` page coordinate space (spec `LS2`, `LS3`, Q7).
 */
object StrokeTransform {
    const val DEFAULT_DUPLICATE_OFFSET: Double = 24.0

    /** Returns the axis-aligned union of all [elements]' bounds, or `null` if [elements] is empty. */
    fun combinedBounds(elements: List<Element>): Bounds? {
        if (elements.isEmpty()) return null
        val first = elements[0].bounds
        var minX = first.x
        var minY = first.y
        var maxX = first.x + first.w
        var maxY = first.y + first.h
        for (i in 1 until elements.size) {
            val b = elements[i].bounds
            if (b.x < minX) minX = b.x
            if (b.y < minY) minY = b.y
            if (b.x + b.w > maxX) maxX = b.x + b.w
            if (b.y + b.h > maxY) maxY = b.y + b.h
        }
        return Bounds(x = minX, y = minY, w = maxX - minX, h = maxY - minY)
    }

    /**
     * Clamps `(dx, dy)` so translating [bounds] keeps the box inside `[0, Page.WIDTH] x [0, Page.HEIGHT]`.
     * If [bounds] exceeds the page dimension on an axis, returns `0.0` for that axis.
     */
    fun clampDelta(bounds: Bounds, dx: Double, dy: Double): PageDelta {
        require(dx.isFinite() && dy.isFinite()) { "Delta must be finite: ($dx, $dy)" }
        return PageDelta(
            dx = clampAxis(bounds.x, bounds.w, Page.WIDTH, dx),
            dy = clampAxis(bounds.y, bounds.h, Page.HEIGHT, dy),
        )
    }

    /**
     * Builds [ElementChanges] translating [stroke]'s [Bounds] and every sampled point by `(dx, dy)`
     * while preserving point pressure (`p`) and elapsed time (`t`).
     */
    fun translateChanges(stroke: Element.Stroke, dx: Double, dy: Double): ElementChanges {
        require(dx.isFinite() && dy.isFinite()) { "Delta must be finite: ($dx, $dy)" }
        return ElementChanges(
            bounds = stroke.bounds.copy(x = stroke.bounds.x + dx, y = stroke.bounds.y + dy),
            points = stroke.points.map { pt -> pt.copy(x = pt.x + dx, y = pt.y + dy) },
        )
    }

    /**
     * Computes a duplicate offset of [defaultOffset] page units, flipping left/up when near the
     * right/bottom edge and clamping inside `[0, Page.WIDTH] x [0, Page.HEIGHT]`.
     */
    fun duplicateOffset(bounds: Bounds, defaultOffset: Double = DEFAULT_DUPLICATE_OFFSET): PageDelta {
        require(defaultOffset.isFinite() && defaultOffset >= 0.0) {
            "defaultOffset must be finite and >= 0, got $defaultOffset"
        }
        val rawDx = preferredDuplicateAxisDelta(bounds.x, bounds.w, Page.WIDTH, defaultOffset)
        val rawDy = preferredDuplicateAxisDelta(bounds.y, bounds.h, Page.HEIGHT, defaultOffset)
        return clampDelta(bounds, rawDx, rawDy)
    }

    private fun clampAxis(start: Double, size: Double, pageExtent: Double, delta: Double): Double {
        val minDelta = -start
        val maxDelta = pageExtent - (start + size)
        return if (minDelta <= maxDelta) delta.coerceIn(minDelta, maxDelta) else 0.0
    }

    private fun preferredDuplicateAxisDelta(
        start: Double,
        size: Double,
        pageExtent: Double,
        defaultOffset: Double,
    ): Double {
        val roomAfter = pageExtent - (start + size)
        val roomBefore = start
        return when {
            roomAfter >= defaultOffset -> defaultOffset
            roomBefore >= defaultOffset -> -defaultOffset
            roomAfter >= roomBefore -> defaultOffset
            else -> -defaultOffset
        }
    }
}
