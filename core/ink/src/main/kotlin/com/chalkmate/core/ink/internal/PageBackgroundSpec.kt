package com.chalkmate.core.ink.internal

import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.Viewport
import kotlin.math.ceil
import kotlin.math.floor

/** Fixed page-unit geometry for ruled, grid, and dotted paper (`classroom-essentials`, Q8). */
internal object PageBackgroundSpec {
    const val RULED_SPACING: Double = 60.0
    const val GRID_SPACING: Double = 50.0
    const val DOT_SPACING: Double = 50.0
    const val DOT_RADIUS: Float = 2.0f
    const val LINE_STROKE_WIDTH: Float = 1.5f

    private const val LIGHT_PATTERN_LINE_ARGB: Int = 0xFFD5DCE6.toInt()
    private const val LIGHT_PATTERN_DOT_ARGB: Int = 0xFFBAC4D4.toInt()
    private const val DARK_PATTERN_LINE_ARGB: Int = 0xFF2D3748.toInt()
    private const val DARK_PATTERN_DOT_ARGB: Int = 0xFF3E4B61.toInt()

    fun resolveLineColorArgb(palette: InkSurfacePalette): Int = if (palette.patternLineColor != Color.Unspecified) {
        palette.patternLineColor.toArgb()
    } else if (palette.isDarkTheme) {
        DARK_PATTERN_LINE_ARGB
    } else {
        LIGHT_PATTERN_LINE_ARGB
    }

    fun resolveDotColorArgb(palette: InkSurfacePalette): Int = if (palette.patternDotColor != Color.Unspecified) {
        palette.patternDotColor.toArgb()
    } else if (palette.isDarkTheme) {
        DARK_PATTERN_DOT_ARGB
    } else {
        LIGHT_PATTERN_DOT_ARGB
    }

    fun ruledYs(viewport: Viewport = Viewport.FIT): List<Double> =
        positionsInRange(RULED_SPACING, viewport.originY, viewport.originY + viewport.visibleHeight, Page.HEIGHT)

    fun gridXs(viewport: Viewport = Viewport.FIT): List<Double> =
        positionsInRange(GRID_SPACING, viewport.originX, viewport.originX + viewport.visibleWidth, Page.WIDTH)

    fun gridYs(viewport: Viewport = Viewport.FIT): List<Double> =
        positionsInRange(GRID_SPACING, viewport.originY, viewport.originY + viewport.visibleHeight, Page.HEIGHT)

    fun dotXs(viewport: Viewport = Viewport.FIT): List<Double> =
        positionsInRange(DOT_SPACING, viewport.originX, viewport.originX + viewport.visibleWidth, Page.WIDTH)

    fun dotYs(viewport: Viewport = Viewport.FIT): List<Double> =
        positionsInRange(DOT_SPACING, viewport.originY, viewport.originY + viewport.visibleHeight, Page.HEIGHT)

    private fun positionsInRange(
        spacing: Double,
        minVisible: Double,
        maxVisible: Double,
        pageExtent: Double,
    ): List<Double> {
        val startIndex = maxOf(1, floor(minVisible / spacing).toInt())
        val endIndex = minOf(ceil(pageExtent / spacing).toInt() - 1, ceil(maxVisible / spacing).toInt())
        if (startIndex > endIndex) return emptyList()
        return (startIndex..endIndex).map { it * spacing }
    }
}

/**
 * Fills [widthPx] × [heightPx] with [palette.pageColor] and draws [background] in `1600 × 900`
 * page units through [viewport], clipped cleanly to the page area. Safe to call from main,
 * background bitmap-build, and PDF-rendering threads (no shared mutable `Paint` state).
 */
internal fun drawPageBackground(
    canvas: Canvas,
    background: PageBackground,
    palette: InkSurfacePalette,
    widthPx: Int,
    heightPx: Int,
    viewport: Viewport = Viewport.FIT,
) {
    if (widthPx <= 0 || heightPx <= 0) return
    val fillPaint = Paint().apply {
        color = palette.pageColor.toArgb()
        style = Paint.Style.FILL
    }
    canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), fillPaint)
    if (background == PageBackground.PLAIN) return

    val scaleX = (widthPx.toDouble() / Page.WIDTH * viewport.zoom).toFloat()
    val scaleY = (heightPx.toDouble() / Page.HEIGHT * viewport.zoom).toFloat()
    canvas.save()
    try {
        canvas.scale(scaleX, scaleY)
        canvas.translate(-viewport.originX.toFloat(), -viewport.originY.toFloat())
        when (background) {
            PageBackground.PLAIN -> Unit
            PageBackground.RULED -> drawRuledLines(canvas, palette, viewport)
            PageBackground.GRID -> drawGridLines(canvas, palette, viewport)
            PageBackground.DOTS -> drawDotGrid(canvas, palette, viewport)
        }
    } finally {
        canvas.restore()
    }
}

private fun drawRuledLines(canvas: Canvas, palette: InkSurfacePalette, viewport: Viewport) {
    val linePaint = patternLinePaint(palette)
    val startX = viewport.originX.toFloat()
    val endX = (viewport.originX + viewport.visibleWidth).toFloat()
    for (y in PageBackgroundSpec.ruledYs(viewport)) {
        val fy = y.toFloat()
        canvas.drawLine(startX, fy, endX, fy, linePaint)
    }
}

private fun drawGridLines(canvas: Canvas, palette: InkSurfacePalette, viewport: Viewport) {
    val linePaint = patternLinePaint(palette)
    val startX = viewport.originX.toFloat()
    val endX = (viewport.originX + viewport.visibleWidth).toFloat()
    val startY = viewport.originY.toFloat()
    val endY = (viewport.originY + viewport.visibleHeight).toFloat()
    for (x in PageBackgroundSpec.gridXs(viewport)) {
        val fx = x.toFloat()
        canvas.drawLine(fx, startY, fx, endY, linePaint)
    }
    for (y in PageBackgroundSpec.gridYs(viewport)) {
        val fy = y.toFloat()
        canvas.drawLine(startX, fy, endX, fy, linePaint)
    }
}

private fun drawDotGrid(canvas: Canvas, palette: InkSurfacePalette, viewport: Viewport) {
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = PageBackgroundSpec.resolveDotColorArgb(palette)
        style = Paint.Style.FILL
    }
    val xs = PageBackgroundSpec.dotXs(viewport)
    val ys = PageBackgroundSpec.dotYs(viewport)
    for (y in ys) {
        val fy = y.toFloat()
        for (x in xs) {
            canvas.drawCircle(x.toFloat(), fy, PageBackgroundSpec.DOT_RADIUS, dotPaint)
        }
    }
}

private fun patternLinePaint(palette: InkSurfacePalette): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = PageBackgroundSpec.resolveLineColorArgb(palette)
    style = Paint.Style.STROKE
    strokeWidth = PageBackgroundSpec.LINE_STROKE_WIDTH
}
