package com.chalkmate.core.ink

import com.chalkmate.core.ink.api.InkPdfExporter
import com.chalkmate.core.ink.api.PdfPageLayoutOptions
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class RotationAndPdfOptionsInkTest {
    @Test
    fun `resolveExportPages filters by pageIds or returns all pages`() {
        val p1 = PageId("p_1")
        val p2 = PageId("p_2")
        val board = Board(
            id = BoardId("b_1"),
            pages = listOf(
                Page(id = p1, background = PageBackground.PLAIN, elements = emptyList()),
                Page(id = p2, background = PageBackground.GRID, elements = emptyList()),
            ),
            title = "Optics Lesson",
        )
        assertEquals(listOf(p1, p2), InkPdfExporter.resolveExportPages(board, PdfPageLayoutOptions()).map { it.id })
        assertEquals(
            listOf(p2),
            InkPdfExporter.resolveExportPages(board, PdfPageLayoutOptions(pageIds = listOf(p2))).map { it.id },
        )
    }
}
