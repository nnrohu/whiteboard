package com.chalkmate.core.ink.api

import androidx.ink.brush.BrushFamily
import androidx.ink.brush.SelfOverlap
import androidx.ink.brush.StockBrushes
import com.chalkmate.core.model.ColorToken
import kotlin.math.roundToInt
import androidx.ink.brush.Brush as InkBrush
import com.chalkmate.core.model.Brush as ModelBrush
import com.chalkmate.core.model.BrushFamily as ModelBrushFamily

/**
 * Factory and bidirectional mapper between Chalkmate model [ModelBrush] specs and Jetpack Ink
 * [InkBrush] instances configured for page-unit coordinates (spec D5, open question 7, ADR 0007).
 */
object InkBrushes {
    /** Fixed nominal pen size in 1600 x 900 page units. */
    const val PEN_SIZE_PAGE_UNITS: Double = 4.0

    /** Fixed nominal highlighter size in 1600 x 900 page units. */
    const val HIGHLIGHTER_SIZE_PAGE_UNITS: Double = 24.0

    /** Nominal marker size in page units when constructing an Ink marker brush. */
    const val MARKER_SIZE_PAGE_UNITS: Double = 8.0

    /** Screen-space eraser hit tolerance in dp (open question 7). */
    const val ERASER_TOLERANCE_DP: Float = 12f

    /** Wet-ink highlighter overlay alpha before dry compositing (ADR 0007). */
    const val WET_HIGHLIGHTER_ALPHA: Float = 0.42f

    /** Default Ink mesh generation epsilon in page units (`0.01 <= epsilon <= size`). */
    const val DEFAULT_EPSILON_PAGE_UNITS: Float = 0.1f

    /** Fallback opaque near-black sRGB colour when reconstructing mesh geometry without theme colours. */
    const val DEFAULT_COLOR_ARGB: Int = 0xFF111827.toInt()

    private const val ALPHA_SHIFT: Int = 24
    private const val MAX_ALPHA_BYTE: Int = 0xFF
    private const val RGB_MASK: Int = 0x00FFFFFF
    private const val MIN_MARKER_SIZE: Double = 0.01

    /** Pressure-sensitive stock Ink pen family. */
    val penBrushFamily: BrushFamily by lazy { StockBrushes.pressurePen() }

    /** Highlighter stock Ink family suppressing self-overlap darkening across API levels (ADR 0007). */
    val highlighterBrushFamily: BrushFamily by lazy { StockBrushes.highlighter(SelfOverlap.DISCARD) }

    /** Marker stock Ink family. */
    val markerBrushFamily: BrushFamily by lazy { StockBrushes.marker() }

    private val anySelfOverlapHighlighterFamily: BrushFamily by lazy { StockBrushes.highlighter() }

    /** Returns the fixed nominal width in page units for [family]. */
    fun nominalSize(family: ModelBrushFamily): Double = when (family) {
        ModelBrushFamily.PEN -> PEN_SIZE_PAGE_UNITS
        ModelBrushFamily.HIGHLIGHTER -> HIGHLIGHTER_SIZE_PAGE_UNITS
        ModelBrushFamily.MARKER -> MARKER_SIZE_PAGE_UNITS
    }

    /** Creates an Ink [InkBrush] configured in page units using [colorArgb] (`0xAARRGGBB`). */
    fun createInkBrush(
        family: ModelBrushFamily,
        colorArgb: Int = DEFAULT_COLOR_ARGB,
        sizePageUnits: Float = nominalSize(family).toFloat(),
        epsilon: Float = DEFAULT_EPSILON_PAGE_UNITS,
    ): InkBrush {
        val inkFamily = when (family) {
            ModelBrushFamily.PEN -> penBrushFamily
            ModelBrushFamily.HIGHLIGHTER -> highlighterBrushFamily
            ModelBrushFamily.MARKER -> markerBrushFamily
        }
        return InkBrush.createWithColorIntArgb(
            family = inkFamily,
            colorIntArgb = colorArgb,
            size = sizePageUnits,
            epsilon = epsilon,
        )
    }

    /**
     * Creates a live authoring (wet-ink) [InkBrush], applying [WET_HIGHLIGHTER_ALPHA] for
     * highlighters per ADR 0007 so underlying pen strokes remain legible during drag.
     */
    fun createWetInkBrush(
        family: ModelBrushFamily,
        opaqueColorArgb: Int,
        sizePageUnits: Float = nominalSize(family).toFloat(),
        epsilon: Float = DEFAULT_EPSILON_PAGE_UNITS,
    ): InkBrush {
        val effectiveArgb = if (family == ModelBrushFamily.HIGHLIGHTER) {
            withAlpha(opaqueColorArgb, WET_HIGHLIGHTER_ALPHA)
        } else {
            opaqueColorArgb
        }
        return createInkBrush(
            family = family,
            colorArgb = effectiveArgb,
            sizePageUnits = sizePageUnits,
            epsilon = epsilon,
        )
    }

    /**
     * Maps an Ink [inkBrush] to a theme-agnostic model [ModelBrush] carrying [colorToken],
     * preserving configured width presets within valid schema bounds.
     */
    fun toModelBrush(inkBrush: InkBrush, colorToken: ColorToken): ModelBrush = when (inkBrush.family) {
        penBrushFamily -> ModelBrush(
            family = ModelBrushFamily.PEN,
            size = inkBrush.size.toDouble().coerceIn(MIN_MARKER_SIZE, ModelBrush.MAX_SIZE),
            color = colorToken,
        )

        highlighterBrushFamily, anySelfOverlapHighlighterFamily -> ModelBrush(
            family = ModelBrushFamily.HIGHLIGHTER,
            size = inkBrush.size.toDouble().coerceIn(MIN_MARKER_SIZE, ModelBrush.MAX_SIZE),
            color = colorToken,
        )

        markerBrushFamily -> ModelBrush(
            family = ModelBrushFamily.MARKER,
            size = inkBrush.size.toDouble().coerceIn(MIN_MARKER_SIZE, ModelBrush.MAX_SIZE),
            color = colorToken,
        )

        else -> throw IllegalArgumentException("Unsupported Ink BrushFamily: ${inkBrush.family}")
    }

    private fun withAlpha(argb: Int, alpha: Float): Int {
        val clampedAlpha = (alpha.coerceIn(0f, 1f) * MAX_ALPHA_BYTE).roundToInt()
        return (clampedAlpha shl ALPHA_SHIFT) or (argb and RGB_MASK)
    }
}
