package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UlidGenerator
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class InkShapeSnapAndTagsTest {
    private val recognizer = DefaultInkShapeRecognizer()

    @Test
    fun `recognizes canonical line, arrow, rectangle, ellipse, and triangle`() {
        val line = strokeOf((0..20).map { i -> (100.0 + i * 15.0) to (200.0 + i * 3.0) })
        assertEquals(ShapeKind.LINE, recognizer.recognize(line)?.kind)

        val arrowPts = buildList {
            for (i in 0..20) add((100.0 + i * 15.0) to 300.0)
            add(360.0 to 260.0)
            add(400.0 to 300.0)
            add(360.0 to 340.0)
        }
        assertEquals(ShapeKind.ARROW, recognizer.recognize(strokeOf(arrowPts))?.kind)

        val rectPts = samplePolygon(
            listOf(100.0 to 100.0, 420.0 to 100.0, 420.0 to 280.0, 100.0 to 280.0, 100.0 to 100.0),
            stepsPerEdge = 12,
        )
        assertEquals(ShapeKind.RECTANGLE, recognizer.recognize(strokeOf(rectPts))?.kind)

        val ellipsePts = (0..48).map { i ->
            val angle = i * 2.0 * Math.PI / 48.0
            (320.0 + 140.0 * cos(angle)) to (260.0 + 90.0 * sin(angle))
        }
        assertEquals(ShapeKind.ELLIPSE, recognizer.recognize(strokeOf(ellipsePts))?.kind)

        val trianglePts = samplePolygon(
            listOf(250.0 to 100.0, 400.0 to 320.0, 100.0 to 320.0, 250.0 to 100.0),
            stepsPerEdge = 14,
        )
        assertEquals(ShapeKind.TRIANGLE, recognizer.recognize(strokeOf(trianglePts))?.kind)
    }

    @Test
    fun `rejects tiny dots, open arcs, and noisy scribbles`() {
        val dot = strokeOf(listOf(50.0 to 50.0, 56.0 to 54.0, 58.0 to 52.0))
        assertNull(recognizer.recognize(dot))

        val openArc = (0..20).map { i ->
            val angle = i * Math.PI / 20.0
            (200.0 + 100.0 * cos(angle)) to (200.0 + 100.0 * sin(angle))
        }
        assertNull(recognizer.recognize(strokeOf(openArc)))

        val scribble = (0..40).map { i ->
            val x = 100.0 + (i % 5) * 45.0
            val y = 100.0 + sin(i * 1.9) * 140.0 + (i % 3) * 30.0
            x to y
        }
        assertNull(recognizer.recognize(strokeOf(scribble)))
    }

    @Test
    fun `SnapSelectionToShapeUseCase swaps stroke atomically under one group and undoes cleanly`() = runTest {
        val repo = TestRepo()
        val ids = TestIds()
        val boardId = ids.nextBoardId()
        val pageId = ids.nextPageId()
        val rectPts = samplePolygon(
            listOf(120.0 to 120.0, 380.0 to 120.0, 380.0 to 260.0, 120.0 to 260.0, 120.0 to 120.0),
            stepsPerEdge = 10,
        )
        val stroke = strokeOf(rectPts, id = ids.nextElementId(), color = "ink.blue", size = 6.0)
        repo.appendAll(
            listOf(
                CanvasOp.CreatePage(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = Author.System(SystemReason.TEMPLATE),
                    page = PageSpec(index = 0, background = PageBackground.PLAIN),
                    createdAt = FixedClock.now(),
                ),
                CanvasOp.AddElement(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = Author.Teacher(ids.teacherId),
                    element = stroke,
                    createdAt = FixedClock.now(),
                ),
            ),
        )

        val snap = SnapSelectionToShapeUseCase(
            boardReader = repo,
            opLogWriter = repo,
            teacherIdProvider = object : TeacherIdProvider {
                override suspend fun getOrCreateTeacherId(): UserId = ids.teacherId
            },
            idGenerator = ids,
            clock = FixedClock,
        )
        val shape = assertNotNull(snap(boardId, pageId, stroke.id).getOrThrow())
        assertEquals(ShapeKind.RECTANGLE, shape.shape)
        assertEquals(ColorToken("ink.blue"), shape.style.stroke)
        assertEquals(6.0, shape.style.strokeWidth)

        val snapOps = repo.opsFor(boardId).takeLast(2)
        val groupId = assertNotNull(snapOps.first().groupId)
        assertEquals(groupId, snapOps.last().groupId)
        assertTrue(snapOps[0] is CanvasOp.RemoveElement)
        assertTrue(snapOps[1] is CanvasOp.AddElement)

        val pendingUndo = assertNotNull(UndoRedoHistory.rebuild(boardId, repo.opsFor(boardId)).nextUndoGroup)
        val undoOps = pendingUndo.toCanvasOps(
            groupId = ids.nextGroupId(),
            nextOpId = ids::nextOpId,
            createdAt = FixedClock.now(),
        )
        repo.appendAll(undoOps)
        val restored = assertNotNull(repo.getBoard(boardId)).pages.single().elements.single()
        assertEquals(stroke, restored)
    }

    @Test
    fun `SetBoardTagsUseCase validates limits, dedupes case-insensitively, copies, and filters`() = runTest {
        val settingsRepo = TestSettingsRepo()
        val setTags = SetBoardTagsUseCase(settingsRepo)
        val copyTags = CopyBoardTagsUseCase(settingsRepo)
        val b1 = BoardId("b_1")
        val b2 = BoardId("b_2")

        val stored = setTags(b1, listOf("  Math ", "math", "Grade 8", "Revision", "Term 1", "Quiz")).getOrThrow()
        assertEquals(listOf("Math", "Grade 8", "Revision", "Term 1", "Quiz"), stored.toList())
        assertTrue(setTags.addTag(b1, "Extra").isFailure)
        assertTrue(setTags.addTag(b1, "a".repeat(MAX_TAG_LENGTH + 1)).isFailure)
        assertTrue(setTags.addTag(b1, "Line1\nLine2").isFailure)

        assertEquals(4, setTags.removeTag(b1, "revision").size)
        copyTags(b1, b2)
        val current = settingsRepo.getSettings()
        assertEquals(current.tagsFor(b1), current.tagsFor(b2))

        val summaries = listOf(
            BoardSummary(b1, "One", 1, FixedClock.now(), 1),
            BoardSummary(b2, "Two", 1, FixedClock.now(), 2),
        )
        assertEquals(listOf(b1, b2), FilterBoardsByTag.filter(summaries, current.boardTags, "MATH").map { it.id })
        assertEquals(
            listOf("Grade 8", "Math", "Quiz", "Term 1"),
            FilterBoardsByTag.distinctTags(listOf(b1), current.boardTags),
        )

        val pruned = current.withoutBoard(b1)
        assertTrue(pruned.tagsFor(b1).isEmpty())
        assertEquals(current.tagsFor(b2), pruned.tagsFor(b2))
    }

    private fun samplePolygon(vertices: List<Pair<Double, Double>>, stepsPerEdge: Int): List<Pair<Double, Double>> =
        buildList {
            for (i in 0 until vertices.size - 1) {
                val (x0, y0) = vertices[i]
                val (x1, y1) = vertices[i + 1]
                for (s in 0 until stepsPerEdge) {
                    val t = s.toDouble() / stepsPerEdge
                    add((x0 + t * (x1 - x0)) to (y0 + t * (y1 - y0)))
                }
            }
            add(vertices.last())
        }

    private fun strokeOf(
        coords: List<Pair<Double, Double>>,
        id: ElementId = ElementId("e_1"),
        color: String = "ink.default",
        size: Double = 4.0,
    ): Element.Stroke {
        val minX = coords.minOf { it.first }
        val minY = coords.minOf { it.second }
        val maxX = coords.maxOf { it.first }
        val maxY = coords.maxOf { it.second }
        return Element.Stroke(
            id = id,
            bounds = Bounds(minX, minY, max(0.0, maxX - minX), max(0.0, maxY - minY)),
            brush = Brush(BrushFamily.PEN, size, ColorToken(color)),
            points = coords.mapIndexed { i, (x, y) -> StrokePoint(x = x, y = y, t = i * 8L) },
        )
    }

    private object FixedClock : Clock {
        override fun now(): Instant = Instant.parse("2026-12-24T12:00:00Z")
    }

    private class TestIds : IdGenerator {
        private val ulid = UlidGenerator(FixedClock, Random(7))
        val teacherId: UserId = ulid.nextUserId()
        override fun nextOpId(): OpId = ulid.nextOpId()
        override fun nextGroupId(): GroupId = ulid.nextGroupId()
        override fun nextBoardId(): BoardId = ulid.nextBoardId()
        override fun nextPageId(): PageId = ulid.nextPageId()
        override fun nextElementId(): ElementId = ulid.nextElementId()
        override fun nextUserId(): UserId = ulid.nextUserId()
        override fun nextRunId(): RunId = ulid.nextRunId()
    }

    private class TestRepo :
        BoardReader,
        OpLogWriter {
        private val logs = MutableStateFlow<Map<BoardId, List<CanvasOp>>>(emptyMap())
        fun opsFor(boardId: BoardId): List<CanvasOp> = logs.value[boardId].orEmpty()
        override fun observeBoardIds(): Flow<List<BoardId>> = logs.map { it.keys.toList() }
        override fun observeBoard(boardId: BoardId): Flow<Board?> =
            logs.map { map -> map[boardId]?.let { UndoRedoHistory.rebuild(boardId, it).board } }
        override suspend fun getBoard(boardId: BoardId): Board? =
            logs.value[boardId]?.let { UndoRedoHistory.rebuild(boardId, it).board }
        override suspend fun append(op: CanvasOp) = appendAll(listOf(op))
        override suspend fun appendAll(ops: List<CanvasOp>) {
            val next = logs.value.toMutableMap()
            ops.groupBy { it.boardId }.forEach { (id, list) -> next[id] = next[id].orEmpty() + list }
            logs.value = next
        }
    }

    private class TestSettingsRepo : SessionSettingsRepository {
        private val state = MutableStateFlow(SessionSettings())
        override fun observeSettings(): Flow<SessionSettings> = state.asStateFlow()
        override suspend fun getSettings(): SessionSettings = state.value
        override suspend fun updateSettings(transform: (SessionSettings) -> SessionSettings) {
            state.value = transform(state.value)
        }
    }
}
