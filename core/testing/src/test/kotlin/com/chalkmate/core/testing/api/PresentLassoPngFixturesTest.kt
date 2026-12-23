package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.ExportedImage
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.LassoHitTest
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PresentLassoPngFixturesTest {
    private val boardId = BoardId("b_png1")
    private val pageId = PageId("p_png1")

    @Test
    fun `fakeBoardImageExporter supports success, failure, overrides, and reset`() = runTest {
        val exporter = FakeBoardImageExporter()
        val ok = exporter.exportPagePng(boardId, pageId)
        assertEquals("image/png", ok.getOrThrow().mimeType)
        assertEquals(listOf(boardId to pageId), exporter.calls)
        val custom = ExportedImage("fake://custom.png", "custom.png", sizeBytes = 512L)
        exporter.succeedNextWith(custom)
        assertEquals(custom, exporter.exportPagePng(boardId, pageId).getOrThrow())
        val error = IOException("encode failed")
        exporter.failNextWith(error)
        assertEquals(error, exporter.exportPagePng(boardId, pageId).exceptionOrNull())
        assertEquals(3, exporter.calls.size)
        exporter.reset()
        assertTrue(exporter.calls.isEmpty())
        assertEquals(0L, exporter.delayMs)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `fakeBoardImageExporter supports hold gate and delayMs suspension`() = runTest {
        val exporter = FakeBoardImageExporter()
        exporter.hold()
        val gated = async { exporter.exportPagePng(boardId, pageId) }
        runCurrent()
        assertFalse(gated.isCompleted)
        assertEquals(listOf(boardId to pageId), exporter.calls)
        exporter.release()
        runCurrent()
        assertTrue(gated.await().isSuccess)
        exporter.delayMs = 250L
        val delayed = async { exporter.exportPagePng(boardId, pageId) }
        runCurrent()
        assertFalse(delayed.isCompleted)
        advanceTimeBy(250L)
        runCurrent()
        assertTrue(delayed.await().isSuccess)
    }

    @Test
    fun `pageTitleFixtures replay via BoardReducer, UndoRedoHistory, and keep explicit null`() {
        val expected = mapOf(
            "setTitle" to PageTitleFixtures.INITIAL_TITLE,
            "renameTitle" to PageTitleFixtures.RENAMED_TITLE,
            "clearTitle" to null,
            "undoClearTitle" to PageTitleFixtures.RENAMED_TITLE,
            "redoClearTitle" to null,
        )
        val named = PageTitleFixtures.allNamed()
        assertEquals(expected.keys, named.keys)
        named.forEach { (name, ops) ->
            ops.forEach { op ->
                val json = CanvasOpJson.encodeOp(op)
                assertEquals(op, CanvasOpJson.decodeOp(json), "JSON mismatch: $name")
                if (op is CanvasOp.SetPageTitle) {
                    assertEquals(CanvasOp.SCHEMA_VERSION_1_4, op.schemaVersion)
                    assertNull(op.groupId)
                    if (op.title == null) assertTrue(json.contains("\"title\":null"))
                }
            }
            val reduced = BoardReducer.reduce(PageTitleFixtures.BOARD_ID, ops)
            assertEquals(expected[name], reduced.pages.single().title, "Title mismatch: $name")
            assertEquals(reduced, UndoRedoHistory.rebuild(PageTitleFixtures.BOARD_ID, ops).board)
        }
    }

    @Test
    fun `lassoFixtures replay cleanly via BoardReducer, UndoRedoHistory, and CanvasOpJson`() {
        val basePage = BoardReducer.reduce(LassoFixtures.BOARD_ID, LassoFixtures.multiStrokePageOps()).pages.single()
        val selectedIds = LassoHitTest.selectStrokes(basePage.elements, LassoFixtures.lassoPolygon())
        assertEquals(2, selectedIds.size)
        val counts = mapOf("multiStrokePage" to 3, "translatedGroup" to 3, "duplicateGroup" to 5, "deleteGroup" to 1)
        LassoFixtures.allNamed().forEach { (name, ops) ->
            ops.forEach { assertEquals(it, CanvasOpJson.decodeOp(CanvasOpJson.encodeOp(it)), "JSON: $name") }
            if (name != "multiStrokePage") {
                val grouped = ops.filter { it.groupId != null }
                assertEquals(2, grouped.size, "Group size: $name")
                assertTrue(grouped.all { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
                assertEquals(1, grouped.map { it.groupId }.toSet().size)
            }
            val reduced = BoardReducer.reduce(LassoFixtures.BOARD_ID, ops)
            assertEquals(counts[name], reduced.pages.single().elements.size, "Count: $name")
            assertEquals(reduced, UndoRedoHistory.rebuild(LassoFixtures.BOARD_ID, ops).board)
        }
        val moved = BoardReducer.reduce(LassoFixtures.BOARD_ID, LassoFixtures.translatedGroupOps()).pages.single()
        val movedS = assertIs<Element.Stroke>(moved.elements.first { it.id == selectedIds.first() })
        val origS = assertIs<Element.Stroke>(basePage.elements.first { it.id == selectedIds.first() })
        assertEquals(origS.bounds.x + LassoFixtures.MOVE_DELTA.dx, movedS.bounds.x)
        assertEquals(origS.bounds.y + LassoFixtures.MOVE_DELTA.dy, movedS.bounds.y)
    }
}
