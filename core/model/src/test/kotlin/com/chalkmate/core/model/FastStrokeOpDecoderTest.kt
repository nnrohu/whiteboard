package com.chalkmate.core.model

import kotlinx.serialization.SerializationException
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

class FastStrokeOpDecoderTest {
    @Test
    fun `fast path matches kotlinx serialization for pen highlighter and pressureless strokes`() {
        val strokes = listOf(
            sampleStroke(
                family = BrushFamily.PEN,
                size = 4.0,
                color = "ink.blue",
                points = listOf(
                    StrokePoint(30.0, 41.04, 0.45, 0L),
                    StrokePoint(30.18, 42.5, 0.75, 8L),
                    StrokePoint(125.0, 900.0, 1.0, 16L),
                ),
            ),
            sampleStroke(
                family = BrushFamily.HIGHLIGHTER,
                size = 24.0,
                color = "highlight.yellow",
                points = listOf(
                    StrokePoint(10.25, 20.5, null, 0L),
                    StrokePoint(100.75, 200.125, null, 12L),
                ),
            ),
        )
        strokes.forEach { op ->
            val json = CanvasOpJson.encodeOp(op)
            val expected = CanvasOpJson.format.decodeFromString(CanvasOp.serializer(), json)
            val fast = assertNotNull(FastStrokeOpDecoder.decodeAddStrokeOrNull(json), "Expected fast hit for: $json")
            assertEquals(expected, fast)
            assertEquals(expected, CanvasOpJson.decodeOp(json))
        }
    }

    @Test
    fun `fast path returns null and falls back cleanly on deviations and invalid rows`() {
        val base = sampleStroke(
            family = BrushFamily.PEN,
            size = 4.0,
            color = "ink.default",
            points = listOf(StrokePoint(10.0, 20.0, 0.5, 0L)),
        )
        val validJson = CanvasOpJson.encodeOp(base)
        val cases = listOf(
            validJson.replace(""""schemaVersion":"1.0"""", """"schemaVersion":"1.1""""),
            validJson.replace(""""points":[{"x":10.0""", """"points":[{"x":1e1"""),
            validJson.replace(""""points":[{"x":10.0""", """"points":[{"x":010.0"""),
            validJson.replace(""""t":0""", """"t":01"""),
            validJson.replace(""""type":"add_element"""", """"extra":1,"type":"add_element""""),
            validJson.replace(""""y":20.0""", """"y":20.0,"z":1"""),
            validJson.replace(""""points":[{"x":10.0,"y":20.0,"p":0.5,"t":0}]""", """"points":[]"""),
            validJson.replace("2026-12-18T09:00:00Z", "2026-12-18T09:00:00+00:00"),
            validJson.replace(""""p":0.5""", """"p":1.5"""),
        )
        cases.forEach { json -> assertNull(FastStrokeOpDecoder.decodeAddStrokeOrNull(json), "Should fall back: $json") }

        assertFailsWith<SerializationException> {
            CanvasOpJson.decodeOp(validJson.replace("2026-12-18T09:00:00Z", "2026-12-18T09:00:00+00:00"))
        }
        assertFailsWith<SerializationException> {
            CanvasOpJson.decodeOp(validJson.replace(""""y":20.0""", """"y":20.0,"z":1"""))
        }
    }

    private fun sampleStroke(
        family: BrushFamily,
        size: Double,
        color: String,
        points: List<StrokePoint>,
    ): CanvasOp.AddElement = CanvasOp.AddElement(
        opId = OpId("01MA462BM10X4JCY6MGAXAJC4P"),
        boardId = BoardId("b_01MA462BM03M0CJVHW0ZW1A8SP"),
        pageId = PageId("p_01MA462BM0A92QP5MEK5NJE573"),
        author = Author.Teacher(UserId("u_01MA462BM0N245VK9Z04Y3YDPQ")),
        element = Element.Stroke(
            id = ElementId("e_01MA462BM11Q9YWDZH3A4QD1VK"),
            bounds = Bounds(10.0, 20.0, 100.0, 200.0),
            brush = Brush(family = family, size = size, color = ColorToken(color)),
            points = points,
        ),
        createdAt = Instant.parse("2026-12-18T09:00:00Z"),
    )
}
