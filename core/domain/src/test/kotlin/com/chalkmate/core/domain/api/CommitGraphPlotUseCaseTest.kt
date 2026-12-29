package com.chalkmate.core.domain.api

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

class CommitGraphPlotUseCaseTest {
    @Test
    fun `commits axes curves and optional legend inside page bounds as one undoable group`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ids = FakeIdGenerator()
        val repo = FakeBoardRepository()
        val teacher = FakeTeacherIdProvider()
        val open = OpenOrCreateBoardUseCase(repo, repo, ids)
        val undo = UndoUseCase(repo, repo, ids, FakeDispatcherProvider(dispatcher), teacherIdProvider = teacher)
        val commit = CommitGraphPlotUseCase(repo, repo, teacher, ids)
        val boardId = open(null).id
        val pageId = repo.getBoard(boardId)!!.pages.first().id
        val state = GraphPlotterState(
            series = listOf(
                GraphSeries("f", "a*sin(b*x + c)", ColorToken("ink.blue")),
                GraphSeries("g", "0.5*x", ColorToken("ink.red")),
            ),
            params = mapOf("a" to 2.0, "b" to 1.0, "c" to 0.0),
            includeLegend = true,
        )

        val ops = commit(boardId, pageId, state, ColorToken("ink.default"))
        val groupId = ops.first().groupId
        assertNotNull(groupId)
        assertTrue(ops.all { it.groupId == groupId })
        assertTrue(ops.count { it.element is Element.Stroke } >= 2)
        assertTrue(ops.any { (it.element as? Element.Text)?.text?.contains("f(x) = a*sin(b*x + c)") == true })
        ops.forEach { op ->
            val b = op.element.bounds
            assertTrue(b.x >= 0.0 && b.y >= 0.0)
            assertTrue(b.x + b.w <= Page.WIDTH + 0.01 && b.y + b.h <= Page.HEIGHT + 0.01)
        }
        undo(boardId)
        assertEquals(0, repo.getBoard(boardId)!!.pages.first().elements.size)

        val noLegendOps = commit(boardId, pageId, state.copy(includeLegend = false), ColorToken("ink.default"))
        assertTrue(noLegendOps.none { (it.element as? Element.Text)?.text?.contains("f(x) =") == true })
    }
}
