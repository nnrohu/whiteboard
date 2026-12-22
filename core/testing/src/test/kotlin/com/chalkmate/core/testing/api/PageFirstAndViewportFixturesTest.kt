package com.chalkmate.core.testing.api

import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.Viewport
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PageFirstAndViewportFixturesTest {
    @Test
    fun `all page-first fixtures are deterministic, valid, and JSON round-trip`() {
        val named = PageFirstFixtureLogs.allNamed()
        assertEquals(setOf("deleted_page", "cross_page_undo_redo", "grouped_page_ops"), named.keys)

        named.forEach { (name, ops) ->
            assertEquals(ops, PageFirstFixtureLogs.allNamed()[name], "Deterministic: $name")
            UndoRedoHistory.validateAppendAll(ops.first().boardId, emptyList(), ops)
            assertEquals(ops, CanvasOpJson.decodeOps(CanvasOpJson.encodeOps(ops)), "JSON round-trip: $name")
        }
    }

    @Test
    fun `page-first ops reduce to the exact same page as full replay across every fixture board and page`() = runTest {
        val allBoards = linkedMapOf<String, List<CanvasOp>>().apply {
            putAll(FixtureBoards.allNamed())
            putAll(GroupFixtureLogs.allValidNamed())
            putAll(BoardFixtureLogs.allMultiBoardNamed())
            putAll(PageFirstFixtureLogs.allNamed())
        }

        allBoards.forEach { (name, ops) ->
            val boardId = ops.first().boardId
            val repo = FakeBoardRepository(ops)
            val fullBoard = BoardReducer.reduce(boardId, ops)
            val allPageIds = ops.mapNotNull { it.pageId }.distinct()
            assertTrue(allPageIds.isNotEmpty(), "Expected pages in $name")

            allPageIds.forEach { pageId ->
                val expectedPage = fullBoard.pages.find { it.id == pageId }
                val pageOps = repo.getPageOps(boardId, pageId)
                assertTrue(pageOps.isNotEmpty(), "Expected ops for $name/${pageId.value}")
                assertTrue(pageOps.all { it.pageId == pageId }, "No cross-page or title ops in $name/${pageId.value}")
                val actualPage = reduceIsolatedPage(boardId, pageOps)
                assertEquals(expectedPage, actualPage, "Page-first mismatch for $name/${pageId.value}")
            }
            assertEquals(allPageIds.size, repo.pageReadCount, "pageReadCount for $name")
            assertEquals(0, repo.fullReadCount, "fullReadCount must stay 0 for $name")
        }
    }

    @Test
    fun `deleted page fixture reduces to null page while cross-page undo keeps active pages`() = runTest {
        val deletedOps = PageFirstFixtureLogs.deletedPageBoard()
        val deletedBoardId = deletedOps.first().boardId
        val deletedRepo = FakeBoardRepository(deletedOps)
        val removedPageId = deletedOps.filterIsInstance<CanvasOp.RemovePage>().single().pageId
        assertNull(reduceIsolatedPage(deletedBoardId, deletedRepo.getPageOps(deletedBoardId, removedPageId)))
        assertEquals(1, BoardReducer.reduce(deletedBoardId, deletedOps).pages.size)

        val undoOps = PageFirstFixtureLogs.crossPageUndoRedoBoard()
        assertTrue(undoOps.any { it.revertsOpId != null })
        val groupOps = PageFirstFixtureLogs.groupedPageOpsBoard()
        assertTrue(groupOps.count { it.groupId != null && it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 } >= 6)
    }

    @Test
    fun `viewport fixtures cover fit, 2x centered, and all four clamped 4x corners`() {
        val named = ViewportFixtures.allNamed()
        assertEquals(
            setOf("fit", "2x_centered", "4x_top_left", "4x_top_right", "4x_bottom_left", "4x_bottom_right"),
            named.keys,
        )
        named.forEach { (name, viewport) ->
            assertEquals(viewport.clamped(), viewport, "Already clamped: $name")
        }

        assertEquals(Viewport(1.0, 0.0, 0.0), ViewportFixtures.FIT)
        assertTrue(ViewportFixtures.FIT.isFit)
        assertEquals(Viewport(2.0, 400.0, 225.0), ViewportFixtures.ZOOM_2X_CENTERED)
        assertEquals(Viewport(4.0, 0.0, 0.0), ViewportFixtures.ZOOM_4X_TOP_LEFT)
        assertEquals(Viewport(4.0, Page.WIDTH - 400.0, 0.0), ViewportFixtures.ZOOM_4X_TOP_RIGHT)
        assertEquals(Viewport(4.0, 0.0, Page.HEIGHT - 225.0), ViewportFixtures.ZOOM_4X_BOTTOM_LEFT)
        assertEquals(Viewport(4.0, Page.WIDTH - 400.0, Page.HEIGHT - 225.0), ViewportFixtures.ZOOM_4X_BOTTOM_RIGHT)
        assertFalse(ViewportFixtures.ZOOM_4X_BOTTOM_RIGHT.canZoomIn)
        assertTrue(ViewportFixtures.ZOOM_4X_BOTTOM_RIGHT.canZoomOut)
    }

    private fun reduceIsolatedPage(boardId: BoardId, pageOps: List<CanvasOp>): Page? {
        val normalized = pageOps.map { op ->
            if (op is CanvasOp.CreatePage) op.copy(page = op.page.copy(index = 0)) else op
        }
        return BoardReducer.reduce(boardId, normalized).pages.singleOrNull()
    }
}
