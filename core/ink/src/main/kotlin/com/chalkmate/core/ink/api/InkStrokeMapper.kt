package com.chalkmate.core.ink.api

import androidx.ink.brush.InputToolType
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.StrokeInput
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeSplitter
import androidx.ink.strokes.Stroke as InkStroke

/**
 * Bidirectional mapper between live/dry Jetpack Ink [InkStroke]s and schema-valid [Element.Stroke]
 * parts in 1600 x 900 page units.
 */
object InkStrokeMapper {
    private const val FALLBACK_PRESSURE: Float = 0.5f

    /**
     * Converts an Ink [inkStroke] tagged with [colorToken] into one or more schema-valid
     * [Element.Stroke] parts using [transform] and [idProvider], splitting at 10,000 points.
     */
    fun toModelStrokes(
        inkStroke: InkStroke,
        colorToken: ColorToken,
        transform: InkPageTransform = InkPageTransform.IDENTITY,
        idProvider: () -> ElementId,
    ): List<Element.Stroke> {
        val inputs = inkStroke.inputs
        if (inputs.isEmpty()) return emptyList()

        val modelBrush = InkBrushes.toModelBrush(inkStroke.brush, colorToken)
        val reusable = StrokeInput()
        val points = ArrayList<StrokePoint>(inputs.size)
        for (i in 0 until inputs.size) {
            inputs.populate(i, reusable)
            val pressure = if (reusable.hasPressure && reusable.pressure.isFinite()) {
                reusable.pressure.toDouble().coerceIn(0.0, 1.0)
            } else {
                null
            }
            points += StrokePoint(
                x = transform.toPageX(reusable.x),
                y = transform.toPageY(reusable.y),
                p = pressure,
                t = reusable.elapsedTimeMillis,
            )
        }
        return StrokeSplitter.split(brush = modelBrush, points = points, idProvider = idProvider)
    }

    /**
     * Reconstructs a Jetpack Ink [InkStroke] in page units from a persisted [modelStroke] using
     * [colorArgb] for rendering or Ink geometry hit-testing.
     */
    fun toInkStroke(
        modelStroke: Element.Stroke,
        colorArgb: Int = InkBrushes.DEFAULT_COLOR_ARGB,
        epsilon: Float = InkBrushes.DEFAULT_EPSILON_PAGE_UNITS,
    ): InkStroke = toInkStrokeInternal(
        modelStroke = modelStroke,
        colorArgb = colorArgb,
        epsilon = epsilon,
        brushCache = null,
        reusableBatch = null,
    )

    internal fun toInkStrokeInternal(
        modelStroke: Element.Stroke,
        colorArgb: Int,
        epsilon: Float = InkBrushes.DEFAULT_EPSILON_PAGE_UNITS,
        brushCache: MutableMap<InkBrushCacheKey, androidx.ink.brush.Brush>?,
        reusableBatch: MutableStrokeInputBatch?,
    ): InkStroke {
        val sizePageUnits = modelStroke.brush.size.toFloat()
        val inkBrush = if (brushCache != null) {
            val key = InkBrushCacheKey(
                family = modelStroke.brush.family,
                colorArgb = colorArgb,
                sizeBits = sizePageUnits.toBits(),
                epsilonBits = epsilon.toBits(),
            )
            brushCache.getOrPut(key) {
                InkBrushes.createInkBrush(modelStroke.brush.family, colorArgb, sizePageUnits, epsilon)
            }
        } else {
            InkBrushes.createInkBrush(modelStroke.brush.family, colorArgb, sizePageUnits, epsilon)
        }
        val points = modelStroke.points
        var hasAnyPressure = false
        for (i in 0 until points.size) {
            if (points[i].p != null) {
                hasAnyPressure = true
                break
            }
        }
        val toolType = if (hasAnyPressure) InputToolType.STYLUS else InputToolType.TOUCH

        val batch = reusableBatch?.also { it.clear() } ?: MutableStrokeInputBatch()
        var lastX = Float.NaN
        var lastY = Float.NaN
        var lastT = 0L
        var addedCount = 0

        for (i in 0 until points.size) {
            val pt = points[i]
            val x = pt.x.toFloat()
            val y = pt.y.toFloat()
            val t = maxOf(lastT, pt.t)
            if (addedCount > 0 && isSameTriplet(x, y, t, lastX, lastY, lastT)) {
                continue
            }
            val pressure = if (hasAnyPressure) {
                (pt.p?.toFloat() ?: FALLBACK_PRESSURE).coerceIn(0f, 1f)
            } else {
                StrokeInput.NO_PRESSURE
            }
            batch.add(
                type = toolType,
                x = x,
                y = y,
                elapsedTimeMillis = t,
                pressure = pressure,
            )
            lastX = x
            lastY = y
            lastT = t
            addedCount++
        }
        return InkStroke(brush = inkBrush, inputs = batch)
    }

    internal data class InkBrushCacheKey(
        val family: com.chalkmate.core.model.BrushFamily,
        val colorArgb: Int,
        val sizeBits: Int,
        val epsilonBits: Int,
    )

    @Suppress("LongParameterList")
    private fun isSameTriplet(x: Float, y: Float, t: Long, lastX: Float, lastY: Float, lastT: Long): Boolean =
        x == lastX && y == lastY && t == lastT
}
