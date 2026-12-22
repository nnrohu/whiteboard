package com.chalkmate.core.ink.api

import com.chalkmate.core.model.Page
import com.chalkmate.core.model.Viewport

/**
 * Affine scale-and-offset transform mapping stroke coordinates (typically screen pixels) into
 * fixed 1600 x 900 [Page] coordinates and converting screen dp tolerances into page units.
 */
data class InkPageTransform(
    val scaleX: Double = 1.0,
    val scaleY: Double = 1.0,
    val offsetX: Double = 0.0,
    val offsetY: Double = 0.0,
) {
    init {
        require(scaleX.isFinite() && scaleX > 0.0) { "scaleX must be finite and > 0, got $scaleX" }
        require(scaleY.isFinite() && scaleY > 0.0) { "scaleY must be finite and > 0, got $scaleY" }
        require(offsetX.isFinite() && offsetY.isFinite()) {
            "Offsets must be finite: ($offsetX, $offsetY)"
        }
    }

    /** Converts a raw [x] coordinate into page-unit X. */
    fun toPageX(x: Float): Double = x.toDouble() * scaleX + offsetX

    /** Converts a raw [y] coordinate into page-unit Y. */
    fun toPageY(y: Float): Double = y.toDouble() * scaleY + offsetY

    /**
     * Converts a screen-space distance in [dp] (defaulting to [InkBrushes.ERASER_TOLERANCE_DP]) at
     * the given display [density] (`px = dp * density`) into page units.
     */
    fun dpToPageUnits(dp: Float = InkBrushes.ERASER_TOLERANCE_DP, density: Float): Float {
        require(dp.isFinite() && dp >= 0f) { "dp must be finite and >= 0, got $dp" }
        require(density.isFinite() && density > 0f) { "density must be finite and > 0, got $density" }
        val px = dp.toDouble() * density.toDouble()
        return (px * maxOf(scaleX, scaleY)).toFloat()
    }

    companion object {
        /** Identity transform when Ink stroke coordinates are already in 1600 x 900 page units. */
        val IDENTITY: InkPageTransform = InkPageTransform()

        /**
         * Builds a transform mapping a page slot of size [widthPx] x [heightPx] viewed through
         * [viewport] into 1600 x 900 page units (`ADR 0010`).
         */
        fun fromViewport(viewport: Viewport, widthPx: Float, heightPx: Float): InkPageTransform {
            require(widthPx.isFinite() && widthPx > 0f) { "widthPx must be finite and > 0, got $widthPx" }
            require(heightPx.isFinite() && heightPx > 0f) { "heightPx must be finite and > 0, got $heightPx" }
            return InkPageTransform(
                scaleX = (Page.WIDTH / widthPx.toDouble()) / viewport.zoom,
                scaleY = (Page.HEIGHT / heightPx.toDouble()) / viewport.zoom,
                offsetX = viewport.originX,
                offsetY = viewport.originY,
            )
        }

        /**
         * Builds a transform mapping a page slot of size [widthPx] x [heightPx] at top-left
         * ([originX], [originY]) into 1600 x 900 page units.
         */
        fun fromCanvasSize(
            widthPx: Float,
            heightPx: Float,
            originX: Float = 0f,
            originY: Float = 0f,
        ): InkPageTransform {
            require(widthPx.isFinite() && widthPx > 0f) { "widthPx must be finite and > 0, got $widthPx" }
            require(heightPx.isFinite() && heightPx > 0f) { "heightPx must be finite and > 0, got $heightPx" }
            require(originX.isFinite() && originY.isFinite()) {
                "Canvas origin must be finite: ($originX, $originY)"
            }
            val sx = Page.WIDTH / widthPx.toDouble()
            val sy = Page.HEIGHT / heightPx.toDouble()
            return InkPageTransform(
                scaleX = sx,
                scaleY = sy,
                offsetX = -originX.toDouble() * sx,
                offsetY = -originY.toDouble() * sy,
            )
        }
    }
}
