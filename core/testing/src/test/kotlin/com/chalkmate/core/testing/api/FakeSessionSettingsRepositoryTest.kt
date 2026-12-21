package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FakeSessionSettingsRepositoryTest {
    @Test
    fun `observes defaults, updates atomically, and injects failures cleanly`() = runTest {
        val repo = FakeSessionSettingsRepository()
        assertEquals(SessionSettings(), repo.getSettings())
        assertEquals(0, repo.updateCount)

        val boardId = BoardId("b_1")
        val pageId = PageId("p_1")
        repo.updateSettings {
            it.withLastLocation(boardId, pageId)
                .selectInkingToolAndColor(DrawingTool.HIGHLIGHTER, ColorToken("highlight.pink"))
        }

        val current = repo.observeSettings().first()
        assertEquals(boardId, current.lastBoardId)
        assertEquals(pageId, current.lastPageId)
        assertEquals(DrawingTool.HIGHLIGHTER, current.selectedTool)
        assertEquals(ColorToken("highlight.pink"), current.highlighterColor)
        assertEquals(1, repo.updateCount)

        repo.failNextUpdateWith(IllegalStateException("disk full"))
        assertFailsWith<IllegalStateException> {
            repo.updateSettings { it.withSelectedTool(DrawingTool.ERASER) }
        }
        assertEquals(current, repo.getSettings())
        assertEquals(1, repo.updateCount)

        repo.reset()
        assertEquals(SessionSettings(), repo.observeSettings().first())
        assertEquals(0, repo.updateCount)
    }

    @Test
    fun `persists stylusOnly across updates, observers, failure rollback, and reset`() = runTest {
        val repo = FakeSessionSettingsRepository()
        assertEquals(false, repo.getSettings().stylusOnly)

        repo.updateSettings { it.withStylusOnly(true) }
        assertEquals(true, repo.getSettings().stylusOnly)
        assertEquals(true, repo.observeSettings().first().stylusOnly)

        repo.failNextUpdateWith(IllegalStateException("io error"))
        assertFailsWith<IllegalStateException> {
            repo.updateSettings { it.withStylusOnly(false) }
        }
        assertEquals(true, repo.getSettings().stylusOnly)

        repo.reset()
        assertEquals(false, repo.observeSettings().first().stylusOnly)
    }
}
