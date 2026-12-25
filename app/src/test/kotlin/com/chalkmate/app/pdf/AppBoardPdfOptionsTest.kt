package com.chalkmate.app.pdf

import com.chalkmate.core.domain.api.PdfExportOptions
import com.chalkmate.core.domain.api.PdfExportScope
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppBoardPdfOptionsTest {
    @Test
    fun `toPdfPageLayoutOptions maps scope and flags accurately`() {
        val pageId = PageId("p_123")
        val all = toPdfPageLayoutOptions(PdfExportOptions())
        assertNull(all.pageIds)
        assertTrue(all.includeTitleHeader)
        assertTrue(all.includePageNumbers)

        val current = toPdfPageLayoutOptions(
            PdfExportOptions(
                scope = PdfExportScope.CURRENT_PAGE,
                includeTitleHeader = false,
                includePageNumbers = true,
                currentPageId = pageId,
            ),
        )
        assertEquals(listOf(pageId), current.pageIds)
        assertEquals(false, current.includeTitleHeader)
        assertEquals(true, current.includePageNumbers)
    }

    @Test
    fun `safePdfExportFileName hashes board and current page without raw identifiers`() {
        val boardId = BoardId("b_secretBoard")
        val pageId = PageId("p_secretPage")
        val fullName = safePdfExportFileName(boardId, PdfExportOptions())
        val singleName = safePdfExportFileName(
            boardId,
            PdfExportOptions(scope = PdfExportScope.CURRENT_PAGE, currentPageId = pageId),
        )
        assertNotEquals(fullName, singleName)
        assertTrue("secret" !in fullName && "secret" !in singleName)
        assertTrue(fullName.endsWith(".pdf") && singleName.endsWith(".pdf"))
    }
}
