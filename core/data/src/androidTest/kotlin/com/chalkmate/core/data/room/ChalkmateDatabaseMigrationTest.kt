package com.chalkmate.core.data.room

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.testing.api.FixtureBoards
import com.chalkmate.core.testing.api.GroupFixtureLogs
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class ChalkmateDatabaseMigrationTest {
    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        instrumentation = InstrumentationRegistry.getInstrumentation(),
        databaseClass = ChalkmateDatabase::class.java,
    )

    @After
    fun tearDown() {
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase(TEST_DB)
    }

    @Test
    fun migrate1To2BackfillsPageIdsAndSummariesAndEnforcesGuardedDelete() {
        val boardAOps = GroupFixtureLogs.pageDeleteOps()
        val boardAId = boardAOps.first().boardId
        val boardBOps = FixtureBoards.severalPagesOps()
        val boardBId = boardBOps.first().boardId
        val allOps = boardAOps + boardBOps

        helper.createDatabase(TEST_DB, VERSION_1).use { db ->
            insertV1Ops(db, allOps)
            installV1Triggers(db)
        }

        helper.runMigrationsAndValidate(TEST_DB, VERSION_2, true, ChalkmateDatabase.MIGRATION_1_2).use { db ->
            assertBackfilledPageIds(db, allOps)
            assertSummaryMatchesRebuild(db, boardAId, boardAOps, expectedLastSeq = boardAOps.size.toLong())
            assertSummaryMatchesRebuild(db, boardBId, boardBOps, expectedLastSeq = allOps.size.toLong())
            assertAppendOnlyAndGuardedDelete(db, boardAId, boardBId, boardBOps.size)
        }
    }

    @Test
    fun migrate1To2SkipsCorruptBoardSummaryWithoutCrashing() {
        val healthyOps = FixtureBoards.onePageOfStrokesOps()
        val healthyBoardId = healthyOps.first().boardId
        val corruptBoardOps = FixtureBoards.emptyBoardOps()
        val corruptBoardId = corruptBoardOps.first().boardId
        val validCorruptRow = corruptBoardOps.first()
        val corruptOpId = "01J9ZQ4X7M2K8B3N5P6R7S8TBD"

        helper.createDatabase(TEST_DB, VERSION_1).use { db ->
            insertV1Ops(db, healthyOps)
            db.execSQL(
                "INSERT INTO canvas_ops (op_id, board_id, payload_json) VALUES (?, ?, ?)",
                arrayOf<Any>(validCorruptRow.opId.value, corruptBoardId.value, CanvasOpJson.encodeOp(validCorruptRow)),
            )
            db.execSQL(
                "INSERT INTO canvas_ops (op_id, board_id, payload_json) VALUES (?, ?, ?)",
                arrayOf<Any>(corruptOpId, corruptBoardId.value, "{not valid json"),
            )
            installV1Triggers(db)
        }

        helper.runMigrationsAndValidate(TEST_DB, VERSION_2, true, ChalkmateDatabase.MIGRATION_1_2).use { db ->
            val corruptRows = queryPageIdsByBoard(db, corruptBoardId.value)
            assertEquals(listOf(validCorruptRow.pageId?.value, null), corruptRows)
            assertEquals(0, queryCount(db, "SELECT COUNT(*) FROM board_summaries WHERE board_id = ?", corruptBoardId))
            assertSummaryMatchesRebuild(db, healthyBoardId, healthyOps, expectedLastSeq = healthyOps.size.toLong())
        }
    }

    private fun insertV1Ops(db: SupportSQLiteDatabase, ops: List<CanvasOp>) {
        ops.forEach { op ->
            db.execSQL(
                "INSERT INTO canvas_ops (op_id, board_id, payload_json) VALUES (?, ?, ?)",
                arrayOf<Any>(op.opId.value, op.boardId.value, CanvasOpJson.encodeOp(op)),
            )
        }
    }

    private fun installV1Triggers(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS prevent_canvas_ops_update
            BEFORE UPDATE ON canvas_ops
            BEGIN
                SELECT RAISE(ABORT, 'canvas_ops is append-only: updates are forbidden');
            END
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS prevent_canvas_ops_delete
            BEFORE DELETE ON canvas_ops
            BEGIN
                SELECT RAISE(ABORT, 'canvas_ops is append-only: deletes are forbidden');
            END
            """.trimIndent(),
        )
    }

    private fun assertBackfilledPageIds(db: SupportSQLiteDatabase, expectedOps: List<CanvasOp>) {
        val actual = ArrayList<Pair<String, String?>>(expectedOps.size)
        db.query("SELECT op_id, page_id FROM canvas_ops ORDER BY seq ASC").use { cursor ->
            while (cursor.moveToNext()) {
                val opId = cursor.getString(0)
                val pageId = if (cursor.isNull(1)) null else cursor.getString(1)
                actual.add(opId to pageId)
            }
        }
        assertEquals(expectedOps.map { it.opId.value to it.pageId?.value }, actual)
    }

    private fun assertSummaryMatchesRebuild(
        db: SupportSQLiteDatabase,
        boardId: BoardId,
        ops: List<CanvasOp>,
        expectedLastSeq: Long,
    ) {
        val expectedBoard = BoardReducer.reduce(boardId, ops)
        db.query(
            """
            SELECT title, page_count, created_at_epoch_ms, last_changed_at_epoch_ms, last_seq
            FROM board_summaries
            WHERE board_id = ?
            """.trimIndent(),
            arrayOf<Any>(boardId.value),
        ).use { cursor ->
            assertTrue(cursor.moveToFirst(), "Missing board_summaries row for ${boardId.value}")
            val title = if (cursor.isNull(COL_SUMMARY_TITLE)) null else cursor.getString(COL_SUMMARY_TITLE)
            assertNull(title)
            assertEquals(expectedBoard.title, title)
            assertEquals(expectedBoard.pages.size, cursor.getInt(COL_SUMMARY_PAGE_COUNT))
            assertEquals(ops.first().createdAt.toEpochMilliseconds(), cursor.getLong(COL_SUMMARY_CREATED_AT))
            assertEquals(ops.last().createdAt.toEpochMilliseconds(), cursor.getLong(COL_SUMMARY_LAST_CHANGED_AT))
            assertEquals(expectedLastSeq, cursor.getLong(COL_SUMMARY_LAST_SEQ))
        }
    }

    private fun assertAppendOnlyAndGuardedDelete(
        db: SupportSQLiteDatabase,
        boardAId: BoardId,
        boardBId: BoardId,
        boardBRowCount: Int,
    ) {
        val updateError = assertFailsWith<SQLiteException> {
            db.execSQL("UPDATE canvas_ops SET payload_json = '{}' WHERE seq = 1")
        }
        assertTrue("append-only" in updateError.message.orEmpty())

        val plainDeleteError = assertFailsWith<SQLiteException> {
            db.execSQL("DELETE FROM canvas_ops WHERE board_id = ?", arrayOf<Any>(boardAId.value))
        }
        assertTrue("append-only" in plainDeleteError.message.orEmpty())

        db.execSQL("INSERT INTO board_deletions (board_id) VALUES (?)", arrayOf<Any>(boardAId.value))

        val crossBoardError = assertFailsWith<SQLiteException> {
            db.execSQL("DELETE FROM canvas_ops WHERE board_id = ?", arrayOf<Any>(boardBId.value))
        }
        assertTrue("append-only" in crossBoardError.message.orEmpty())

        db.execSQL("DELETE FROM canvas_ops WHERE board_id = ?", arrayOf<Any>(boardAId.value))
        db.execSQL("DELETE FROM board_deletions WHERE board_id = ?", arrayOf<Any>(boardAId.value))

        assertEquals(0, queryCount(db, "SELECT COUNT(*) FROM canvas_ops WHERE board_id = ?", boardAId))
        assertEquals(boardBRowCount, queryCount(db, "SELECT COUNT(*) FROM canvas_ops WHERE board_id = ?", boardBId))
        assertEquals(0, queryCount(db, "SELECT COUNT(*) FROM board_deletions"))
    }

    private fun queryPageIdsByBoard(db: SupportSQLiteDatabase, boardId: String): List<String?> {
        val result = ArrayList<String?>()
        db.query(
            "SELECT page_id FROM canvas_ops WHERE board_id = ? ORDER BY seq ASC",
            arrayOf<Any>(boardId),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(if (cursor.isNull(0)) null else cursor.getString(0))
            }
        }
        return result
    }

    private fun queryCount(db: SupportSQLiteDatabase, sql: String, boardId: BoardId? = null): Int {
        val cursor = if (boardId == null) db.query(sql) else db.query(sql, arrayOf<Any>(boardId.value))
        return cursor.use {
            assertTrue(it.moveToFirst())
            it.getInt(0)
        }
    }

    private companion object {
        const val TEST_DB = "chalkmate-migration-test.db"
        const val VERSION_1 = 1
        const val VERSION_2 = 2
        const val COL_SUMMARY_TITLE = 0
        const val COL_SUMMARY_PAGE_COUNT = 1
        const val COL_SUMMARY_CREATED_AT = 2
        const val COL_SUMMARY_LAST_CHANGED_AT = 3
        const val COL_SUMMARY_LAST_SEQ = 4
    }
}
