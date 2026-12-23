package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Instant

class ClassroomEssentialsUseCasesTest {
    @Test
    fun `session settings defaults and transitions cover themeMode and defaultPageBackground`() = runTest {
        val settingsRepo = FakeSessionSettingsRepository()
        val initial = settingsRepo.getSettings()
        assertEquals(ThemeMode.SYSTEM, initial.themeMode)
        assertEquals(PageBackground.PLAIN, initial.defaultPageBackground)

        val observeTheme = ObserveThemeModeUseCase(settingsRepo)
        UpdateThemeModeUseCase(settingsRepo)(ThemeMode.DARK)
        UpdateDefaultPageBackgroundUseCase(settingsRepo)(PageBackground.DOTS)
        UpdateStylusOnlyUseCase(settingsRepo)(true)

        assertEquals(ThemeMode.DARK, observeTheme().first())
        val updated = settingsRepo.getSettings()
        assertEquals(PageBackground.DOTS, updated.defaultPageBackground)
        assertEquals(true, updated.stylusOnly)
    }

    @Test
    fun `setPageBackground appends 1_3 op, suppresses no-op, and rejects missing board or page`() = runTest {
        val h = Harness()
        val board = h.createBoard(background = PageBackground.RULED)
        val pageId = board.pages.single().id
        assertEquals(PageBackground.RULED, h.repository.getBoard(board.id)!!.pages.single().background)
        val writesAfterCreate = h.repository.writeCount

        assertNull(h.setPageBackground(board.id, pageId, PageBackground.RULED))
        assertEquals(writesAfterCreate, h.repository.writeCount)

        val op = assertIs<CanvasOp.SetPageBackground>(h.setPageBackground(board.id, pageId, PageBackground.GRID))
        assertEquals(CanvasOp.SCHEMA_VERSION_1_3, op.schemaVersion)
        assertEquals(PageBackground.GRID, op.background)
        assertEquals(Author.Teacher(h.teacherIdProvider.getOrCreateTeacherId()), op.author)
        assertEquals(PageBackground.GRID, h.repository.getBoard(board.id)!!.pages.single().background)

        assertFailsWith<IllegalArgumentException> {
            h.setPageBackground(BoardId("b_missing"), pageId, PageBackground.DOTS)
        }
        assertFailsWith<IllegalArgumentException> {
            h.setPageBackground(board.id, PageId("p_missing"), PageBackground.DOTS)
        }
    }

    @Test
    fun `exportBoardPdf delegates non-empty board and rejects missing or empty boards`() = runTest {
        val h = Harness()
        val board = h.createBoard(background = PageBackground.GRID)
        val exportedBoards = mutableListOf<Board>()
        val exporter = BoardPdfExporter { target ->
            exportedBoards += target
            ExportedPdf(
                fileName = "board.pdf",
                pageCount = target.pages.size,
                sizeBytes = 2048L,
                shareHandle = "handle_1",
            )
        }
        val useCase = ExportBoardPdfUseCase(h.repository, exporter)
        val result = useCase(board.id)
        assertEquals("board.pdf", result.fileName)
        assertEquals(1, result.pageCount)
        assertEquals(listOf(board.id), exportedBoards.map { it.id })

        assertFailsWith<IllegalArgumentException> { useCase(BoardId("b_missing")) }
        assertFailsWith<IllegalArgumentException> { ExportedPdf("", 1, 100L, "h") }
        assertFailsWith<IllegalArgumentException> { ExportedPdf("a.pdf", 0, 100L, "h") }
        assertFailsWith<IllegalArgumentException> { ExportedPdf("a.pdf", 1, 0L, "h") }
        assertFailsWith<IllegalArgumentException> { ExportedPdf("a.pdf", 1, 100L, "") }

        val emptyBoardId = BoardId("b_empty")
        val pageId = PageId("p_only")
        h.repository.appendAll(
            listOf(
                CanvasOp.CreatePage(
                    opId = h.ids.nextOpId(),
                    boardId = emptyBoardId,
                    pageId = pageId,
                    author = Author.System(SystemReason.TEMPLATE),
                    page = PageSpec(index = 0, background = PageBackground.PLAIN),
                    createdAt = h.clock.now(),
                ),
                CanvasOp.RemovePage(
                    opId = h.ids.nextOpId(),
                    boardId = emptyBoardId,
                    pageId = pageId,
                    author = Author.Teacher(h.teacherIdProvider.getOrCreateTeacherId()),
                    createdAt = h.clock.now(),
                ),
            ),
        )
        assertFailsWith<IllegalArgumentException> { useCase(emptyBoardId) }
    }

    private class Harness {
        val clock = FakeClock(Instant.parse("2026-12-22T18:10:00Z"))
        val ids = FakeIdGenerator()
        val teacherIdProvider = FakeTeacherIdProvider(idGenerator = ids)
        val repository = FakeBoardRepository()
        val createBoard = CreateBoardUseCase(repository, FakeBoardTitleFormatter(), ids, clock)
        val setPageBackground = SetPageBackgroundUseCase(repository, repository, teacherIdProvider, ids, clock)
    }
}
