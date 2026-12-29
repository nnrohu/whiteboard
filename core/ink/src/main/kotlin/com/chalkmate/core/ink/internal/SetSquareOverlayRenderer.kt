package com.chalkmate.core.ink.internal

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import com.chalkmate.core.ink.api.GeometryOverlayState
import com.chalkmate.core.ink.api.GeometryOverlayStyle

private const val BODY_FILL_ALPHA = 180
private const val BORDER_STROKE_WIDTH = 3f
private const val RIGHT_ANGLE_MARKER_SIZE = 28f
private const val MARKER_STROKE_WIDTH = 2f
private const val KNOB_RADIUS = 18f
private const val KNOB_RING_WIDTH = 4f
private const val KNOB_FILL_ALPHA = 245
private const val PILL_TEXT_SIZE = 26f
private const val PILL_PAD_X = 16f
private const val PILL_PAD_Y = 10f
private const val PILL_CORNER = 12f
private const val PILL_OFFSET_Y = 58f
private const val PILL_FILL_ALPHA = 238
private const val HALF = 2f
private const val RIGHT_DEGREES_FULL = 255

/** Renders the ephemeral Set Square right-triangle drafting overlay onto [canvas] (`S24-05`). */
internal fun drawSetSquareOverlay(canvas: Canvas, state: GeometryOverlayState, style: GeometryOverlayStyle) {
    val (right, base, perp) = SetSquareOverlayMath.vertices(state)
    val triangle = Path().apply {
        moveTo(right.first.toFloat(), right.second.toFloat())
        lineTo(base.first.toFloat(), base.second.toFloat())
        lineTo(perp.first.toFloat(), perp.second.toFloat())
        close()
    }
    canvas.drawPath(triangle, setSquareFill(style.surfaceColor.toArgb(), BODY_FILL_ALPHA))
    canvas.drawPath(triangle, setSquareStroke(style.borderColor.toArgb(), BORDER_STROKE_WIDTH))

    // Draw right-angle square indicator inside the origin vertex aligned with the triangle legs.
    val save = canvas.save()
    try {
        canvas.translate(right.first.toFloat(), right.second.toFloat())
        canvas.rotate(state.primaryAngleDegrees.toFloat())
        canvas.drawRect(
            0f,
            -RIGHT_ANGLE_MARKER_SIZE,
            RIGHT_ANGLE_MARKER_SIZE,
            0f,
            setSquareStroke(style.accentColor.toArgb(), MARKER_STROKE_WIDTH),
        )
    } finally {
        canvas.restoreToCount(save)
    }

    canvas.drawCircle(
        right.first.toFloat(),
        right.second.toFloat(),
        KNOB_RADIUS / HALF,
        setSquareFill(style.accentColor.toArgb(), RIGHT_DEGREES_FULL),
    )
    canvas.drawCircle(
        base.first.toFloat(),
        base.second.toFloat(),
        KNOB_RADIUS,
        setSquareFill(style.labelBackgroundColor.toArgb(), KNOB_FILL_ALPHA),
    )
    canvas.drawCircle(
        base.first.toFloat(),
        base.second.toFloat(),
        KNOB_RADIUS,
        setSquareStroke(style.accentColor.toArgb(), KNOB_RING_WIDTH),
    )

    val center = SetSquareOverlayMath.centroid(right, base, perp)
    val pillY = maxOf(right.second, base.second, perp.second).toFloat() + PILL_OFFSET_Y
    drawSetSquarePill(canvas, center.first.toFloat(), pillY, SetSquareOverlayMath.formatReadout(state), style)
}

private fun drawSetSquarePill(
    canvas: Canvas,
    centerX: Float,
    centerY: Float,
    text: String,
    style: GeometryOverlayStyle,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.labelColor.toArgb()
        textSize = PILL_TEXT_SIZE
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val halfW = paint.measureText(text) / HALF + PILL_PAD_X
    val fm = paint.fontMetrics
    val halfH = (fm.descent - fm.ascent) / HALF + PILL_PAD_Y
    val rect = RectF(centerX - halfW, centerY - halfH, centerX + halfW, centerY + halfH)
    canvas.drawRoundRect(
        rect,
        PILL_CORNER,
        PILL_CORNER,
        setSquareFill(style.labelBackgroundColor.toArgb(), PILL_FILL_ALPHA),
    )
    canvas.drawRoundRect(
        rect,
        PILL_CORNER,
        PILL_CORNER,
        setSquareStroke(style.borderColor.toArgb(), MARKER_STROKE_WIDTH),
    )
    canvas.drawText(text, centerX, centerY - (fm.ascent + fm.descent) / HALF, paint)
}

private fun setSquareFill(argb: Int, alpha: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = argb
    this.alpha = alpha
}

private fun setSquareStroke(argb: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    color = argb
    strokeWidth = width
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
}
