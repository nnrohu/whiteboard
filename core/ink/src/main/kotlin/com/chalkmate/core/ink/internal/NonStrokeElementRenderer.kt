package com.chalkmate.core.ink.internal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import com.chalkmate.core.ink.api.InkImageProvider
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementRotation
import com.chalkmate.core.model.ElementTransform
import com.chalkmate.core.model.EquationFormatter
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.TextFont
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val DEFAULT_SHAPE_STROKE_WIDTH: Float = 4f
private const val DEFAULT_EQUATION_SIZE: Double = 48.0
private const val SHAPE_FILL_ALPHA: Int = 56 // ~22% translucent tint using resolved theme token
private const val PLACEHOLDER_BORDER_WIDTH: Float = 2f
private const val PLACEHOLDER_ICON_FRACTION: Float = 0.42f
private const val PLACEHOLDER_ICON_MAX: Float = 64f
private const val PLACEHOLDER_ICON_MIN: Float = 16f
private const val ARROW_HEAD_RATIO: Float = 0.4f
private const val ARROW_HEAD_MIN_LEN: Float = 16f
private const val ARROW_HEAD_WIDTH_MULT: Float = 4f
private const val ARROW_HEAD_ANGLE_RAD: Double = Math.PI / 6.0
private const val MIN_ARROW_LINE_LEN: Double = 1e-3

internal data class ArrowHeadWings(val leftX: Float, val leftY: Float, val rightX: Float, val rightY: Float)

internal fun computeArrowHeadWings(x1: Float, y1: Float, x2: Float, y2: Float, strokeWidth: Float): ArrowHeadWings? {
    val lineLen = hypot((x2 - x1).toDouble(), (y2 - y1).toDouble())
    if (lineLen < MIN_ARROW_LINE_LEN) return null
    val headLen =
        minOf(maxOf(strokeWidth * ARROW_HEAD_WIDTH_MULT, ARROW_HEAD_MIN_LEN), (lineLen * ARROW_HEAD_RATIO).toFloat())
    val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
    val leftAngle = angle + Math.PI - ARROW_HEAD_ANGLE_RAD
    val rightAngle = angle + Math.PI + ARROW_HEAD_ANGLE_RAD
    return ArrowHeadWings(
        leftX = (x2 + headLen * cos(leftAngle)).toFloat(),
        leftY = (y2 + headLen * sin(leftAngle)).toFloat(),
        rightX = (x2 + headLen * cos(rightAngle)).toFloat(),
        rightY = (y2 + headLen * sin(rightAngle)).toFloat(),
    )
}

internal fun filterNonStrokeElements(elements: List<Element>): List<Element> = elements.filter { element ->
    element is Element.Shape || element is Element.Text || element is Element.Image || element is Element.Equation
}

internal data class NonStrokeOverlay(
    val elements: List<Element>,
    val palette: InkSurfacePalette,
    val imageProvider: InkImageProvider?,
) {
    fun drawIfReady(nativeCanvas: Canvas, w: Int, h: Int, viewport: com.chalkmate.core.model.Viewport) {
        if (elements.isEmpty() || w <= 0 || h <= 0) return
        val matrix = buildViewportPageToCanvasMatrix(androidx.compose.ui.unit.IntSize(w, h), viewport)
        drawNonStrokeElements(nativeCanvas, elements, palette, matrix, imageProvider)
    }
}

@androidx.compose.runtime.Composable
internal fun rememberNonStrokeOverlay(
    elements: List<Element>,
    palette: InkSurfacePalette,
    imageProvider: InkImageProvider?,
): NonStrokeOverlay {
    val nonStrokes = androidx.compose.runtime.remember(elements) { filterNonStrokeElements(elements) }
    return androidx.compose.runtime.remember(nonStrokes, palette, imageProvider) {
        NonStrokeOverlay(nonStrokes, palette, imageProvider)
    }
}

/**
 * Renders non-stroke elements (`Shape`, `Text`, `Equation`, `Image`) directly in page coordinates
 * transformed by [pageToCanvasMatrix] so Board, Present, PDF, and PNG produce identical output
 * (`EL1`–`EL3`, `EQ1`).
 */
internal fun drawNonStrokeElements(
    nativeCanvas: Canvas,
    elements: List<Element>,
    palette: InkSurfacePalette,
    pageToCanvasMatrix: Matrix,
    imageProvider: InkImageProvider? = null,
) {
    if (elements.isEmpty()) return
    val saveCount = nativeCanvas.save()
    try {
        nativeCanvas.concat(pageToCanvasMatrix)
        for (element in elements) {
            val rotation = element.rotation
            if (ElementRotation.isZero(rotation)) {
                drawSingleNonStrokeElement(nativeCanvas, element, palette, imageProvider)
            } else {
                val cx = (element.bounds.x + element.bounds.w / 2.0).toFloat()
                val cy = (element.bounds.y + element.bounds.h / 2.0).toFloat()
                val elemSave = nativeCanvas.save()
                try {
                    nativeCanvas.rotate(checkNotNull(rotation).toFloat(), cx, cy)
                    drawSingleNonStrokeElement(nativeCanvas, element, palette, imageProvider)
                } finally {
                    nativeCanvas.restoreToCount(elemSave)
                }
            }
        }
    } finally {
        nativeCanvas.restoreToCount(saveCount)
    }
}

private fun drawSingleNonStrokeElement(
    nativeCanvas: Canvas,
    element: Element,
    palette: InkSurfacePalette,
    imageProvider: InkImageProvider?,
) {
    when (element) {
        is Element.Shape -> drawShapeElement(nativeCanvas, element, palette)

        is Element.Text -> drawStaticTextBlock(
            canvas = nativeCanvas,
            content = element.text,
            x = element.bounds.x.toFloat(),
            y = element.bounds.y.toFloat(),
            widthPx = maxOf(element.bounds.w.toInt(), 1),
            colorArgb = palette.resolveStrokeArgb(element.style.color, BrushFamily.PEN),
            textSizePx = (element.style.size ?: ElementTransform.DEFAULT_TEXT_SIZE).toFloat(),
            typeface = when (element.style.font) {
                TextFont.HAND -> Typeface.create("cursive", Typeface.NORMAL)
                TextFont.PRINT -> Typeface.SANS_SERIF
            },
        )

        is Element.Equation -> {
            val formatted = EquationFormatter.format(element.latex)
            if (formatted.isNotEmpty()) {
                drawStaticTextBlock(
                    canvas = nativeCanvas,
                    content = formatted,
                    x = element.bounds.x.toFloat(),
                    y = element.bounds.y.toFloat(),
                    widthPx = maxOf(element.bounds.w.toInt(), 1),
                    colorArgb = palette.resolveStrokeArgb(element.style.color, BrushFamily.PEN),
                    textSizePx = (element.style.size ?: DEFAULT_EQUATION_SIZE).toFloat(),
                    typeface = Typeface.SERIF,
                )
            }
        }

        is Element.Image -> drawImageElement(nativeCanvas, element, palette, imageProvider)

        is Element.Stroke -> Unit
    }
}

private fun drawShapeElement(canvas: Canvas, element: Element.Shape, palette: InkSurfacePalette) {
    val b = element.bounds
    val left = b.x.toFloat()
    val top = b.y.toFloat()
    val right = (b.x + b.w).toFloat()
    val bottom = (b.y + b.h).toFloat()
    val rect = RectF(left, top, right, bottom)
    val strokeWidth = (element.style.strokeWidth ?: DEFAULT_SHAPE_STROKE_WIDTH.toDouble()).toFloat()
    val strokeArgb = palette.resolveStrokeArgb(element.style.stroke, BrushFamily.PEN)
    val fillArgb = element.style.fill?.let { token ->
        val base = palette.resolveStrokeArgb(token, BrushFamily.PEN)
        Color.argb(SHAPE_FILL_ALPHA, Color.red(base), Color.green(base), Color.blue(base))
    }

    val fillPaint = fillArgb?.let { argb ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = argb
            style = Paint.Style.FILL
        }
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeArgb
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    when (element.shape) {
        ShapeKind.LINE -> canvas.drawLine(left, top, right, bottom, strokePaint)

        ShapeKind.ARROW -> drawArrowShape(canvas, left, top, right, bottom, strokeWidth, strokePaint)

        ShapeKind.RECTANGLE -> {
            fillPaint?.let { canvas.drawRect(rect, it) }
            canvas.drawRect(rect, strokePaint)
        }

        ShapeKind.ELLIPSE -> {
            fillPaint?.let { canvas.drawOval(rect, it) }
            canvas.drawOval(rect, strokePaint)
        }

        ShapeKind.TRIANGLE -> drawTriangleShape(canvas, rect, fillPaint, strokePaint)
    }
}

private fun drawArrowShape(
    canvas: Canvas,
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    strokeWidth: Float,
    strokePaint: Paint,
) {
    canvas.drawLine(x1, y1, x2, y2, strokePaint)
    val wings = computeArrowHeadWings(x1, y1, x2, y2, strokeWidth) ?: return
    canvas.drawLine(x2, y2, wings.leftX, wings.leftY, strokePaint)
    canvas.drawLine(x2, y2, wings.rightX, wings.rightY, strokePaint)
}

private fun drawTriangleShape(canvas: Canvas, rect: RectF, fillPaint: Paint?, strokePaint: Paint) {
    val path = Path().apply {
        moveTo(rect.centerX(), rect.top)
        lineTo(rect.right, rect.bottom)
        lineTo(rect.left, rect.bottom)
        close()
    }
    fillPaint?.let { canvas.drawPath(path, it) }
    canvas.drawPath(path, strokePaint)
}

@Suppress("LongParameterList")
private fun drawStaticTextBlock(
    canvas: Canvas,
    content: String,
    x: Float,
    y: Float,
    widthPx: Int,
    colorArgb: Int,
    textSizePx: Float,
    typeface: Typeface,
) {
    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorArgb
        textSize = textSizePx
        this.typeface = typeface
    }
    val layout = StaticLayout.Builder
        .obtain(content, 0, content.length, textPaint, widthPx)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(false)
        .build()

    val saveCount = canvas.save()
    try {
        canvas.translate(x, y)
        layout.draw(canvas)
    } finally {
        canvas.restoreToCount(saveCount)
    }
}

private fun drawImageElement(
    canvas: Canvas,
    element: Element.Image,
    palette: InkSurfacePalette,
    imageProvider: InkImageProvider?,
) {
    val b = element.bounds
    val rect = RectF(b.x.toFloat(), b.y.toFloat(), (b.x + b.w).toFloat(), (b.y + b.h).toFloat())
    val bitmap = imageProvider?.getBitmap(element.assetId)?.takeUnless(Bitmap::isRecycled)
    if (bitmap != null) {
        canvas.drawBitmap(bitmap, null, rect, FILTER_BITMAP_PAINT)
    } else {
        drawMissingImagePlaceholder(canvas, rect, palette)
    }
}

private fun drawMissingImagePlaceholder(canvas: Canvas, rect: RectF, palette: InkSurfacePalette) {
    val colors = palette.placeholderColors
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.surface.toArgb()
        style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.border.toArgb()
        style = Paint.Style.STROKE
        strokeWidth = PLACEHOLDER_BORDER_WIDTH
    }
    canvas.drawRect(rect, fillPaint)
    canvas.drawRect(rect, borderPaint)

    val iconSize = minOf(rect.width(), rect.height()) * PLACEHOLDER_ICON_FRACTION
    val clamped = iconSize.coerceIn(PLACEHOLDER_ICON_MIN, PLACEHOLDER_ICON_MAX)
    if (rect.width() < clamped || rect.height() < clamped) return
    val half = clamped / 2f
    val cx = rect.centerX()
    val cy = rect.centerY()
    val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.icon.toArgb()
        style = Paint.Style.STROKE
        strokeWidth = PLACEHOLDER_BORDER_WIDTH
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val mountain = Path().apply {
        moveTo(cx - half * 0.7f, cy + half * 0.5f)
        lineTo(cx - half * 0.15f, cy - half * 0.15f)
        lineTo(cx + half * 0.2f, cy + half * 0.2f)
        lineTo(cx + half * 0.45f, cy - half * 0.05f)
        lineTo(cx + half * 0.75f, cy + half * 0.5f)
    }
    canvas.drawRect(cx - half, cy - half, cx + half, cy + half, iconPaint)
    canvas.drawPath(mountain, iconPaint)
}
