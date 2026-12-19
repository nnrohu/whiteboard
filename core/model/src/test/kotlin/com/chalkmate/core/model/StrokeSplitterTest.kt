package com.chalkmate.core.model

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class StrokeSplitterTest {
    private var nextId: Int = 1

    private fun allocateId(): ElementId = ElementId("e_${nextId++}")

    @Test
    fun `splits 25000-point stroke into 3 parts with shared boundaries, same brush, and time 0`() {
        val brush = Brush(BrushFamily.PEN, size = 4.0, color = ColorToken("ink.default"))
        val totalPoints = 25_000
        val rawPoints = List(totalPoints) { i ->
            StrokePoint(
                x = (i * 0.05).coerceAtMost(Page.WIDTH),
                y = 100.0 + (i % 50) * 1.5,
                p = ((i % 100) / 100.0).coerceIn(0.05, 0.95),
                t = 1_000L + i * 8L,
            )
        }

        val parts = StrokeSplitter.split(brush = brush, points = rawPoints, idProvider = ::allocateId, rotation = 0.0)

        assertEquals(3, parts.size)
        assertEquals(listOf(10_000, 10_000, 5_002), parts.map { it.points.size })
        assertEquals(parts.map { it.id }.distinct().size, parts.size)

        parts.forEach { part ->
            assertTrue(part.points.size <= Element.Stroke.MAX_POINTS)
            assertEquals(brush, part.brush)
            assertEquals(0.0, part.rotation)
            assertEquals(0L, part.points.first().t)
            assertEquals(StrokeSplitter.computeBounds(part.points), part.bounds)
            val encoded = CanvasOpJson.encodeElement(part)
            assertEquals(part, CanvasOpJson.decodeElement(encoded))
        }

        for (k in 0 until parts.lastIndex) {
            val endOfPrev = parts[k].points.last()
            val startOfNext = parts[k + 1].points.first()
            assertEquals(endOfPrev.x, startOfNext.x)
            assertEquals(endOfPrev.y, startOfNext.y)
            assertEquals(endOfPrev.p, startOfNext.p)
            assertEquals(0L, startOfNext.t)
        }
        assertEquals(rawPoints.last().x, parts.last().points.last().x)
        assertEquals(rawPoints.last().y, parts.last().points.last().y)
    }

    @Test
    fun `handles exact max boundary, 10001 boundary, and single-point rebase`() {
        val brush = Brush(BrushFamily.HIGHLIGHTER, size = 24.0, color = ColorToken("highlight.yellow"))

        val single = StrokeSplitter.split(
            brush = brush,
            points = listOf(StrokePoint(200.0, 300.0, p = null, t = 450L)),
            idProvider = ::allocateId,
        )
        assertEquals(1, single.size)
        assertEquals(0L, single.single().points.single().t)
        assertEquals(Bounds(200.0, 300.0, 0.0, 0.0), single.single().bounds)

        val exactMax = List(Element.Stroke.MAX_POINTS) { i -> StrokePoint(i * 0.1, 10.0, t = i.toLong()) }
        assertEquals(1, StrokeSplitter.split(brush, exactMax, ::allocateId).size)

        val justOver = List(Element.Stroke.MAX_POINTS + 1) { i -> StrokePoint(i * 0.1, 10.0, t = i.toLong() * 5L) }
        val splitOver = StrokeSplitter.split(brush, justOver, ::allocateId)
        assertEquals(listOf(Element.Stroke.MAX_POINTS, 2), splitOver.map { it.points.size })
        assertEquals(splitOver[0].points.last().x, splitOver[1].points.first().x)
        assertEquals(0L, splitOver[1].points.first().t)
    }

    @Test
    fun `rejects empty points, invalid part limit, and non-monotonic timestamps`() {
        val brush = Brush(BrushFamily.PEN, size = 4.0, color = ColorToken("ink.default"))
        assertFailsWith<IllegalArgumentException> {
            StrokeSplitter.split(brush, emptyList(), ::allocateId)
        }
        assertFailsWith<IllegalArgumentException> {
            StrokeSplitter.split(brush, listOf(StrokePoint(1.0, 2.0, t = 0L)), ::allocateId, maxPointsPerPart = 1)
        }
        assertFailsWith<IllegalArgumentException> {
            StrokeSplitter.split(
                brush = brush,
                points = listOf(StrokePoint(0.0, 0.0, t = 20L), StrokePoint(10.0, 0.0, t = 10L)),
                idProvider = ::allocateId,
            )
        }
    }
}
