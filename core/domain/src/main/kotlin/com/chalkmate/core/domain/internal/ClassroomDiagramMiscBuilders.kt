@file:Suppress("MagicNumber")

package com.chalkmate.core.domain.internal

import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ShapeKind

internal fun buildTableGrid(color: ColorToken, ids: IdGenerator, rows: Int, cols: Int): List<Element> {
    val left = 300.0
    val top = 190.0
    val width = 1000.0
    val height = 520.0
    val colW = width / cols
    val rowH = height / rows
    val main = mainStyle(color)
    val ts = txtStyle(color)
    val items = mutableListOf<Element>(shapeEl(ids, Bounds(left, top, width, height), ShapeKind.RECTANGLE, main))
    for (c in 1 until cols) items.add(shapeEl(ids, Bounds(left + c * colW, top, 0.0, height), ShapeKind.LINE, main))
    for (r in 1 until rows) items.add(shapeEl(ids, Bounds(left, top + r * rowH, width, 0.0), ShapeKind.LINE, main))
    for (c in 0 until cols) {
        items.add(textEl(ids, left + c * colW + 12.0, top + 12.0, colW - 24.0, 44.0, "Col ${c + 1}", ts))
    }
    return items
}

internal fun buildVenn2(color: ColorToken, ids: IdGenerator): List<Element> {
    val main = mainStyle(color)
    val ts = txtStyle(color)
    return listOf(
        shapeEl(ids, Bounds(390.0, 220.0, 460.0, 460.0), ShapeKind.ELLIPSE, main),
        shapeEl(ids, Bounds(750.0, 220.0, 460.0, 460.0), ShapeKind.ELLIPSE, main),
        textEl(ids, 470.0, 165.0, 160.0, 44.0, "Set A", ts),
        textEl(ids, 990.0, 165.0, 160.0, 44.0, "Set B", ts),
    )
}

internal fun buildVenn3(color: ColorToken, ids: IdGenerator): List<Element> {
    val main = mainStyle(color)
    val ts = txtStyle(color)
    return listOf(
        shapeEl(ids, Bounds(500.0, 150.0, 360.0, 360.0), ShapeKind.ELLIPSE, main),
        shapeEl(ids, Bounds(740.0, 150.0, 360.0, 360.0), ShapeKind.ELLIPSE, main),
        shapeEl(ids, Bounds(620.0, 360.0, 360.0, 360.0), ShapeKind.ELLIPSE, main),
        textEl(ids, 530.0, 110.0, 80.0, 40.0, "A", ts),
        textEl(ids, 1000.0, 110.0, 80.0, 40.0, "B", ts),
        textEl(ids, 770.0, 728.0, 80.0, 40.0, "C", ts),
    )
}

internal fun buildFlowchartStarter(color: ColorToken, ids: IdGenerator): List<Element> {
    val main = mainStyle(color)
    val ts = txtStyle(color)
    return listOf(
        shapeEl(ids, Bounds(640.0, 110.0, 320.0, 90.0), ShapeKind.ELLIPSE, main),
        shapeEl(ids, Bounds(800.0, 200.0, 0.0, 80.0), ShapeKind.ARROW, main),
        shapeEl(ids, Bounds(610.0, 280.0, 380.0, 110.0), ShapeKind.RECTANGLE, main),
        shapeEl(ids, Bounds(800.0, 390.0, 0.0, 80.0), ShapeKind.ARROW, main),
        shapeEl(ids, Bounds(610.0, 470.0, 380.0, 110.0), ShapeKind.RECTANGLE, main),
        shapeEl(ids, Bounds(800.0, 580.0, 0.0, 80.0), ShapeKind.ARROW, main),
        shapeEl(ids, Bounds(640.0, 660.0, 320.0, 90.0), ShapeKind.ELLIPSE, main),
        textEl(ids, 735.0, 134.0, 130.0, 42.0, "Start", ts),
        textEl(ids, 705.0, 314.0, 190.0, 42.0, "Step 1", ts),
        textEl(ids, 705.0, 504.0, 190.0, 42.0, "Step 2", ts),
        textEl(ids, 750.0, 684.0, 110.0, 42.0, "End", ts),
    )
}

internal fun buildTChart(color: ColorToken, ids: IdGenerator): List<Element> {
    val main = mainStyle(color)
    val ts = txtStyle(color)
    return listOf(
        shapeEl(ids, Bounds(260.0, 240.0, 1080.0, 0.0), ShapeKind.LINE, main),
        shapeEl(ids, Bounds(800.0, 160.0, 0.0, 580.0), ShapeKind.LINE, main),
        textEl(ids, 440.0, 178.0, 220.0, 44.0, "Topic A", ts),
        textEl(ids, 980.0, 178.0, 220.0, 44.0, "Topic B", ts),
    )
}

internal fun buildTimeline(color: ColorToken, ids: IdGenerator): List<Element> {
    val main = mainStyle(color)
    val ts = txtStyle(color)
    val items = mutableListOf<Element>(shapeEl(ids, Bounds(200.0, 450.0, 1200.0, 0.0), ShapeKind.ARROW, main))
    val xs = listOf(300.0, 600.0, 900.0, 1200.0)
    xs.forEachIndexed { idx, x ->
        items.add(shapeEl(ids, Bounds(x, 420.0, 0.0, 60.0), ShapeKind.LINE, main))
        items.add(textEl(ids, x - 60.0, 360.0, 140.0, 44.0, "Step ${idx + 1}", ts))
    }
    return items
}

internal fun buildBohrAtom(color: ColorToken, ids: IdGenerator): List<Element> {
    val main = mainStyle(color)
    val thin = thinStyle(color)
    val ts = txtStyle(color)
    return listOf(
        shapeEl(ids, Bounds(755.0, 405.0, 90.0, 90.0), ShapeKind.ELLIPSE, main),
        shapeEl(ids, Bounds(630.0, 280.0, 340.0, 340.0), ShapeKind.ELLIPSE, thin),
        shapeEl(ids, Bounds(500.0, 150.0, 600.0, 600.0), ShapeKind.ELLIPSE, thin),
        shapeEl(ids, Bounds(790.0, 270.0, 20.0, 20.0), ShapeKind.ELLIPSE, main),
        shapeEl(ids, Bounds(790.0, 610.0, 20.0, 20.0), ShapeKind.ELLIPSE, main),
        shapeEl(ids, Bounds(490.0, 440.0, 20.0, 20.0), ShapeKind.ELLIPSE, main),
        shapeEl(ids, Bounds(1090.0, 440.0, 20.0, 20.0), ShapeKind.ELLIPSE, main),
        textEl(ids, 765.0, 430.0, 80.0, 40.0, "+Z", ts),
    )
}

internal fun buildSimpleCircuit(color: ColorToken, ids: IdGenerator): List<Element> {
    val main = mainStyle(color)
    val ts = txtStyle(color)
    return listOf(
        shapeEl(ids, Bounds(360.0, 230.0, 880.0, 440.0), ShapeKind.RECTANGLE, main),
        shapeEl(ids, Bounds(745.0, 190.0, 110.0, 80.0), ShapeKind.RECTANGLE, main),
        shapeEl(ids, Bounds(745.0, 630.0, 110.0, 80.0), ShapeKind.ELLIPSE, main),
        textEl(ids, 725.0, 130.0, 160.0, 42.0, "Battery", ts),
        textEl(ids, 745.0, 724.0, 130.0, 42.0, "Load", ts),
        textEl(ids, 1260.0, 425.0, 120.0, 42.0, "Wire", ts),
    )
}
