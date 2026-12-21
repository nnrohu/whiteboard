package com.chalkmate.core.data.repository

import com.chalkmate.core.data.room.CanvasOpDao
import com.chalkmate.core.data.room.CanvasOpEntity
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.UserId
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FixtureBoards
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

class RoomBoardRepositoryTest {
    private val dao = FakeCanvasOpDao()
    private val transactions = FakeTransactionRunner(dao)

    private fun repo(testScheduler: kotlinx.coroutines.test.TestCoroutineScheduler) =
        RoomBoardRepository(dao, transactions, FakeDispatcherProvider(testScheduler))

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
    fun `dao surface is strictly append-only with no update or delete methods`() {
        val methods = CanvasOpDao::class.java.declaredMethods.map { it.name }.toSet()
        assertEquals(setOf("insertAll", "getByBoardId", "observeByBoardId", "observeBoardIds"), methods)
    }

    private fun opId(suffix: String): OpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8TA$suffix")
}

private class FakeCanvasOpDao : CanvasOpDao {
    private var nextSeq = 1L
    var requireTransaction: () -> Unit = {}
    private val state = MutableStateFlow<List<CanvasOpEntity>>(emptyList())

    override suspend fun insertAll(entities: List<CanvasOpEntity>) {
        requireTransaction()
        val updated = state.value.toMutableList()
        val seenOpIds = updated.mapTo(HashSet()) { it.opId }
        entities.forEach { entity ->
            if (!seenOpIds.add(entity.opId)) {
                throw IllegalStateException("UNIQUE constraint failed: canvas_ops.op_id=${entity.opId}")
            }
            updated += entity.copy(seq = nextSeq++)
        }
        state.value = updated
    }

    override suspend fun getByBoardId(boardId: String): List<CanvasOpEntity> =
        state.value.filter { it.boardId == boardId }.sortedBy { it.seq }

    override fun observeByBoardId(boardId: String): Flow<List<CanvasOpEntity>> =
        state.map { rows -> rows.filter { it.boardId == boardId }.sortedBy { it.seq } }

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
