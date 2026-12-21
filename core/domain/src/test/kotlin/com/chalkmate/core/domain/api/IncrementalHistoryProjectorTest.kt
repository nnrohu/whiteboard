package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class IncrementalHistoryProjectorTest {
    @Test
    fun `100 mixed writes trigger one initial full replay and zero subsequent full replays`() = runTest {
        val repo = FakeBoardRepository()
        val ids = FakeIdGenerator()
        val clock = FakeClock()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val dispatchers = FakeDispatcherProvider(testScheduler)
        val openOrCreate = OpenOrCreateBoardUseCase(repo, repo, ids, clock)
        val addStroke = AddStrokeUseCase(repo, teacherIds, ids, clock)
        val eraseStrokes = EraseStrokesUseCase(repo, teacherIds, ids, clock)
        val undo = UndoUseCase(repo, repo, ids, dispatchers, clock)
        val redo = RedoUseCase(repo, repo, ids, dispatchers, clock)

        val board = openOrCreate()
        val pageId = board.pages.single().id
        val liveIds = mutableListOf<Element.Stroke>()

        var fullReplays = 0
        val deltas = mutableListOf<Int>()
        val projector = IncrementalHistoryProjector(
            boardId = board.id,
            onFullReplay = { fullReplays += 1 },
            onDeltaApplied = { deltas += it },
        )

        val initialOps = repo.getOps(board.id)
        assertEquals(UndoRedoHistory.rebuild(board.id, initialOps), projector.project(initialOps))
        assertEquals(1, fullReplays)
        assertEquals(emptyList(), deltas)

        repeat(WRITE_COUNT) { step ->
            when (step % OP_PATTERN_COUNT) {
                PATTERN_SINGLE_STROKE, PATTERN_EXTRA_STROKE -> {
                    val stroke = newStroke(ids)
                    addStroke(board.id, pageId, stroke)
                    liveIds += stroke
                }

                PATTERN_SPLIT_STROKE -> {
                    val parts = listOf(newStroke(ids), newStroke(ids))
                    addStroke(board.id, pageId, parts)
                    liveIds += parts
                }

                PATTERN_GROUP_ERASE -> {
                    val targets = liveIds.takeLast(2).map { it.id }
                    eraseStrokes(board.id, pageId, targets)
                    liveIds.removeAll { it.id in targets }
                }

                PATTERN_UNDO -> undo.undoGroup(board.id)

                else -> redo.redoGroup(board.id)
            }
            val currentOps = repo.getOps(board.id)
            val projected = assertNotNull(projector.project(currentOps))
            assertEquals(UndoRedoHistory.rebuild(board.id, currentOps), projected)
        }

        assertEquals(1, fullReplays)
        assertEquals(WRITE_COUNT, deltas.size)
    }

    @Test
    fun `identical emission returns cached snapshot and divergence or empty resets cleanly`() = runTest {
        val repo = FakeBoardRepository()
        val ids = FakeIdGenerator()
        val clock = FakeClock()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val board = OpenOrCreateBoardUseCase(repo, repo, ids, clock)()
        val pageId = board.pages.single().id
        val addStroke = AddStrokeUseCase(repo, teacherIds, ids, clock)
        addStroke(board.id, pageId, newStroke(ids))

        var fullReplays = 0
        var deltaCalls = 0
        val projector = IncrementalHistoryProjector(
            boardId = board.id,
            onFullReplay = { fullReplays += 1 },
            onDeltaApplied = { deltaCalls += 1 },
        )

        val ops = repo.getOps(board.id)
        val first = assertNotNull(projector.project(ops))
        val cached = assertNotNull(projector.project(ops.toList()))
        assertSame(first, cached)
        assertEquals(1, fullReplays)
        assertEquals(0, deltaCalls)

        // Replacement at same length triggers a full replay.
        val replaced = listOf(ops.first(), (ops.last() as CanvasOp.AddElement).copy(opId = ids.nextOpId()))
        assertEquals(UndoRedoHistory.rebuild(board.id, replaced), projector.project(replaced))
        assertEquals(2, fullReplays)

        // Divergence (truncated prefix) triggers a full replay.
        val truncated = ops.take(1)
        assertEquals(UndoRedoHistory.rebuild(board.id, truncated), projector.project(truncated))
        assertEquals(3, fullReplays)

        // Empty list clears state cleanly.
        assertNull(projector.project(emptyList()))
        assertEquals(UndoRedoHistory.rebuild(board.id, ops), projector.project(ops))
        assertEquals(4, fullReplays)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `observeBoardHistory isolates projector state per collector`() = runTest {
        val repo = FakeBoardRepository()
        val ids = FakeIdGenerator()
        val clock = FakeClock()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val dispatchers = FakeDispatcherProvider(UnconfinedTestDispatcher(testScheduler))
        val board = OpenOrCreateBoardUseCase(repo, repo, ids, clock)()
        val pageId = board.pages.single().id
        val flow = ObserveBoardHistoryUseCase(repo, dispatchers)(board.id)

        val firstCollector = mutableListOf<UndoRedoHistory.Snapshot?>()
        val secondCollector = mutableListOf<UndoRedoHistory.Snapshot?>()
        val job1 = backgroundScope.launch(dispatchers.main) { flow.toList(firstCollector) }
        val job2 = backgroundScope.launch(dispatchers.main) { flow.toList(secondCollector) }
        advanceUntilIdle()

        AddStrokeUseCase(repo, teacherIds, ids, clock)(board.id, pageId, newStroke(ids))
        advanceUntilIdle()

        val expected = UndoRedoHistory.rebuild(board.id, repo.getOps(board.id))
        assertEquals(2, firstCollector.size)
        assertEquals(2, secondCollector.size)
        assertEquals(expected, firstCollector.last())
        assertEquals(expected, secondCollector.last())
        job1.cancel()
        job2.cancel()
    }

    private fun newStroke(ids: FakeIdGenerator): Element.Stroke = Element.Stroke(
        id = ids.nextElementId(),
        bounds = Bounds(10.0, 20.0, 40.0, 15.0),
        brush = Brush(BrushFamily.PEN, PEN_SIZE, ColorToken("ink.default")),
        points = listOf(StrokePoint(10.0, 20.0, 0.5, 0L), StrokePoint(50.0, 35.0, 0.6, 8L)),
    )

    private companion object {
        const val WRITE_COUNT = 100
        const val OP_PATTERN_COUNT = 6
        const val PATTERN_SINGLE_STROKE = 0
        const val PATTERN_EXTRA_STROKE = 1
        const val PATTERN_SPLIT_STROKE = 2
        const val PATTERN_GROUP_ERASE = 3
        const val PATTERN_UNDO = 4
        const val PEN_SIZE = 4.0
    }
}
