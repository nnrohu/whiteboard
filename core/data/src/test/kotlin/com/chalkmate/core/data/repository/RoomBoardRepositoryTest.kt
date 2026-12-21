package com.chalkmate.core.data.repository

import com.chalkmate.core.data.room.CanvasOpDao
import com.chalkmate.core.data.room.CanvasOpEntity
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.UserId
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FixtureBoards
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class RoomBoardRepositoryTest {
    private val dao = FakeCanvasOpDao()
    private val transactions = FakeTransactionRunner(dao)
    private var decodedRowCount: Int = 0

    private fun repo(testScheduler: TestCoroutineScheduler) = RoomBoardRepository(
        dao = dao,
        transactions = transactions,
        dispatchers = FakeDispatcherProvider(testScheduler),
        decodeOp = { json ->
            decodedRowCount++
            CanvasOpJson.decodeOp(json)
        },
    )

    @Test
    fun `empty board returns null and empty flows, then commits ops in append order`() = runTest {
        val repository = repo(testScheduler)
        val unknown = BoardId("b_missing")

        assertNull(repository.getBoard(unknown))
        assertEquals(emptyList(), repository.getOps(unknown))
        assertNull(repository.observeBoard(unknown).first())
        assertEquals(emptyList(), repository.observeOps(unknown).first())
        assertEquals(emptyList(), repository.observeBoardIds().first())

        repository.appendAll(emptyList())
        assertEquals(0, transactions.commitCount)
        assertEquals(emptyList(), repository.observeBoardIds().first())

        val boardBOps = FixtureBoards.severalPagesOps()
        val boardB = boardBOps.first().boardId
        val boardAOps = FixtureBoards.onePageOfStrokesOps()
        val boardA = boardAOps.first().boardId

        repository.append(boardBOps.first())
        repository.appendAll(boardBOps.drop(1))
        repository.appendAll(boardAOps)
        assertEquals(3, transactions.commitCount)

        assertEquals(listOf(boardB, boardA), repository.observeBoardIds().first())
        assertEquals(boardBOps, repository.getOps(boardB))
        assertEquals(boardBOps, repository.observeOps(boardB).first())
        val expectedBoardB = BoardReducer.reduce(boardB, boardBOps)
        assertEquals(expectedBoardB, repository.getBoard(boardB))
        assertEquals(expectedBoardB, repository.observeBoard(boardB).first())
    }

    @Test
    fun `rejects multi-board batches, duplicate opIds, and invalid revertsOpId atomically`() = runTest {
        val repository = repo(testScheduler)
        val ops = FixtureBoards.severalPagesOps()
        val boardId = ops.first().boardId
        val eraseOp = ops[ops.lastIndex - 1]
        val undoEraseOp = ops.last() as CanvasOp.AddElement
        repository.appendAll(ops.dropLast(1))
        val baselineRows = dao.rows()

        val otherBoardOp = (ops.first() as CanvasOp.CreatePage).copy(
            opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T9Z"),
            boardId = BoardId("b_other"),
        )
        assertFailsWith<IllegalArgumentException> { repository.appendAll(listOf(undoEraseOp, otherBoardOp)) }
        assertEquals(baselineRows, dao.rows())

        // Unknown revertsOpId
        val badTarget = undoEraseOp.copy(opId = opId("1"), revertsOpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T00"))
        assertFailsWith<InvalidCanvasOpException> { repository.append(badTarget) }

        // Wrong teacher author
        val wrongAuthor = undoEraseOp.copy(opId = opId("2"), author = Author.Teacher(UserId("u_other")))
        assertFailsWith<InvalidCanvasOpException> { repository.append(wrongAuthor) }

        // Wrong inverse payload
        val wrongInverse = CanvasOp.CreatePage(
            opId = opId("3"),
            boardId = boardId,
            pageId = PageId("p_wrong"),
            author = undoEraseOp.author,
            page = PageSpec(index = 0, background = PageBackground.PLAIN),
            createdAt = Instant.parse("2026-12-18T09:10:00Z"),
            revertsOpId = eraseOp.opId,
        )
        assertFailsWith<InvalidCanvasOpException> { repository.append(wrongInverse) }

        // Duplicate opId
        assertFailsWith<InvalidCanvasOpException> { repository.append(eraseOp) }

        // Atomic batch rollback: valid undo op followed by invalid op leaves log untouched
        assertFailsWith<InvalidCanvasOpException> { repository.appendAll(listOf(undoEraseOp, badTarget)) }
        assertEquals(baselineRows, dao.rows())

        // Rollback if transaction commit fails after DAO insert
        transactions.failOnCommit = IllegalStateException("commit failed")
        assertFailsWith<IllegalStateException> { repository.append(undoEraseOp) }
        assertEquals(baselineRows, dao.rows())
    }

    @Test
    fun `undecodable row throws CorruptOpLogException on reads and blocks writes without inserting`() = runTest {
        val repository = repo(testScheduler)
        val corruptOps = FixtureBoards.severalPagesOps()
        val corruptBoardId = corruptOps.first().boardId
        val healthyOps = FixtureBoards.onePageOfStrokesOps()
        val healthyBoardId = healthyOps.first().boardId

        repository.append(corruptOps.first())
        repository.appendAll(healthyOps)
        dao.insertRaw(
            CanvasOpEntity(
                opId = "01J9ZQ4X7M2K8B3N5P6R7S8TBD",
                boardId = corruptBoardId.value,
                payloadJson = "{not valid json",
            ),
        )
        val baselineRows = dao.rows()

        val getOpsError = assertFailsWith<CorruptOpLogException> { repository.getOps(corruptBoardId) }
        assertEquals(corruptBoardId, getOpsError.boardId)
        assertNotNull(getOpsError.cause)

        val getBoardError = assertFailsWith<CorruptOpLogException> { repository.getBoard(corruptBoardId) }
        assertEquals(corruptBoardId, getBoardError.boardId)

        val observeOpsError = assertFailsWith<CorruptOpLogException> {
            repository.observeOps(corruptBoardId).first()
        }
        assertEquals(corruptBoardId, observeOpsError.boardId)

        val observeBoardError = assertFailsWith<CorruptOpLogException> {
            repository.observeBoard(corruptBoardId).first()
        }
        assertEquals(corruptBoardId, observeBoardError.boardId)

        val appendError = assertFailsWith<CorruptOpLogException> { repository.append(corruptOps[1]) }
        assertEquals(corruptBoardId, appendError.boardId)
        assertEquals(baselineRows, dao.rows())

        val appendAllError = assertFailsWith<CorruptOpLogException> { repository.appendAll(corruptOps.drop(1)) }
        assertEquals(corruptBoardId, appendAllError.boardId)
        assertEquals(baselineRows, dao.rows())

        // Other boards remain readable.
        assertEquals(healthyOps, repository.getOps(healthyBoardId))
    }

    @Test
    fun `schema-invalid row failing model init throws CorruptOpLogException`() = runTest {
        val repository = repo(testScheduler)
        val ops = FixtureBoards.onePageOfStrokesOps()
        val boardId = ops.first().boardId
        val invalidVersionJson = """
            {"type":"remove_page","schemaVersion":"1.0","opId":"01J9ZQ4X7M2K8B3N5P6R7S8TBE",
            "boardId":"${boardId.value}","pageId":"p_1","author":{"kind":"system"},
            "createdAt":"2026-12-18T09:00:00Z","groupId":"01J9ZQ4X7M2K8B3N5P6R7S8TBF"}
        """.trimIndent().replace("\n", "")
        dao.insertRaw(
            CanvasOpEntity(
                opId = "01J9ZQ4X7M2K8B3N5P6R7S8TBE",
                boardId = boardId.value,
                payloadJson = invalidVersionJson,
            ),
        )
        val baselineRows = dao.rows()

        val error = assertFailsWith<CorruptOpLogException> { repository.getOps(boardId) }
        assertEquals(boardId, error.boardId)
        assertNotNull(error.cause)

        assertFailsWith<CorruptOpLogException> { repository.append(ops.first()) }
        assertEquals(baselineRows, dao.rows())
    }

    @Test
    fun `one full read and zero re-decodes for open followed by 100 writes including groups`() = runTest {
        val initialOps = FixtureBoards.onePageOfStrokesOps()
        val boardId = initialOps.first().boardId
        val pageId = checkNotNull(initialOps.first().pageId)
        val teacher = initialOps.last().author as Author.Teacher
        seedRawOps(initialOps)

        val repository = repo(testScheduler)
        val observedOps = mutableListOf<List<CanvasOp>>()
        val observedBoards = mutableListOf<Board?>()
        assertNotNull(repository.getBoard(boardId))

        val collectorDispatcher = UnconfinedTestDispatcher(testScheduler)
        val opsJob = backgroundScope.launch(collectorDispatcher) {
            repository.observeOps(boardId).collect(observedOps::add)
        }
        val boardJob = backgroundScope.launch(collectorDispatcher) {
            repository.observeBoard(boardId).collect(observedBoards::add)
        }
        advanceUntilIdle()

        val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(COUNTING_SEED))
        val expectedOps = initialOps.toMutableList()
        repeat(WRITE_ITERATIONS) { index ->
            val batch = if (index % GROUP_WRITE_INTERVAL == 0) {
                val groupId = ids.nextGroupId()
                List(2) {
                    newAddStrokeOp(ids, clock, boardId, pageId, teacher, groupId)
                }
            } else {
                listOf(newAddStrokeOp(ids, clock, boardId, pageId, teacher, groupId = null))
            }
            repository.appendAll(batch)
            expectedOps += batch
            advanceUntilIdle()
        }

        assertEquals(1, dao.getByBoardIdCallCount)
        assertEquals(initialOps.size, decodedRowCount)
        assertEquals(expectedOps, repository.getOps(boardId))
        assertEquals(expectedOps, observedOps.last())
        assertEquals(BoardReducer.reduce(boardId, expectedOps), observedBoards.last())
        opsJob.cancel()
        boardJob.cancel()
    }

    @Test
    fun `cold open handoff from getBoard to observeOps performs one full read and zero delta reads`() = runTest {
        val ops = FixtureBoards.onePageOfStrokesOps()
        val boardId = ops.first().boardId
        seedRawOps(ops)
        val repository = repo(testScheduler)

        val board = repository.getBoard(boardId)
        val observed = repository.observeOps(boardId).first()

        assertEquals(BoardReducer.reduce(boardId, ops), board)
        assertEquals(ops, observed)
        assertEquals(1, dao.getByBoardIdCallCount)
        assertEquals(0, dao.getAfterCallCount)
        assertEquals(ops.size, decodedRowCount)
    }

    @Test
    fun `clearing cache or reopening produces identical board ops and undo history on every fixture`() = runTest {
        val fixtures = FixtureBoards.allNamed() + FixtureBoards.allGroupNamed()
        fixtures.forEach { (name, ops) ->
            val localDao = FakeCanvasOpDao()
            val localTx = FakeTransactionRunner(localDao)
            val boardId = ops.first().boardId
            val repository = RoomBoardRepository(localDao, localTx, FakeDispatcherProvider(testScheduler))
            repository.appendAll(ops)

            val cachedOps = repository.getOps(boardId)
            val cachedBoard = repository.getBoard(boardId)
            val cachedHistory = UndoRedoHistory.rebuild(boardId, cachedOps)

            repository.clearCache(boardId)
            assertEquals(cachedOps, repository.getOps(boardId), "ops mismatch after clearCache($name)")
            assertEquals(cachedBoard, repository.getBoard(boardId), "board mismatch after clearCache($name)")
            assertEquals(
                cachedHistory,
                UndoRedoHistory.rebuild(boardId, repository.getOps(boardId)),
                "history mismatch after clearCache($name)",
            )

            localDao.getByBoardIdCallCount = 0
            val reopened = RoomBoardRepository(localDao, localTx, FakeDispatcherProvider(testScheduler))
            val reopenedOps = reopened.getOps(boardId)
            assertEquals(cachedOps, reopenedOps, "ops mismatch after reopen($name)")
            assertEquals(cachedBoard, reopened.getBoard(boardId), "board mismatch after reopen($name)")
            assertEquals(
                cachedHistory,
                UndoRedoHistory.rebuild(boardId, reopenedOps),
                "history mismatch after reopen($name)",
            )
            assertEquals(1, localDao.getByBoardIdCallCount, "expected single full read on reopen($name)")
        }
    }

    @Test
    fun `store failure after first op of group leaves log and cache unchanged and allows next write`() = runTest {
        val initialOps = FixtureBoards.onePageOfStrokesOps()
        val boardId = initialOps.first().boardId
        val pageId = checkNotNull(initialOps.first().pageId)
        val teacher = initialOps.last().author as Author.Teacher
        val repository = repo(testScheduler)
        repository.appendAll(initialOps)
        val expectedBoard = BoardReducer.reduce(boardId, initialOps)
        assertEquals(expectedBoard, repository.getBoard(boardId))
        val baselineRows = dao.rows()

        val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(FAILURE_SEED))
        val groupId = ids.nextGroupId()
        val failedGroup = listOf(
            newAddStrokeOp(ids, clock, boardId, pageId, teacher, groupId),
            newAddStrokeOp(ids, clock, boardId, pageId, teacher, groupId),
        )
        dao.failAfterInserts = 1

        assertFailsWith<IllegalStateException> { repository.appendAll(failedGroup) }
        assertEquals(baselineRows, dao.rows())
        assertEquals(initialOps, repository.getOps(boardId))
        assertEquals(expectedBoard, repository.getBoard(boardId))
        assertEquals(initialOps, repository.observeOps(boardId).first())

        val followUp = newAddStrokeOp(ids, clock, boardId, pageId, teacher, groupId = null)
        repository.append(followUp)
        assertEquals(initialOps + followUp, repository.getOps(boardId))
        assertEquals(BoardReducer.reduce(boardId, initialOps + followUp), repository.getBoard(boardId))
    }

    @Test
    fun `large board decodes in parallel preserving exact order, board state, and undo history`() = runTest {
        val ops = buildLargeBoardOps(totalOps = LARGE_BOARD_OPS)
        val boardId = ops.first().boardId
        seedRawOps(ops)

        val repository = repo(testScheduler)
        val loadedOps = repository.getOps(boardId)
        val loadedBoard = repository.getBoard(boardId)

        assertEquals(ops, loadedOps)
        assertEquals(BoardReducer.reduce(boardId, ops), loadedBoard)
        assertEquals(UndoRedoHistory.rebuild(boardId, ops), UndoRedoHistory.rebuild(boardId, loadedOps))
        assertEquals(1, dao.getByBoardIdCallCount)
        assertEquals(LARGE_BOARD_OPS, decodedRowCount)
    }

    @Test
    fun `corrupt row in middle or last chunk of large board throws CorruptOpLogException and leaves cache clean`() =
        runTest {
            val baseOps = buildLargeBoardOps(totalOps = LARGE_BOARD_OPS)
            val boardId = baseOps.first().boardId
            val corruptIndices = listOf(LARGE_BOARD_OPS / 2, LARGE_BOARD_OPS - 1)

            corruptIndices.forEach { corruptIndex ->
                val localDao = FakeCanvasOpDao()
                val localTx = FakeTransactionRunner(localDao)
                baseOps.forEachIndexed { index, op ->
                    val payload = if (index == corruptIndex) "{not valid json" else CanvasOpJson.encodeOp(op)
                    localDao.insertRaw(
                        CanvasOpEntity(
                            opId = op.opId.value,
                            boardId = op.boardId.value,
                            payloadJson = payload,
                        ),
                    )
                }
                val baselineRows = localDao.rows()
                val repository = RoomBoardRepository(localDao, localTx, FakeDispatcherProvider(testScheduler))

                val getOpsError = assertFailsWith<CorruptOpLogException> { repository.getOps(boardId) }
                assertEquals(boardId, getOpsError.boardId)
                assertNotNull(getOpsError.cause)

                // Cache must remain empty so a subsequent read retries the DAO instead of returning partial state.
                val getBoardError = assertFailsWith<CorruptOpLogException> { repository.getBoard(boardId) }
                assertEquals(boardId, getBoardError.boardId)
                assertEquals(2, localDao.getByBoardIdCallCount)

                val followUp = baseOps.last()
                val appendError = assertFailsWith<CorruptOpLogException> { repository.append(followUp) }
                assertEquals(boardId, appendError.boardId)
                assertEquals(baselineRows, localDao.rows())
            }
        }

    @Test
    fun `appendAll stores pageId for page ops and null for board-level set_board_title ops`() = runTest {
        val repository = repo(testScheduler)
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(PAGE_ID_SEED))
        val boardId = ids.nextBoardId()
        val pageId = ids.nextPageId()
        val createPage = CanvasOp.CreatePage(
            opId = ids.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = Author.Teacher(ids.nextUserId()),
            page = PageSpec(index = 0, background = PageBackground.PLAIN),
            createdAt = clock.now(),
        )
        val setTitle = CanvasOp.SetBoardTitle(
            opId = ids.nextOpId(),
            boardId = boardId,
            author = createPage.author,
            title = "Algebra 1",
            createdAt = clock.now().also { clock.advanceBy(1.milliseconds) },
        )

        repository.appendAll(listOf(createPage, setTitle))

        val rows = dao.rows()
        assertEquals(2, rows.size)
        assertEquals(pageId.value, rows[0].pageId)
        assertNull(rows[1].pageId)
        assertEquals(listOf(createPage, setTitle), repository.getOps(boardId))
        assertEquals("Algebra 1", repository.getBoard(boardId)?.title)
    }

    @Test
    fun `dao surface is strictly append-only with no update or delete methods`() {
        val methods = CanvasOpDao::class.java.declaredMethods.map { it.name }.toSet()
        assertEquals(
            setOf(
                "insertAll",
                "getByBoardId",
                "getByBoardIdAfter",
                "observeByBoardId",
                "observeMaxSeq",
                "observeBoardIds",
            ),
            methods,
        )
    }

    private fun buildLargeBoardOps(totalOps: Int): List<CanvasOp> {
        val seedOps = FixtureBoards.onePageOfStrokesOps()
        val boardId = seedOps.first().boardId
        val pageId = checkNotNull(seedOps.first().pageId)
        val teacher = seedOps.last().author as Author.Teacher
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(PARALLEL_DECODE_SEED))
        return buildList(totalOps) {
            add(seedOps.first())
            repeat(totalOps - 1) {
                add(newAddStrokeOp(ids, clock, boardId, pageId, teacher, groupId = null))
            }
        }
    }

    private fun seedRawOps(ops: List<CanvasOp>) {
        ops.forEach { op ->
            dao.insertRaw(
                CanvasOpEntity(
                    opId = op.opId.value,
                    boardId = op.boardId.value,
                    payloadJson = CanvasOpJson.encodeOp(op),
                ),
            )
        }
    }

    private fun newAddStrokeOp(
        ids: FakeIdGenerator,
        clock: FakeClock,
        boardId: BoardId,
        pageId: PageId,
        teacher: Author.Teacher,
        groupId: GroupId?,
    ): CanvasOp.AddElement {
        val pts = listOf(
            StrokePoint(STROKE_START, STROKE_START, STROKE_PRESSURE, 0L),
            StrokePoint(STROKE_END, STROKE_END, STROKE_PRESSURE, STROKE_DT_MS),
        )
        val stroke = Element.Stroke(
            id = ids.nextElementId(),
            bounds = Bounds(STROKE_START, STROKE_START, STROKE_SPAN, STROKE_SPAN),
            brush = Brush(BrushFamily.PEN, PEN_WIDTH, ColorToken("ink.default")),
            points = pts,
        )
        val createdAt = clock.now().also { clock.advanceBy(1.milliseconds) }
        return CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, teacher, stroke, createdAt, groupId = groupId)
    }

    private fun opId(suffix: String): OpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8TA$suffix")

    private companion object {
        const val WRITE_ITERATIONS = 100
        const val GROUP_WRITE_INTERVAL = 10
        const val LARGE_BOARD_OPS = 300
        const val COUNTING_SEED = 701L
        const val FAILURE_SEED = 702L
        const val PARALLEL_DECODE_SEED = 703L
        const val PAGE_ID_SEED = 704L
        const val STROKE_START = 10.0
        const val STROKE_END = 30.0
        const val STROKE_SPAN = 20.0
        const val STROKE_PRESSURE = 0.5
        const val STROKE_DT_MS = 8L
        const val PEN_WIDTH = 4.0
    }
}

private class FakeCanvasOpDao : CanvasOpDao {
    private var nextSeq = 1L
    var requireTransaction: () -> Unit = {}
    var getByBoardIdCallCount: Int = 0
    var getAfterCallCount: Int = 0
    var failAfterInserts: Int? = null
    private val state = MutableStateFlow<List<CanvasOpEntity>>(emptyList())

    override suspend fun insertAll(entities: List<CanvasOpEntity>): List<Long> {
        requireTransaction()
        val updated = state.value.toMutableList()
        val seenOpIds = updated.mapTo(HashSet()) { it.opId }
        val assignedSeqs = ArrayList<Long>(entities.size)
        val failAt = failAfterInserts
        entities.forEachIndexed { index, entity ->
            if (!seenOpIds.add(entity.opId)) {
                throw IllegalStateException("UNIQUE constraint failed: canvas_ops.op_id=${entity.opId}")
            }
            val seq = nextSeq++
            updated += entity.copy(seq = seq)
            assignedSeqs += seq
            if (failAt != null && index + 1 == failAt) {
                state.value = updated
                failAfterInserts = null
                throw IllegalStateException("Simulated store failure after $failAt op(s)")
            }
        }
        state.value = updated
        return assignedSeqs
    }

    override suspend fun getByBoardId(boardId: String): List<CanvasOpEntity> {
        getByBoardIdCallCount++
        return state.value.filter { it.boardId == boardId }.sortedBy { it.seq }
    }

    override suspend fun getByBoardIdAfter(boardId: String, afterSeq: Long): List<CanvasOpEntity> {
        getAfterCallCount++
        return state.value.filter { it.boardId == boardId && it.seq > afterSeq }.sortedBy { it.seq }
    }

    override fun observeByBoardId(boardId: String): Flow<List<CanvasOpEntity>> =
        state.map { rows -> rows.filter { it.boardId == boardId }.sortedBy { it.seq } }

    override fun observeMaxSeq(boardId: String): Flow<Long> =
        state.map { rows -> rows.filter { it.boardId == boardId }.maxOfOrNull { it.seq } ?: 0L }

    override fun observeBoardIds(): Flow<List<String>> = state.map { rows ->
        rows.groupBy { it.boardId }.entries.sortedBy { (_, boardRows) -> boardRows.minOf { it.seq } }.map { it.key }
    }

    fun insertRaw(entity: CanvasOpEntity) {
        state.value += entity.copy(seq = nextSeq++)
    }

    fun rows(): List<CanvasOpEntity> = state.value

    fun restore(snapshot: List<CanvasOpEntity>) {
        state.value = snapshot
    }
}

private class FakeTransactionRunner(private val dao: FakeCanvasOpDao) : OpLogTransactionRunner {
    var commitCount: Int = 0
    var active: Boolean = false
    var failOnCommit: Throwable? = null

    init {
        dao.requireTransaction = { check(active) { "DAO insertAll must run inside runInTransaction" } }
    }

    override suspend fun runInTransaction(block: suspend () -> Unit) {
        check(!active) { "Nested transactions are unexpected" }
        val before = dao.rows()
        active = true
        try {
            block()
            failOnCommit?.let { failure ->
                failOnCommit = null
                throw failure
            }
            commitCount++
        } catch (t: Throwable) {
            dao.restore(before)
            throw t
        } finally {
            active = false
        }
    }
}
