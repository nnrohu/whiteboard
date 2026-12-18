package com.chalkmate.core.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SceneGraphTest {
    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = false
    }

    @Test
    fun `scene graph types validate bounds, stroke limits, and uniqueness`() {
        assertEquals(1600.0, Page.WIDTH)
        assertEquals(900.0, Page.HEIGHT)
        val ink = ColorToken("ink.default")
        val brush = Brush(BrushFamily.PEN, 4.0, ink)
        val bounds = Bounds(0.0, 0.0, 10.0, 10.0)
        val point = StrokePoint(1.0, 2.0, 0.5, 0L)

        assertFailsWith<IllegalArgumentException> { Bounds(0.0, 0.0, -1.0, 10.0) }
        assertFailsWith<IllegalArgumentException> { Bounds(Double.NaN, 0.0, 10.0, 10.0) }
        assertFailsWith<IllegalArgumentException> { StrokePoint(0.0, 0.0, p = 1.2, t = 0L) }
        assertFailsWith<IllegalArgumentException> { StrokePoint(0.0, 0.0, p = 0.5, t = -1L) }
        assertFailsWith<IllegalArgumentException> { Brush(BrushFamily.PEN, 0.0, ink) }
        assertFailsWith<IllegalArgumentException> { Brush(BrushFamily.PEN, 200.1, ink) }
        assertFailsWith<IllegalArgumentException> { TextStyle(TextFont.HAND, ink, size = 0.0) }
        assertFailsWith<IllegalArgumentException> { ShapeStyle(ink, strokeWidth = 100.1) }
        assertFailsWith<IllegalArgumentException> { PageSpec(-1, PageBackground.PLAIN) }
        assertFailsWith<IllegalArgumentException> { Stroke(ElementId("e_1"), bounds, brush, emptyList()) }
        assertFailsWith<IllegalArgumentException> {
            Stroke(ElementId("e_1"), bounds, brush, List(Element.Stroke.MAX_POINTS + 1) { point })
        }
        val text = TextStyle(TextFont.PRINT, ink)
        assertFailsWith<IllegalArgumentException> { Element.Text(ElementId("e_2"), bounds, "", text) }
        assertFailsWith<IllegalArgumentException> { Element.Image(ElementId("e_3"), bounds, AssetId("a_1"), "") }

        val stroke = Stroke(ElementId("e_1"), bounds, brush, listOf(point))
        assertFailsWith<IllegalArgumentException> { Page(PageId("p_1"), elements = listOf(stroke, stroke)) }
        val page = Page(PageId("p_1"), PageBackground.DOTS, "Page 1", listOf(stroke))
        assertFailsWith<IllegalArgumentException> { Board(BoardId("b_1"), listOf(page, page)) }
    }

    @Test
    fun `board, elements, and untagged styles round-trip cleanly in JSON`() {
        val ink = ColorToken("ink.default")
        val bounds = Bounds(10.0, 20.0, 30.0, 40.0)
        val textStyle = TextStyle(TextFont.HAND, ink, size = 28.0)
        val shapeStyle = ShapeStyle(ColorToken("accent.primary"), ColorToken("highlight.yellow"), 3.0)
        val point = StrokePoint(10.0, 20.0, null, 0L)
        val elements: List<Element> = listOf(
            Stroke(ElementId("e_1"), bounds, Brush(BrushFamily.PEN, 4.0, ink), listOf(point)),
            Element.Text(ElementId("e_2"), bounds, "F = ma", textStyle),
            Element.Shape(ElementId("e_3"), bounds, ShapeKind.ARROW, shapeStyle, rotation = 15.0),
            Element.Equation(ElementId("e_4"), bounds, "E = mc^2", textStyle),
            Element.Image(ElementId("e_5"), bounds, AssetId("a_leaf01"), "Leaf diagram"),
        )
        val board = Board(BoardId("b_1"), listOf(Page(PageId("p_1"), PageBackground.GRID, "Physics", elements)))
        val boardJson = json.encodeToString(Board.serializer(), board)
        assertTrue(""""kind":"stroke"""" in boardJson)
        assertEquals(board, json.decodeFromString(Board.serializer(), boardJson))

        val s = ElementStyle.serializer()
        assertEquals<ElementStyle>(textStyle, json.decodeFromString(s, json.encodeToString(s, textStyle)))
        assertEquals<ElementStyle>(shapeStyle, json.decodeFromString(s, json.encodeToString(s, shapeStyle)))
        assertFails { json.decodeFromString(s, """{"font":"hand","stroke":"ink.default"}""") }
        assertFails { json.decodeFromString(s, "{}") }
    }
}
