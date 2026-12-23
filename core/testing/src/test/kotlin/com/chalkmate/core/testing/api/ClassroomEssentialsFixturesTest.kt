package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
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
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClassroomEssentialsFixturesTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `fakeBoardPdfExporter supports success, delay, failure injection, and reset`() = runTest {
        val exporter = FakeBoardPdfExporter()
        val board = Board(BoardId("b_pdf1"), listOf(Page(PageId("p_1")), Page(PageId("p_2"))))

        exporter.delayMs = 500L
        val deferred = async { exporter.export(board) }
        runCurrent()
        assertFalse(deferred.isCompleted)
        advanceTimeBy(500L)
        runCurrent()
        val exported = deferred.await()
        assertEquals(2, exported.pageCount)
        assertEquals(listOf(board.id), exporter.exportedBoardIds)

        exporter.failNextWith(IOException("disk full"))
        assertFailsWith<IOException> { exporter.export(board) }
        assertEquals(1, exporter.exportedBoards.size)

        exporter.reset()
        assertTrue(exporter.exportedBoards.isEmpty())
        assertEquals(0L, exporter.delayMs)
    }

    @Test
    fun `pageBackgroundFixtures validate against CanvasOpJson and UndoRedoHistory`() {
        PageBackgroundFixtures.allNamed().forEach { (name, ops) ->
            val boardId = ops.first().boardId
            ops.forEach { op ->
                assertEquals(op, CanvasOpJson.decodeOp(CanvasOpJson.encodeOp(op)), "JSON mismatch in $name")
            }
            val snapshot = UndoRedoHistory.rebuild(boardId, ops)
            assertEquals(
                listOf(PageBackground.GRID, PageBackground.RULED, PageBackground.GRID, PageBackground.DOTS),
                snapshot.board.pages.map { it.background },
                "Unexpected final backgrounds in $name",
            )
            assertTrue(snapshot.canUndo)
        }
    }

    @Test
    fun `fakeSessionSettingsRepository persists themeMode and defaultPageBackground`() = runTest {
        val repo = FakeSessionSettingsRepository()
        repo.updateSettings {
            it.withThemeMode(ThemeMode.LIGHT).withDefaultPageBackground(PageBackground.RULED)
        }
        val settings = repo.getSettings()
        assertEquals(ThemeMode.LIGHT, settings.themeMode)
        assertEquals(PageBackground.RULED, settings.defaultPageBackground)
    }
}
