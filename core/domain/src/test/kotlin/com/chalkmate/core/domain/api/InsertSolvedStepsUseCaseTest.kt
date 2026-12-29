package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class InsertSolvedStepsUseCaseTest {
    @Test
    fun `inserts solved equation and steps as one undoable group inside page bounds`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ids = FakeIdGenerator()
        val repo = FakeBoardRepository()
        val teacher = FakeTeacherIdProvider()
        val open = OpenOrCreateBoardUseCase(repo, repo, ids)
        val boardId = open(null).id
        val pageId = repo.getBoard(boardId)!!.pages.first().id
        val useCase = InsertSolvedStepsUseCase(repo, repo, teacher, ids)
        val result = MathSolveResult(
            operation = MathOperation.SOLVE,
            variable = "x",
            result = "x = 6",
            latex = "x = 6",
            steps = listOf("Start with 2x + 5 = 17", "Subtract 5", "Divide by 2"),
        )

        val ops = useCase(
            SolvedStepsInsertRequest(
                boardId = boardId,
                pageId = pageId,
                anchorBounds = Bounds(120.0, 820.0, 520.0, 140.0),
                result = result,
                color = ColorToken("ink.blue"),
            ),
        )
        assertEquals(2, ops.size)
        assertNotNull(ops[0].groupId)
        assertEquals(ops[0].groupId, ops[1].groupId)
        ops.forEach { op ->
            val b = op.element.bounds
            assertTrue(b.x >= 0.0 && b.y >= 0.0)
            assertTrue(b.x + b.w <= Page.WIDTH + 0.01)
            assertTrue(b.y + b.h <= Page.HEIGHT + 0.01)
        }
        val textEl = ops[1].element as Element.Text
        assertTrue(textEl.text.contains("1. Start with 2x + 5 = 17"))
        assertTrue(textEl.text.contains("3. Divide by 2"))

        val undo = UndoUseCase(repo, repo, ids, FakeDispatcherProvider(dispatcher), teacherIdProvider = teacher)
        undo(boardId)
        assertTrue(repo.getBoard(boardId)!!.pages.first().elements.isEmpty())
    }
}
