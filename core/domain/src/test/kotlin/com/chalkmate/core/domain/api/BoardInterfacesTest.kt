package com.chalkmate.core.domain.api

import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Instant

class BoardInterfacesTest {
    @Test
    fun `BoardSummary defaults createdAt to lastChangedAt and allows zero counters`() {
        val created = Instant.parse("2026-12-21T09:00:00Z")
        val changed = Instant.parse("2026-12-21T10:42:00Z")

        val summary = BoardSummary(
            id = BoardId("b_1"),
            title = null,
            pageCount = 0,
            lastChangedAt = changed,
            lastSeq = 0L,
        )
        assertEquals(changed, summary.createdAt)
        assertEquals(0, summary.pageCount)
        assertEquals(0L, summary.lastSeq)

        val withCreated = BoardSummary(
            id = BoardId("b_2"),
            title = "Fractions",
            pageCount = 3,
            lastChangedAt = changed,
            lastSeq = 42L,
            createdAt = created,
        )
        assertEquals(created, withCreated.createdAt)
        assertEquals("Fractions", withCreated.title)
    }

    @Test
    fun `BoardSummary rejects negative pageCount or lastSeq`() {
        val instant = Instant.parse("2026-12-21T10:42:00Z")

        assertFailsWith<IllegalArgumentException> {
            BoardSummary(
                id = BoardId("b_1"),
                title = "Valid",
                pageCount = -1,
                lastChangedAt = instant,
                lastSeq = 0L,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            BoardSummary(
                id = BoardId("b_1"),
                title = "Valid",
                pageCount = 1,
                lastChangedAt = instant,
                lastSeq = -1L,
            )
        }
    }

    @Test
    fun `PageRevision allows zero lastSeq and rejects negative lastSeq`() {
        val revision = PageRevision(boardId = BoardId("b_1"), pageId = PageId("p_1"), lastSeq = 0L)
        assertEquals(0L, revision.lastSeq)

        assertFailsWith<IllegalArgumentException> {
            PageRevision(boardId = BoardId("b_1"), pageId = PageId("p_1"), lastSeq = -1L)
        }
    }
}
