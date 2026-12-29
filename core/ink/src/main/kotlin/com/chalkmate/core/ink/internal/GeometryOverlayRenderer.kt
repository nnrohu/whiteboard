package com.chalkmate.core.ink.internal

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.chalkmate.core.ink.api.GeometryOverlayState
import com.chalkmate.core.ink.api.GeometryOverlayStyle
import com.chalkmate.core.ink.api.GeometryOverlayTool
import kotlin.math.cos
import kotlin.math.sin

private const val RULER_BODY_HEIGHT = 88f
private const val RULER_CORNER_RADIUS = 12f
private const val RULER_TICK_MAJOR_LEN = 24f
private const val RULER_TICK_MINOR_LEN = 14f
private const val RULER_TICK_HALF_CM_UNITS = 50.0
private const val RULER_SURFACE_ALPHA = 215
private const val PROTRACTOR_FILL_ALPHA = 185
private const val SECTOR_FILL_ALPHA = 70
private const val STROKE_WIDTH_MAIN = 3f
private const val STROKE_WIDTH_TICK = 2f
private const val STROKE_WIDTH_PREVIEW = 4f
private const val HANDLE_RADIUS = 18f
private const val HANDLE_RING_STROKE = 4f
private const val PIVOT_DOT_RADIUS = 9f
private const val LABEL_TEXT_SIZE = 28f
private const val LABEL_PAD_X = 18f
private const val LABEL_PAD_Y = 12f
private const val LABEL_CORNER_RADIUS = 12f
private const val RULER_LABEL_OFFSET_Y = 128f
private const val ANGLE_LABEL_OFFSET_Y = 58f
private const val COMPASS_LABEL_OFFSET_Y = 56f
private const val DASH_LENGTH = 12f
private const val DASH_GAP = 10f
private const val TICK_TEXT_SIZE = 18f
private const val MAJOR_ANGLE_STEP = 30
private const val MINOR_ANGLE_STEP = 10
private const val TICK_INNER_FACTOR = 0.86f
private const val TICK_MINOR_INNER_FACTOR = 0.92f
private const val RULER_LABEL_TOP_PAD = 4f
private const val FULL_ANGLE_INT = 360
private const val HALF_ANGLE_INT = 180
private const val FULL_ALPHA = 255
private const val HANDLE_FILL_ALPHA = 245
private const val LABEL_FILL_ALPHA = 238
private const val FULL_CIRCLE_EPSILON = 0.5
private const val HALF_DIVISOR = 2f

internal fun DrawScope.drawGeometryToolOverlay(
    state: GeometryOverlayState,
    style: GeometryOverlayStyle,
    pageToCanvasMatrix: Matrix,
) {
    drawIntoCanvas { composeCanvas ->
        val canvas = composeCanvas.nativeCanvas
        val save = canvas.save()
        try {
            canvas.concat(pageToCanvasMatrix)
            when (state.tool) {
                GeometryOverlayTool.RULER -> drawRuler(canvas, state, style)
                GeometryOverlayTool.PROTRACTOR, GeometryOverlayTool.PERIGON -> drawAngleTool(canvas, state, style)
                GeometryOverlayTool.COMPASS -> drawCompass(canvas, state, style)
                GeometryOverlayTool.SET_SQUARE -> drawSetSquareOverlay(canvas, state, style)
            }
        } finally {
            canvas.restoreToCount(save)
        }
    }
}

private fun drawRuler(canvas: Canvas, state: GeometryOverlayState, style: GeometryOverlayStyle) {
    val halfLen = (state.primarySize / HALF_DIVISOR).toFloat()
    val save = canvas.save()
    try {
        canvas.translate(state.centerX.toFloat(), state.centerY.toFloat())
        canvas.rotate(state.primaryAngleDegrees.toFloat())
        val rect = RectF(-halfLen, 0f, halfLen, RULER_BODY_HEIGHT)
        canvas.drawRoundRect(
            rect,
            RULER_CORNER_RADIUS,
            RULER_CORNER_RADIUS,
            fillPaint(style.surfaceColor.toArgb(), RULER_SURFACE_ALPHA),
        )
        canvas.drawRoundRect(
            rect,
            RULER_CORNER_RADIUS,
            RULER_CORNER_RADIUS,
            strokePaint(style.borderColor.toArgb(), STROKE_WIDTH_MAIN),
        )
        drawRulerTicks(canvas, state.primarySize, style)
        drawHandle(canvas, halfLen, 0f, style)
    } finally {
        canvas.restoreToCount(save)
    }
    drawReadoutPill(
        canvas = canvas,
        centerX = state.centerX.toFloat(),
        centerY = state.centerY.toFloat() + RULER_LABEL_OFFSET_Y,
        text = GeometryOverlayMath.formatReadout(state),
        style = style,
    )
}

private fun drawRulerTicks(canvas: Canvas, lengthUnits: Double, style: GeometryOverlayStyle) {
    val tickPaint = strokePaint(style.labelColor.toArgb(), STROKE_WIDTH_TICK)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.labelColor.toArgb()
        textSize = TICK_TEXT_SIZE
        textAlign = Paint.Align.CENTER
    }
    val half = (lengthUnits / HALF_DIVISOR).toFloat()
    val halfCmCount = (lengthUnits / RULER_TICK_HALF_CM_UNITS).toInt()
    for (i in 0..halfCmCount) {
        val x = (-half + i * RULER_TICK_HALF_CM_UNITS).toFloat()
        val isMajor = i % 2 == 0
        val tickLen = if (isMajor) RULER_TICK_MAJOR_LEN else RULER_TICK_MINOR_LEN
        canvas.drawLine(x, 0f, x, tickLen, tickPaint)
        if (isMajor) {
            canvas.drawText("${i / 2}", x, RULER_TICK_MAJOR_LEN + TICK_TEXT_SIZE + RULER_LABEL_TOP_PAD, textPaint)
        }
    }
}

private fun drawAngleTool(canvas: Canvas, state: GeometryOverlayState, style: GeometryOverlayStyle) {
    val cx = state.centerX.toFloat()
    val cy = state.centerY.toFloat()
    val r = state.primarySize.toFloat()
    val isPerigon = state.tool == GeometryOverlayTool.PERIGON
    val rect = RectF(cx - r, cy - r, cx + r, cy + r)
    val startSweep = state.primaryAngleDegrees.toFloat()
    val maxSweep = if (isPerigon) FULL_ANGLE_INT.toFloat() else -HALF_ANGLE_INT.toFloat()
    canvas.drawArc(
        rect,
        startSweep,
        maxSweep,
        true,
        fillPaint(style.surfaceColor.toArgb(), PROTRACTOR_FILL_ALPHA),
    )
    canvas.drawArc(rect, startSweep, maxSweep, true, strokePaint(style.borderColor.toArgb(), STROKE_WIDTH_MAIN))
    drawAngleTicks(
        canvas = canvas,
        spec = AngleTicksSpec(
            cx = cx,
            cy = cy,
            radius = r,
            spanDegrees = if (isPerigon) FULL_ANGLE_INT else HALF_ANGLE_INT,
            baseAngleDeg = startSweep,
        ),
        style = style,
    )

    val deg = GeometryOverlayMath.displayAngleDegrees(state)
    canvas.drawArc(
        rect,
        startSweep,
        -deg.toFloat(),
        true,
        fillPaint(style.accentColor.toArgb(), SECTOR_FILL_ALPHA),
    )
    val (armX, armY) = GeometryOverlayMath.angleEndPoint(state, deg)
    val previewPaint = strokePaint(style.accentColor.toArgb(), STROKE_WIDTH_PREVIEW)
    canvas.drawLine(cx, cy, armX.toFloat(), armY.toFloat(), previewPaint)
    canvas.drawCircle(cx, cy, PIVOT_DOT_RADIUS, fillPaint(style.accentColor.toArgb(), FULL_ALPHA))
    drawHandle(canvas, armX.toFloat(), armY.toFloat(), style)
    drawReadoutPill(
        canvas,
        cx,
        cy + (if (isPerigon) r + ANGLE_LABEL_OFFSET_Y else ANGLE_LABEL_OFFSET_Y),
        GeometryOverlayMath.formatReadout(state),
        style,
    )
}

private data class AngleTicksSpec(
    val cx: Float,
    val cy: Float,
    val radius: Float,
    val spanDegrees: Int,
    val baseAngleDeg: Float,
)

private fun drawAngleTicks(canvas: Canvas, spec: AngleTicksSpec, style: GeometryOverlayStyle) {
    val tickPaint = strokePaint(style.labelColor.toArgb(), STROKE_WIDTH_TICK)
    for (deg in 0..spec.spanDegrees step MINOR_ANGLE_STEP) {
        val rad = Math.toRadians((spec.baseAngleDeg - deg).toDouble())
        val factor = if (deg % MAJOR_ANGLE_STEP == 0) TICK_INNER_FACTOR else TICK_MINOR_INNER_FACTOR
        canvas.drawLine(
            (spec.cx + cos(rad) * spec.radius * factor).toFloat(),
            (spec.cy + sin(rad) * spec.radius * factor).toFloat(),
            (spec.cx + cos(rad) * spec.radius).toFloat(),
            (spec.cy + sin(rad) * spec.radius).toFloat(),
            tickPaint,
        )
    }
}

private fun drawCompass(canvas: Canvas, state: GeometryOverlayState, style: GeometryOverlayStyle) {
    val cx = state.centerX.toFloat()
    val cy = state.centerY.toFloat()
    val r = state.primarySize.toFloat()
    val guidePaint = strokePaint(style.borderColor.toArgb(), STROKE_WIDTH_TICK).apply {
        pathEffect = DashPathEffect(floatArrayOf(DASH_LENGTH, DASH_GAP), 0f)
    }
    canvas.drawCircle(cx, cy, r, guidePaint)

    val rect = RectF(cx - r, cy - r, cx + r, cy + r)
    val sweep = state.secondaryAngleDegrees.toFloat().coerceIn(0f, FULL_ANGLE_INT.toFloat())
    canvas.drawArc(
        rect,
        state.primaryAngleDegrees.toFloat(),
        -sweep,
        false,
        strokePaint(style.inkPreviewColor.toArgb(), STROKE_WIDTH_PREVIEW),
    )

    val (pencilX, pencilY) = GeometryOverlayMath.compassHandlePoint(state, state.primaryAngleDegrees)
    canvas.drawLine(
        cx,
        cy,
        pencilX.toFloat(),
        pencilY.toFloat(),
        strokePaint(style.accentColor.toArgb(), STROKE_WIDTH_MAIN),
    )
    canvas.drawCircle(cx, cy, PIVOT_DOT_RADIUS, fillPaint(style.accentColor.toArgb(), FULL_ALPHA))
    drawHandle(canvas, pencilX.toFloat(), pencilY.toFloat(), style)
    if (state.secondaryAngleDegrees < FULL_ANGLE_INT.toDouble() - FULL_CIRCLE_EPSILON) {
        val (sweepX, sweepY) = GeometryOverlayMath.compassHandlePoint(
            state,
            state.primaryAngleDegrees - state.secondaryAngleDegrees,
        )
        drawHandle(canvas, sweepX.toFloat(), sweepY.toFloat(), style)
    }
    drawReadoutPill(canvas, cx, cy - r - COMPASS_LABEL_OFFSET_Y, GeometryOverlayMath.formatReadout(state), style)
}

private fun drawHandle(canvas: Canvas, x: Float, y: Float, style: GeometryOverlayStyle) {
    canvas.drawCircle(x, y, HANDLE_RADIUS, fillPaint(style.labelBackgroundColor.toArgb(), HANDLE_FILL_ALPHA))
    canvas.drawCircle(x, y, HANDLE_RADIUS, strokePaint(style.accentColor.toArgb(), HANDLE_RING_STROKE))
}

private fun drawReadoutPill(
    canvas: Canvas,
    centerX: Float,
    centerY: Float,
    text: String,
    style: GeometryOverlayStyle,
) {
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.labelColor.toArgb()
        textSize = LABEL_TEXT_SIZE
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val textWidth = textPaint.measureText(text)
    val fm = textPaint.fontMetrics
    val halfW = textWidth / HALF_DIVISOR + LABEL_PAD_X
    val halfH = (fm.descent - fm.ascent) / HALF_DIVISOR + LABEL_PAD_Y
    val rect = RectF(centerX - halfW, centerY - halfH, centerX + halfW, centerY + halfH)
    canvas.drawRoundRect(
        rect,
        LABEL_CORNER_RADIUS,
        LABEL_CORNER_RADIUS,
        fillPaint(style.labelBackgroundColor.toArgb(), LABEL_FILL_ALPHA),
    )
    canvas.drawRoundRect(
        rect,
        LABEL_CORNER_RADIUS,
        LABEL_CORNER_RADIUS,
        strokePaint(style.borderColor.toArgb(), STROKE_WIDTH_TICK),
    )
    val baseline = centerY - (fm.ascent + fm.descent) / HALF_DIVISOR
    canvas.drawText(text, centerX, baseline, textPaint)
}

private fun fillPaint(argb: Int, alpha: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.style = Paint.Style.FILL
    color = argb
    this.alpha = alpha
}

private fun strokePaint(argb: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.style = Paint.Style.STROKE
    color = argb
    strokeWidth = width
    strokeCap = Paint.Cap.ROUND
}
