package com.chalkmate.core.domain.api

import com.chalkmate.core.model.ColorToken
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

class InsertClassroomDiagramUseCaseTest {
    @Test
    fun `inserts all 15 diagram presets inside page bounds as single undoable groups`() = runTest {
        assertEquals(15, ClassroomDiagramKind.entries.size)
        DiagramCategory.entries.forEach { category ->
            assertTrue(ClassroomDiagramKind.entries.any { it.category == category }, "Missing diagrams for $category")
        }
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ids = FakeIdGenerator()
        val repo = FakeBoardRepository()
        val teacher = FakeTeacherIdProvider()
        val open = OpenOrCreateBoardUseCase(repo, repo, ids)
        val undo = UndoUseCase(repo, repo, ids, FakeDispatcherProvider(dispatcher), teacherIdProvider = teacher)
        val useCase = InsertClassroomDiagramUseCase(repo, repo, teacher, ids)
        val boardId = open(null).id
        val pageId = repo.getBoard(boardId)!!.pages.first().id

        ClassroomDiagramKind.entries.forEach { kind ->
            val ops = useCase(boardId, pageId, kind, ColorToken("ink.default"))
            assertTrue(ops.isNotEmpty(), "Expected ops for $kind")
            val groupId = ops.first().groupId
            assertNotNull(groupId)
            assertTrue(ops.all { it.groupId == groupId })
            ops.forEach { op ->
                val b = op.element.bounds
                assertTrue(b.x >= 0.0 && b.y >= 0.0)
                assertTrue(b.x + b.w <= Page.WIDTH + 0.01)
                assertTrue(b.y + b.h <= Page.HEIGHT + 0.01)
            }
            undo(boardId)
            assertEquals(0, repo.getBoard(boardId)!!.pages.first().elements.size, "Undo should clear $kind")
        }
    }
}
