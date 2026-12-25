package com.chalkmate.core.model

import kotlin.math.abs

/** Corner handle dragged when resizing a lasso selection (`LS6`). */
enum class ResizeCorner {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
}

/**
 * Pure-Kotlin geometry helpers for moving, duplicating, and resizing mixed selections across
 * strokes, shapes, text, and images inside `[0, 1600] x [0, 900]` (spec `LS5`, `LS6`).
 */
object ElementTransform {
    const val MIN_DIMENSION: Double = 24.0
    const val DEFAULT_DUPLICATE_OFFSET: Double = StrokeTransform.DEFAULT_DUPLICATE_OFFSET
    const val DEFAULT_TEXT_SIZE: Double = 36.0
    private const val MIN_TEXT_SIZE: Double = 1.0

    fun combinedBounds(elements: List<Element>): Bounds? = StrokeTransform.combinedBounds(elements)

    fun clampDelta(bounds: Bounds, dx: Double, dy: Double): PageDelta = StrokeTransform.clampDelta(bounds, dx, dy)

    fun duplicateOffset(bounds: Bounds, defaultOffset: Double = DEFAULT_DUPLICATE_OFFSET): PageDelta =
        StrokeTransform.duplicateOffset(bounds, defaultOffset)

    /** Builds [ElementChanges] translating [element] by `(dx, dy)` in page units. */
    fun translateChanges(element: Element, dx: Double, dy: Double): ElementChanges {
        require(dx.isFinite() && dy.isFinite()) { "Delta must be finite: ($dx, $dy)" }
        return when (element) {
            is Element.Stroke -> StrokeTransform.translateChanges(element, dx, dy)

            is Element.Shape,
            is Element.Text,
            is Element.Image,
            is Element.Equation,
            -> ElementChanges(
                bounds = element.bounds.copy(x = element.bounds.x + dx, y = element.bounds.y + dy),
            )
        }
    }

    /** Creates a translated copy of [element] assigned [newId]. */
    fun duplicateElement(element: Element, newId: ElementId, dx: Double, dy: Double): Element {
        require(dx.isFinite() && dy.isFinite()) { "Delta must be finite: ($dx, $dy)" }
        val shiftedBounds = element.bounds.copy(x = element.bounds.x + dx, y = element.bounds.y + dy)
        return when (element) {
            is Element.Stroke -> element.copy(
                id = newId,
                bounds = shiftedBounds,
                points = element.points.map { pt -> pt.copy(x = pt.x + dx, y = pt.y + dy) },
            )

            is Element.Shape -> element.copy(id = newId, bounds = shiftedBounds)

            is Element.Text -> element.copy(id = newId, bounds = shiftedBounds)

            is Element.Image -> element.copy(id = newId, bounds = shiftedBounds)

            is Element.Equation -> element.copy(id = newId, bounds = shiftedBounds)
        }
    }

    /**
     * Resizes [start] by dragging [corner] by `(dx, dy)` while enforcing [minSize] and clamping
     * within `[0, Page.WIDTH] x [0, Page.HEIGHT]`. When [lockAspectRatio] is `true`, preserves
     * `start.w / start.h`.
     */
    @Suppress("LongParameterList")
    fun resizeBounds(
        start: Bounds,
        corner: ResizeCorner,
        dx: Double,
        dy: Double,
        lockAspectRatio: Boolean = false,
        minSize: Double = MIN_DIMENSION,
    ): Bounds {
        require(dx.isFinite() && dy.isFinite()) { "Resize delta must be finite: ($dx, $dy)" }
        require(minSize.isFinite() && minSize >= 0.0) { "minSize must be finite and >= 0, got $minSize" }

        val anchor = anchorFor(start, corner)
        val maxW = if (anchor.movesLeft) anchor.x.coerceAtLeast(0.0) else (Page.WIDTH - anchor.x).coerceAtLeast(0.0)
        val maxH = if (anchor.movesUp) anchor.y.coerceAtLeast(0.0) else (Page.HEIGHT - anchor.y).coerceAtLeast(0.0)

        val rawW = if (anchor.movesLeft) start.w - dx else start.w + dx
        val rawH = if (anchor.movesUp) start.h - dy else start.h + dy

        val minW = minSize.coerceAtMost(maxW)
        val minH = minSize.coerceAtMost(maxH)
        val (nextW, nextH) = if (lockAspectRatio && start.w > 0.0 && start.h > 0.0) {
            resolveLockedSize(start.w, start.h, rawW, rawH, minW, minH, maxW, maxH)
        } else {
            rawW.coerceIn(minW, maxW) to rawH.coerceIn(minH, maxH)
        }

        val nextX = if (anchor.movesLeft) anchor.x - nextW else anchor.x
        val nextY = if (anchor.movesUp) anchor.y - nextH else anchor.y
        return Bounds(
            x = nextX.coerceIn(0.0, (Page.WIDTH - nextW).coerceAtLeast(0.0)),
            y = nextY.coerceIn(0.0, (Page.HEIGHT - nextH).coerceAtLeast(0.0)),
            w = nextW,
            h = nextH,
        )
    }

    /**
     * Builds [ElementChanges] mapping [element] proportionally from [fromBounds] into [toBounds].
     * Strokes rescale sampled points (preserving pressure and time); text rescales `style.size`.
     */
    fun resizeChanges(element: Element, fromBounds: Bounds, toBounds: Bounds): ElementChanges {
        val sx = if (fromBounds.w > 0.0) toBounds.w / fromBounds.w else 1.0
        val sy = if (fromBounds.h > 0.0) toBounds.h / fromBounds.h else 1.0
        val b = element.bounds
        val nextBounds = Bounds(
            x = (toBounds.x + (b.x - fromBounds.x) * sx).coerceIn(0.0, Page.WIDTH),
            y = (toBounds.y + (b.y - fromBounds.y) * sy).coerceIn(0.0, Page.HEIGHT),
            w = (b.w * sx).coerceAtLeast(0.0),
            h = (b.h * sy).coerceAtLeast(0.0),
        )
        val clampedBounds = nextBounds.copy(
            w = nextBounds.w.coerceAtMost((Page.WIDTH - nextBounds.x).coerceAtLeast(0.0)),
            h = nextBounds.h.coerceAtMost((Page.HEIGHT - nextBounds.y).coerceAtLeast(0.0)),
        )
        return when (element) {
            is Element.Stroke -> ElementChanges(
                bounds = clampedBounds,
                points = element.points.map { pt ->
                    pt.copy(
                        x = (toBounds.x + (pt.x - fromBounds.x) * sx).coerceIn(0.0, Page.WIDTH),
                        y = (toBounds.y + (pt.y - fromBounds.y) * sy).coerceIn(0.0, Page.HEIGHT),
                    )
                },
            )

            is Element.Text -> ElementChanges(
                bounds = clampedBounds,
                style = scaleTextStyle(element.style, sx, sy),
            )

            is Element.Equation -> ElementChanges(
                bounds = clampedBounds,
                style = scaleTextStyle(element.style, sx, sy),
            )

            is Element.Shape,
            is Element.Image,
            -> ElementChanges(bounds = clampedBounds)
        }
    }

    private fun scaleTextStyle(style: TextStyle, sx: Double, sy: Double): TextStyle {
        val baseSize = style.size ?: DEFAULT_TEXT_SIZE
        val scale = ((sx + sy) / 2.0).coerceAtLeast(0.0)
        val nextSize = (baseSize * scale).coerceIn(MIN_TEXT_SIZE, TextStyle.MAX_SIZE)
        return style.copy(size = nextSize)
    }

    private data class ResizeAnchor(val x: Double, val y: Double, val movesLeft: Boolean, val movesUp: Boolean)

    private fun anchorFor(start: Bounds, corner: ResizeCorner): ResizeAnchor = when (corner) {
        ResizeCorner.TOP_LEFT -> ResizeAnchor(start.x + start.w, start.y + start.h, movesLeft = true, movesUp = true)
        ResizeCorner.TOP_RIGHT -> ResizeAnchor(start.x, start.y + start.h, movesLeft = false, movesUp = true)
        ResizeCorner.BOTTOM_LEFT -> ResizeAnchor(start.x + start.w, start.y, movesLeft = true, movesUp = false)
        ResizeCorner.BOTTOM_RIGHT -> ResizeAnchor(start.x, start.y, movesLeft = false, movesUp = false)
    }

    @Suppress("LongParameterList")
    private fun resolveLockedSize(
        startW: Double,
        startH: Double,
        rawW: Double,
        rawH: Double,
        minW: Double,
        minH: Double,
        maxW: Double,
        maxH: Double,
    ): Pair<Double, Double> {
        val scaleW = rawW / startW
        val scaleH = rawH / startH
        val preferred = if (abs(scaleW - 1.0) >= abs(scaleH - 1.0)) scaleW else scaleH
        val maxScale = minOf(maxW / startW, maxH / startH).coerceAtLeast(0.0)
        val minScale = maxOf(minW / startW, minH / startH).coerceAtMost(maxScale)
        val scale = preferred.coerceIn(minScale, maxScale)
        return (startW * scale) to (startH * scale)
    }
}
