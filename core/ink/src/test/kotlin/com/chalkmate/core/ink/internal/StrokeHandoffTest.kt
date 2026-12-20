package com.chalkmate.core.ink.internal

import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StrokeHandoffTest {
    private val page1 = PageId("p_1")
    private val page2 = PageId("p_2")
    private val a = stroke("e_a")
    private val b = stroke("e_b")
    private val handoff = StrokeHandoff(timeoutMs = 1_000L)

    @Test
    fun `a finished stroke shows on its own page until it is committed`() {
        handoff.addFinished(listOf(PendingStroke(page1, b, sinceMs = 0L)))

        assertEquals(listOf(a, b), handoff.visibleStrokes(listOf(a), page1))
        assertEquals(listOf(a), handoff.visibleStrokes(listOf(a), page2))

        handoff.evictSettled(listOf(a, b), page1)
        assertEquals(emptyList(), handoff.pending.value)
        assertEquals(listOf(a, b), handoff.visibleStrokes(listOf(a, b), page1))
    }

    @Test
    fun `eraser hits are hidden during the gesture and restored on cancel`() {
        handoff.eraseHits(listOf(a.id))

        assertEquals(listOf(b), handoff.visibleStrokes(listOf(a, b), page1))
        assertEquals(listOf(b), handoff.erasableStrokes(listOf(a, b)))

        handoff.eraseCancelled()
        assertEquals(listOf(a, b), handoff.visibleStrokes(listOf(a, b), page1))
    }

    @Test
    fun `a finished erase stays hidden until the stroke leaves the committed list`() {
        handoff.eraseHits(listOf(a.id))
        handoff.eraseFinished(listOf(a.id), page1, nowMs = 0L)

        handoff.evictSettled(listOf(a, b), page1)
        assertEquals(listOf(b), handoff.visibleStrokes(listOf(a, b), page1))

        handoff.evictSettled(listOf(b), page1)
        assertEquals(emptyMap(), handoff.erasedAwaitingCommit.value)
    }

    @Test
    fun `switching pages does not evict an erased stroke awaiting commit on another page`() {
        val page2Stroke = stroke("e_p2")
        handoff.eraseFinished(listOf(a.id), page1, nowMs = 0L)

        // Switching to page2 checks page2's committed strokes (which never included a); must not evict page1's erase.
        handoff.evictSettled(listOf(page2Stroke), page2)
        assertEquals(listOf(b), handoff.visibleStrokes(listOf(a, b), page1))

        // Only when page1 commits without a does erasedAwaitingCommit clear.
        handoff.evictSettled(listOf(b), page1)
        assertEquals(emptyMap(), handoff.erasedAwaitingCommit.value)
    }

    @Test
    fun `entries the caller never confirms expire after the timeout`() {
        handoff.addFinished(listOf(PendingStroke(page1, b, sinceMs = 100L)))
        handoff.eraseFinished(listOf(a.id), page1, nowMs = 500L)
        assertEquals(100L, handoff.oldestSinceMs())
        // Pending b shows; erased a stays hidden.
        assertEquals(listOf(b), handoff.visibleStrokes(listOf(a), page1))

        handoff.expire(nowMs = 1_099L)
        assertEquals(listOf(b), handoff.visibleStrokes(listOf(a), page1))

        handoff.expire(nowMs = 1_100L)
        assertEquals(emptyList(), handoff.visibleStrokes(listOf(a), page1))
        assertEquals(500L, handoff.oldestSinceMs())

        handoff.expire(nowMs = 1_500L)
        assertEquals(listOf(a), handoff.visibleStrokes(listOf(a), page1))
        assertNull(handoff.oldestSinceMs())
    }

    private fun stroke(id: String): Element.Stroke = Element.Stroke(
        id = ElementId(id),
        bounds = Bounds(0.0, 0.0, 10.0, 10.0),
        brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
        points = listOf(StrokePoint(0.0, 0.0, 0.5, 0L)),
    )
}
