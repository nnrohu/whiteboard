package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FlipSelectionUseCaseTest {
    @Test
    fun `flips single stroke horizontally and restores on undo`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ids = FakeIdGenerator()
        val repo = FakeBoardRepository()
        val teacher = FakeTeacherIdProvider()
        val boardId = OpenOrCreateBoardUseCase(repo, repo, ids)(null).id
        val pageId = repo.getBoard(boardId)!!.pages.first().id
        val addStroke = AddStrokeUseCase(repo, teacher, ids)
        val stroke = Element.Stroke(
            id = ids.nextElementId(),
            bounds = Bounds(100.0, 200.0, 200.0, 100.0),
            brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.blue")),
            points = listOf(
                StrokePoint(100.0, 200.0, 0.5, 0L),
                StrokePoint(300.0, 250.0, 0.5, 10L),
                StrokePoint(160.0, 300.0, 0.5, 20L),
            ),
        )
        addStroke(boardId, pageId, stroke)

        val flip = FlipSelectionUseCase(repo, repo, teacher, ids)
        val undo = UndoUseCase(repo, repo, ids, FakeDispatcherProvider(dispatcher), teacherIdProvider = teacher)

        val ops = flip(boardId, pageId, setOf(stroke.id), FlipAxis.HORIZONTAL)
        assertEquals(1, ops.size)
        val flipped = assertIs<Element.Stroke>(repo.getBoard(boardId)!!.pages.first().elements.single())
        assertEquals(300.0, flipped.points[0].x, 0.001)
        assertEquals(100.0, flipped.points[1].x, 0.001)
        assertEquals(240.0, flipped.points[2].x, 0.001)

        undo(boardId)
        val restored = assertIs<Element.Stroke>(repo.getBoard(boardId)!!.pages.first().elements.single())
        assertEquals(100.0, restored.points[0].x, 0.001)
        assertEquals(300.0, restored.points[1].x, 0.001)
    }

    @Test
    fun `keeps lone text unflipped and reflects multi-element positions in one group`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ids = FakeIdGenerator()
        val repo = FakeBoardRepository()
        val teacher = FakeTeacherIdProvider()
        val boardId = OpenOrCreateBoardUseCase(repo, repo, ids)(null).id
        val pageId = repo.getBoard(boardId)!!.pages.first().id
        val addText = AddTextUseCase(repo, repo, teacher, ids)
        val addStroke = AddStrokeUseCase(repo, teacher, ids)
        val textOp = addText(
            boardId = boardId,
            pageId = pageId,
            bounds = Bounds(100.0, 200.0, 120.0, 60.0),
            rawText = "Hello",
            color = ColorToken("ink.blue"),
        )
        val flip = FlipSelectionUseCase(repo, repo, teacher, ids)
        assertFalse(canFlipSelection(listOf(textOp.element)))
        assertTrue(flip(boardId, pageId, setOf(textOp.element.id), FlipAxis.HORIZONTAL).isEmpty())

        val stroke = Element.Stroke(
            id = ids.nextElementId(),
            bounds = Bounds(500.0, 200.0, 100.0, 60.0),
            brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.blue")),
            points = listOf(StrokePoint(500.0, 200.0, 0.5, 0L), StrokePoint(600.0, 260.0, 0.5, 8L)),
        )
        addStroke(boardId, pageId, stroke)

        val ops = flip(boardId, pageId, setOf(textOp.element.id, stroke.id), FlipAxis.HORIZONTAL)
        assertEquals(2, ops.size)
        assertNotNull(ops[0].groupId)
        assertEquals(ops[0].groupId, ops[1].groupId)
        val elements = repo.getBoard(boardId)!!.pages.first().elements.associateBy { it.id }
        assertEquals(480.0, elements.getValue(textOp.element.id).bounds.x, 0.001)
        assertEquals(100.0, elements.getValue(stroke.id).bounds.x, 0.001)

        val undo = UndoUseCase(repo, repo, ids, FakeDispatcherProvider(dispatcher), teacherIdProvider = teacher)
        undo(boardId)
        val undone = repo.getBoard(boardId)!!.pages.first().elements.associateBy { it.id }
        assertEquals(100.0, undone.getValue(textOp.element.id).bounds.x, 0.001)
        assertEquals(500.0, undone.getValue(stroke.id).bounds.x, 0.001)
    }
}
