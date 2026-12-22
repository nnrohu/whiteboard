package com.chalkmate.core.model

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** Cardinal direction for stepping the visible [Viewport] across a zoomed [Page] (`Z5`). */
enum class PanDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT,
}

/** Pure-Kotlin 2D point used by [Viewport] coordinate transforms (ADR 0010, decision 2). */
@Serializable
data class ViewportPoint(val x: Double, val y: Double)

/**
 * View-only zoom and pan state for a single 16:9 [Page] (`B2`, `Z1`, `Z4`, `Z5`, `Z7`, `S3`,
 * ADR 0010).
 *
 * [originX] and [originY] give the page-unit coordinate shown at the top-left of the page area.
 * Changing a [Viewport] never produces a `CanvasOp`, never enters undo/redo history, and is never
 * persisted to Room or session settings.
 */
@Serializable
@Suppress("TooManyFunctions") // Single value object owning all viewport maths per ADR 0010, decision 2.
data class Viewport(val zoom: Double = MIN_ZOOM, val originX: Double = 0.0, val originY: Double = 0.0) {
    init {
        require(zoom.isFinite() && zoom in MIN_ZOOM..MAX_ZOOM) {
            "zoom must be finite within $MIN_ZOOM..$MAX_ZOOM, got $zoom"
        }
        require(originX.isFinite() && originY.isFinite()) {
            "origin must be finite, got ($originX, $originY)"
        }
    }

    /** Width of the visible page window in page units at the current [zoom]. */
    val visibleWidth: Double get() = Page.WIDTH / zoom

    /** Height of the visible page window in page units at the current [zoom]. */
    val visibleHeight: Double get() = Page.HEIGHT / zoom

    /** True when the zoom level is below [MAX_ZOOM] (`Z1`, `Z4`). */
    val canZoomIn: Boolean get() = zoom < MAX_ZOOM - EPSILON

    /** True when the zoom level is above [MIN_ZOOM] (`Z1`, `Z4`). */
    val canZoomOut: Boolean get() = zoom > MIN_ZOOM + EPSILON

    /** True when the full page fits on screen at 100% (`Z1`, `S3`). */
    val isFit: Boolean get() = !canZoomOut

    /** Integer display percentage (e.g. `100`, `150`, `250`, `400`). */
    val zoomPercent: Int get() = (zoom * PERCENT_MULTIPLIER).roundToInt()

    /** Returns a copy clamped to `1.0..4.0` and inside the page bounds so no edge gap shows (`S3`). */
    fun clamped(): Viewport {
        val clampedZoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val maxX = maxOriginX(clampedZoom)
        val maxY = maxOriginY(clampedZoom)
        return copy(
            zoom = clampedZoom,
            originX = originX.coerceIn(0.0, maxX),
            originY = originY.coerceIn(0.0, maxY),
        )
    }

    /**
     * Zooms to [newZoom] (clamped to [MIN_ZOOM]..[MAX_ZOOM]) while keeping the page point under
     * screen coordinate `(screenX, screenY)` fixed inside a window of size `(windowWidth, windowHeight)`.
     */
    fun zoomAt(
        newZoom: Double,
        screenX: Double,
        screenY: Double,
        windowWidth: Double,
        windowHeight: Double,
    ): Viewport {
        requirePositiveWindow(windowWidth, windowHeight)
        val targetZoom = newZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val anchor = screenToPage(screenX, screenY, windowWidth, windowHeight)
        val nextOriginX = anchor.x - (screenX / windowWidth) * (Page.WIDTH / targetZoom)
        val nextOriginY = anchor.y - (screenY / windowHeight) * (Page.HEIGHT / targetZoom)
        return clampValues(targetZoom, nextOriginX, nextOriginY)
    }

    /** Zooms to [newZoom] around the centre of the currently visible page region (`Z4`). */
    fun zoomAroundCenter(newZoom: Double): Viewport {
        val targetZoom = newZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val centerX = originX + visibleWidth / 2.0
        val centerY = originY + visibleHeight / 2.0
        val nextOriginX = centerX - (Page.WIDTH / targetZoom) / 2.0
        val nextOriginY = centerY - (Page.HEIGHT / targetZoom) / 2.0
        return clampValues(targetZoom, nextOriginX, nextOriginY)
    }

    /** Steps to the next higher level in [ZOOM_STEPS] around the visible centre (`Z4`). */
    fun nextZoomIn(): Viewport {
        val next = ZOOM_STEPS.firstOrNull { it > zoom + EPSILON } ?: return clamped()
        return zoomAroundCenter(next)
    }

    /** Steps to the next lower level in [ZOOM_STEPS] around the visible centre (`Z4`). */
    fun nextZoomOut(): Viewport {
        val previous = ZOOM_STEPS.lastOrNull { it < zoom - EPSILON } ?: return clamped()
        return zoomAroundCenter(previous)
    }

    /** Pans the page by a finger/wheel screen delta (`+deltaScreenX` drags content right -> origin left). */
    fun panByScreenDelta(
        deltaScreenX: Double,
        deltaScreenY: Double,
        windowWidth: Double,
        windowHeight: Double,
    ): Viewport {
        requirePositiveWindow(windowWidth, windowHeight)
        val pageDeltaX = -deltaScreenX / scaleX(windowWidth)
        val pageDeltaY = -deltaScreenY / scaleY(windowHeight)
        return panByPageDelta(pageDeltaX, pageDeltaY)
    }

    /** Pans the viewport origin by `(deltaPageX, deltaPageY)` in page units, clamped to page edges. */
    fun panByPageDelta(deltaPageX: Double, deltaPageY: Double): Viewport =
        clampValues(zoom, originX + deltaPageX, originY + deltaPageY)

    /** Returns `true` when the viewport can still move in [direction] without leaving page bounds (`Z5`). */
    fun canMove(direction: PanDirection): Boolean = when (direction) {
        PanDirection.UP -> originY > EPSILON
        PanDirection.DOWN -> originY < maxOriginY(zoom) - EPSILON
        PanDirection.LEFT -> originX > EPSILON
        PanDirection.RIGHT -> originX < maxOriginX(zoom) - EPSILON
    }

    /** Moves by half of the visible width or height in [direction], stopping at the page edge (`Z5`). */
    fun move(direction: PanDirection): Viewport {
        val stepX = visibleWidth / 2.0
        val stepY = visibleHeight / 2.0
        return when (direction) {
            PanDirection.UP -> panByPageDelta(0.0, -stepY)
            PanDirection.DOWN -> panByPageDelta(0.0, stepY)
            PanDirection.LEFT -> panByPageDelta(-stepX, 0.0)
            PanDirection.RIGHT -> panByPageDelta(stepX, 0.0)
        }
    }

    /** Keeps the current [zoom] and resets the origin to the top-left of the new page (`Z9`). */
    fun forPageSwitch(): Viewport = Viewport(zoom = zoom, originX = 0.0, originY = 0.0).clamped()

    /** Converts a page-unit point into window screen coordinates (`ADR 0010`). */
    fun pageToScreen(pageX: Double, pageY: Double, windowWidth: Double, windowHeight: Double): ViewportPoint {
        requirePositiveWindow(windowWidth, windowHeight)
        return ViewportPoint(
            x = (pageX - originX) * scaleX(windowWidth),
            y = (pageY - originY) * scaleY(windowHeight),
        )
    }

    /** Converts window screen coordinates into page-unit coordinates (`Z7`, `ADR 0010`). */
    fun screenToPage(screenX: Double, screenY: Double, windowWidth: Double, windowHeight: Double): ViewportPoint {
        requirePositiveWindow(windowWidth, windowHeight)
        return ViewportPoint(
            x = originX + screenX / scaleX(windowWidth),
            y = originY + screenY / scaleY(windowHeight),
        )
    }

    /**
     * Converts an on-screen eraser radius/distance into page units at the current [zoom] so
     * erasing stays constant on screen (~12 dp) and becomes finer when zoomed in (`Z7`, Q8).
     */
    fun eraserToleranceInPageUnits(screenDistancePx: Double, windowWidth: Double, windowHeight: Double): Double {
        require(screenDistancePx.isFinite() && screenDistancePx >= 0.0) {
            "screenDistancePx must be finite and >= 0, got $screenDistancePx"
        }
        requirePositiveWindow(windowWidth, windowHeight)
        val minScale = minOf(scaleX(windowWidth), scaleY(windowHeight))
        return screenDistancePx / minScale
    }

    private fun scaleX(windowWidth: Double): Double = (windowWidth / Page.WIDTH) * zoom

    private fun scaleY(windowHeight: Double): Double = (windowHeight / Page.HEIGHT) * zoom

    companion object {
        const val MIN_ZOOM: Double = 1.0
        const val MAX_ZOOM: Double = 4.0
        val ZOOM_STEPS: List<Double> = listOf(1.0, 1.5, 2.0, 3.0, 4.0)
        val FIT: Viewport = Viewport()

        private const val PERCENT_MULTIPLIER: Double = 100.0
        private const val EPSILON: Double = 1e-6

        /** Builds a clamped [Viewport] even if caller inputs drift outside valid bounds. */
        fun clamped(zoom: Double, originX: Double, originY: Double): Viewport {
            val safeZoom = if (zoom.isFinite()) zoom.coerceIn(MIN_ZOOM, MAX_ZOOM) else MIN_ZOOM
            val safeX = if (originX.isFinite()) originX else 0.0
            val safeY = if (originY.isFinite()) originY else 0.0
            return clampValues(safeZoom, safeX, safeY)
        }

        private fun clampValues(zoom: Double, originX: Double, originY: Double): Viewport {
            val clampedZoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
            return Viewport(
                zoom = clampedZoom,
                originX = originX.coerceIn(0.0, maxOriginX(clampedZoom)),
                originY = originY.coerceIn(0.0, maxOriginY(clampedZoom)),
            )
        }

        private fun maxOriginX(zoom: Double): Double = (Page.WIDTH - Page.WIDTH / zoom).coerceAtLeast(0.0)

        private fun maxOriginY(zoom: Double): Double = (Page.HEIGHT - Page.HEIGHT / zoom).coerceAtLeast(0.0)

        private fun requirePositiveWindow(windowWidth: Double, windowHeight: Double) {
            require(windowWidth.isFinite() && windowWidth > 0.0 && windowHeight.isFinite() && windowHeight > 0.0) {
                "Window size must be finite and positive, got (${windowWidth}x$windowHeight)"
            }
        }
    }
}
