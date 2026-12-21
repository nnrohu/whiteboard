package com.chalkmate.core.data.room

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.data.repository.OpLogTransactionRunner
import com.chalkmate.core.data.repository.RoomBoardRepository
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.OpId
import com.chalkmate.core.testing.api.FixtureBoards
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class ChalkmateDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: ChalkmateDatabase
    private lateinit var repository: RoomBoardRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder<ChalkmateDatabase>(context)
            .addCallback(ChalkmateDatabase.APPEND_ONLY_CALLBACK)
            .build()
        repository = createRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun daoPersistsAndOrdersOpsPerBoardAndRejectsDuplicateOpId() = runTest {
        val dao = db.canvasOpDao()
        val ops = FixtureBoards.severalPagesOps()
        val boardId = ops.first().boardId
        val entities = ops.map { op ->
            CanvasOpEntity(
                opId = op.opId.value,
                boardId = op.boardId.value,
                payloadJson = CanvasOpJson.encodeOp(op),
                pageId = op.pageId?.value,
            )
        }

        dao.insertAll(entities)

        val rows = dao.getByBoardId(boardId.value)
        assertEquals(ops.size, rows.size)
        assertEquals((1L..ops.size.toLong()).toList(), rows.map { it.seq })
        assertEquals(ops.map { it.pageId?.value }, rows.map { it.pageId })
        assertEquals(ops, rows.map { CanvasOpJson.decodeOp(it.payloadJson) })
        assertEquals(rows, dao.observeByBoardId(boardId.value).first())
        assertEquals(listOf(boardId.value), dao.observeBoardIds().first())

        assertFailsWith<SQLiteException> { dao.insertAll(listOf(entities.first().copy(seq = 0L))) }
    }

    @Test
    fun repositoryCommitsTransactionRollsBackInvalidBatchAndRejectsUpdatesAndDeletes() = runTest {
        val severalOps = FixtureBoards.severalPagesOps()
        val boardId = severalOps.first().boardId
        val undoOp = severalOps.last() as CanvasOp.AddElement
        assertNull(repository.getBoard(boardId))

        repository.append(severalOps.first())
        repository.appendAll(severalOps.drop(1).dropLast(1))
        val beforeRollback = repository.getOps(boardId)

        val badTarget = undoOp.copy(
            opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T00"),
            revertsOpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T99"),
        )
        assertFailsWith<InvalidCanvasOpException> { repository.appendAll(listOf(undoOp, badTarget)) }
        assertEquals(beforeRollback, repository.getOps(boardId))

        repository.append(undoOp)
        val expectedBoard = BoardReducer.reduce(boardId, severalOps)
        assertEquals(severalOps, repository.getOps(boardId))
        assertEquals(expectedBoard, repository.getBoard(boardId))
        assertEquals(expectedBoard, repository.observeBoard(boardId).first())

        val writableDb = db.openHelper.writableDatabase
        val updateError = assertFailsWith<SQLiteException> {
            writableDb.execSQL("UPDATE canvas_ops SET payload_json = '{}' WHERE seq = 1")
        }
        assertTrue("append-only" in updateError.message.orEmpty())

        val deleteError = assertFailsWith<SQLiteException> {
            writableDb.execSQL("DELETE FROM canvas_ops WHERE seq = 1")
        }
        assertTrue("append-only" in deleteError.message.orEmpty())
        assertEquals(severalOps, repository.getOps(boardId))
    }

    @Test
    fun fileBackedDatabaseRetainsCommittedOpsAcrossReopen() = runTest {
        val dbName = "chalkmate-test-reopen.db"
        context.deleteDatabase(dbName)
        val ops = FixtureBoards.onePageOfStrokesOps()
        val boardId = ops.first().boardId

        val firstDb = Room.databaseBuilder<ChalkmateDatabase>(context, dbName)
            .addCallback(ChalkmateDatabase.APPEND_ONLY_CALLBACK)
            .build()
        try {
            createRepository(firstDb).appendAll(ops)
        } finally {
            firstDb.close()
        }

        val reopenedDb = Room.databaseBuilder<ChalkmateDatabase>(context, dbName)
            .addCallback(ChalkmateDatabase.APPEND_ONLY_CALLBACK)
            .build()
        try {
            val reopenedRepo = createRepository(reopenedDb)
            assertEquals(ops, reopenedRepo.getOps(boardId))
            assertNotNull(reopenedRepo.getBoard(boardId))
            assertEquals(BoardReducer.reduce(boardId, ops), reopenedRepo.getBoard(boardId))
        } finally {
            reopenedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    private fun createRepository(database: ChalkmateDatabase): RoomBoardRepository = RoomBoardRepository(
        dao = database.canvasOpDao(),
        transactions = OpLogTransactionRunner { block -> database.withTransaction(block) },
        dispatchers = TestIoDispatchers,
    )
}

private object TestIoDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
