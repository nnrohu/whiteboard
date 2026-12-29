@file:Suppress("MagicNumber")

package com.chalkmate.core.domain.internal

import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle

private const val MAIN_STROKE = 3.0
private const val GRID_STROKE = 1.5
private const val FONT_SIZE = 26.0

internal fun mainStyle(color: ColorToken): ShapeStyle =
    ShapeStyle(stroke = color, fill = null, strokeWidth = MAIN_STROKE)

internal fun thinStyle(color: ColorToken): ShapeStyle =
    ShapeStyle(stroke = color, fill = null, strokeWidth = GRID_STROKE)

internal fun txtStyle(color: ColorToken): TextStyle = TextStyle(TextFont.PRINT, color, FONT_SIZE)

internal fun shapeEl(ids: IdGenerator, b: Bounds, kind: ShapeKind, style: ShapeStyle): Element.Shape =
    Element.Shape(ids.nextElementId(), b, kind, style)

internal fun textEl(ids: IdGenerator, x: Double, y: Double, w: Double, h: Double, text: String, style: TextStyle) =
    Element.Text(
        id = ids.nextElementId(),
        bounds = Bounds(
            x = x.coerceIn(0.0, (Page.WIDTH - w).coerceAtLeast(0.0)),
            y = y.coerceIn(0.0, (Page.HEIGHT - h).coerceAtLeast(0.0)),
            w = w,
            h = h,
        ),
        text = text,
        style = style,
    )

internal fun lineStroke(ids: IdGenerator, x1: Double, y1: Double, x2: Double, y2: Double, color: ColorToken) =
    Element.Stroke(
        id = ids.nextElementId(),
        bounds = Bounds(minOf(x1, x2), minOf(y1, y2), kotlin.math.abs(x2 - x1), kotlin.math.abs(y2 - y1)),
        brush = Brush(BrushFamily.PEN, MAIN_STROKE, color),
        points = listOf(StrokePoint(x1, y1, 0.5, 0L), StrokePoint(x2, y2, 0.5, 8L)),
    )

internal fun buildQuadrantGrid(color: ColorToken, ids: IdGenerator): List<Element> {
    val left = 480.0
    val top = 130.0
    val size = 640.0
    val step = 80.0
    val grid = thinStyle(color)
    val main = mainStyle(color)
    val ts = txtStyle(color)
    val items = mutableListOf<Element>()
    for (i in 0..8) {
        val offset = i * step
        items.add(shapeEl(ids, Bounds(left + offset, top, 0.0, size), ShapeKind.LINE, grid))
        items.add(shapeEl(ids, Bounds(left, top + offset, size, 0.0), ShapeKind.LINE, grid))
    }
    items.add(shapeEl(ids, Bounds(left, top + size / 2.0, size, 0.0), ShapeKind.ARROW, main))
    items.add(shapeEl(ids, Bounds(left + size / 2.0, top, 0.0, size), ShapeKind.LINE, main))
    items.add(textEl(ids, left + size - 70.0, top + 20.0, 60.0, 40.0, "I", ts))
    items.add(textEl(ids, left + 20.0, top + 20.0, 60.0, 40.0, "II", ts))
    items.add(textEl(ids, left + 20.0, top + size - 60.0, 60.0, 40.0, "III", ts))
    items.add(textEl(ids, left + size - 70.0, top + size - 60.0, 60.0, 40.0, "IV", ts))
    return items
}

internal fun buildRightTriangle(color: ColorToken, ids: IdGenerator): List<Element> {
    val ts = txtStyle(color)
    return listOf(
        lineStroke(ids, 520.0, 650.0, 1040.0, 650.0, color),
        lineStroke(ids, 1040.0, 650.0, 520.0, 260.0, color),
        lineStroke(ids, 520.0, 260.0, 520.0, 650.0, color),
        shapeEl(ids, Bounds(520.0, 610.0, 40.0, 40.0), ShapeKind.RECTANGLE, thinStyle(color)),
        textEl(ids, 460.0, 440.0, 50.0, 40.0, "a", ts),
        textEl(ids, 760.0, 665.0, 50.0, 40.0, "b", ts),
        textEl(ids, 800.0, 415.0, 50.0, 40.0, "c", ts),
        textEl(ids, 566.0, 582.0, 76.0, 40.0, "90°", ts),
    )
}

internal fun buildLabeledCircle(color: ColorToken, ids: IdGenerator): List<Element> {
    val main = mainStyle(color)
    val ts = txtStyle(color)
    return listOf(
        shapeEl(ids, Bounds(550.0, 200.0, 500.0, 500.0), ShapeKind.ELLIPSE, main),
        shapeEl(ids, Bounds(792.0, 442.0, 16.0, 16.0), ShapeKind.ELLIPSE, main),
        shapeEl(ids, Bounds(550.0, 450.0, 500.0, 0.0), ShapeKind.LINE, thinStyle(color)),
        lineStroke(ids, 800.0, 450.0, 976.0, 274.0, color),
        textEl(ids, 895.0, 325.0, 50.0, 40.0, "r", ts),
        textEl(ids, 765.0, 462.0, 50.0, 40.0, "d", ts),
    )
}

internal fun buildBarChartFrame(color: ColorToken, ids: IdGenerator): List<Element> {
    val main = mainStyle(color)
    val ts = txtStyle(color)
    val items = mutableListOf<Element>(
        shapeEl(ids, Bounds(340.0, 180.0, 0.0, 500.0), ShapeKind.LINE, main),
        shapeEl(ids, Bounds(340.0, 680.0, 920.0, 0.0), ShapeKind.ARROW, main),
    )
    val labels = listOf("A", "B", "C", "D")
    val heights = listOf(180.0, 300.0, 220.0, 380.0)
    labels.forEachIndexed { idx, name ->
        val x = 440.0 + idx * 190.0
        val h = heights[idx]
        items.add(shapeEl(ids, Bounds(x, 680.0 - h, 110.0, h), ShapeKind.RECTANGLE, main))
        items.add(textEl(ids, x + 35.0, 696.0, 60.0, 42.0, name, ts))
    }
    return items
}
