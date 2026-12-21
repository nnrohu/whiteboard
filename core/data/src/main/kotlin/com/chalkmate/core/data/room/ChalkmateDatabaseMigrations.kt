package com.chalkmate.core.data.room

import androidx.sqlite.db.SupportSQLiteDatabase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson

private const val COL_SEQ = 0
private const val COL_BOARD_ID = 1
private const val COL_PAYLOAD_JSON = 2

private const val BIND_BOARD_ID = 1
private const val BIND_TITLE = 2
private const val BIND_PAGE_COUNT = 3
private const val BIND_CREATED_AT = 4
private const val BIND_LAST_CHANGED_AT = 5
private const val BIND_LAST_SEQ = 6

private const val BIND_UPDATE_PAGE_ID = 1
private const val BIND_UPDATE_SEQ = 2

private val CREATE_UPDATE_TRIGGER_SQL: String = """
    CREATE TRIGGER IF NOT EXISTS prevent_canvas_ops_update
    BEFORE UPDATE ON canvas_ops
    BEGIN
        SELECT RAISE(ABORT, 'canvas_ops is append-only: updates are forbidden');
    END
""".trimIndent()

private val CREATE_DELETE_TRIGGER_SQL: String = """
    CREATE TRIGGER IF NOT EXISTS prevent_canvas_ops_delete
    BEFORE DELETE ON canvas_ops
    WHEN NOT EXISTS (SELECT 1 FROM board_deletions WHERE board_id = OLD.board_id)
    BEGIN
        SELECT RAISE(ABORT, 'canvas_ops is append-only: deletes are forbidden');
    END
""".trimIndent()

private val CREATE_BOARD_SUMMARIES_TABLE_SQL: String = """
    CREATE TABLE IF NOT EXISTS `board_summaries` (
        `board_id` TEXT NOT NULL,
        `title` TEXT,
        `page_count` INTEGER NOT NULL,
        `created_at_epoch_ms` INTEGER NOT NULL,
        `last_changed_at_epoch_ms` INTEGER NOT NULL,
        `last_seq` INTEGER NOT NULL,
        PRIMARY KEY(`board_id`)
    )
""".trimIndent().replace("\n", " ")

private const val CREATE_BOARD_DELETIONS_TABLE_SQL: String =
    "CREATE TABLE IF NOT EXISTS `board_deletions` (`board_id` TEXT NOT NULL, PRIMARY KEY(`board_id`))"

private val INSERT_SUMMARY_SQL: String = """
    INSERT OR REPLACE INTO board_summaries (
        board_id,
        title,
        page_count,
        created_at_epoch_ms,
        last_changed_at_epoch_ms,
        last_seq
    ) VALUES (?, ?, ?, ?, ?, ?)
""".trimIndent()

/** Installs update-blocking and guarded whole-board delete triggers on `canvas_ops` (ADR 0009). */
internal fun installAppendOnlyTriggers(db: SupportSQLiteDatabase) {
    db.execSQL(CREATE_UPDATE_TRIGGER_SQL)
    db.execSQL(CREATE_DELETE_TRIGGER_SQL)
}

/**
 * Migrates `chalkmate.db` from schema v1 to v2:
 * 1. Drops existing triggers so the one-time `page_id` backfill can update `canvas_ops`.
 * 2. Adds nullable `page_id`, index `(board_id, page_id, seq)`, `board_summaries`, and
 *    `board_deletions`.
 * 3. Backfills `page_id` for decodable page-level ops and computes `board_summaries` for healthy
 *    boards (skipping corrupt `Q5` boards without aborting migration).
 * 4. Reinstalls the update trigger and the guarded delete trigger.
 */
internal fun migrateChalkmateV1ToV2(db: SupportSQLiteDatabase) {
    db.execSQL("DROP TRIGGER IF EXISTS prevent_canvas_ops_update")
    db.execSQL("DROP TRIGGER IF EXISTS prevent_canvas_ops_delete")

    db.execSQL("ALTER TABLE `canvas_ops` ADD COLUMN `page_id` TEXT")
    db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_canvas_ops_board_id_page_id_seq` " +
            "ON `canvas_ops` (`board_id`, `page_id`, `seq`)",
    )
    db.execSQL(CREATE_BOARD_SUMMARIES_TABLE_SQL)
    db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_board_summaries_last_changed_at_epoch_ms_last_seq` " +
            "ON `board_summaries` (`last_changed_at_epoch_ms`, `last_seq`)",
    )
    db.execSQL(CREATE_BOARD_DELETIONS_TABLE_SQL)

    backfillPageIdsAndSummaries(db)
    installAppendOnlyTriggers(db)
}

private fun backfillPageIdsAndSummaries(db: SupportSQLiteDatabase) {
    val state = BackfillState()
    db.query("SELECT seq, board_id, payload_json FROM canvas_ops ORDER BY seq ASC").use { cursor ->
        while (cursor.moveToNext()) {
            val seq = cursor.getLong(COL_SEQ)
            val boardIdRaw = cursor.getString(COL_BOARD_ID)
            val payloadJson = if (cursor.isNull(COL_PAYLOAD_JSON)) null else cursor.getString(COL_PAYLOAD_JSON)
            state.processRow(seq, boardIdRaw, payloadJson)
        }
    }
    applyPageIdUpdates(db, state.pageIdUpdates)
    val healthy = state.backfills.values.filterNot { it.boardId.value in state.corruptBoards }
    insertSummaries(db, healthy)
}

private fun applyPageIdUpdates(db: SupportSQLiteDatabase, updates: List<Pair<Long, String>>) {
    if (updates.isEmpty()) return
    db.compileStatement("UPDATE canvas_ops SET page_id = ? WHERE seq = ?").use { stmt ->
        updates.forEach { (seq, pageId) ->
            stmt.clearBindings()
            stmt.bindString(BIND_UPDATE_PAGE_ID, pageId)
            stmt.bindLong(BIND_UPDATE_SEQ, seq)
            stmt.executeUpdateDelete()
        }
    }
}

private fun insertSummaries(db: SupportSQLiteDatabase, summaries: List<BoardBackfill>) {
    if (summaries.isEmpty()) return
    db.compileStatement(INSERT_SUMMARY_SQL).use { stmt ->
        summaries.forEach { backfill ->
            val snapshot = backfill.session.snapshot()
            stmt.clearBindings()
            stmt.bindString(BIND_BOARD_ID, backfill.boardId.value)
            val title = snapshot.title
            if (title == null) {
                stmt.bindNull(BIND_TITLE)
            } else {
                stmt.bindString(BIND_TITLE, title)
            }
            stmt.bindLong(BIND_PAGE_COUNT, snapshot.pages.size.toLong())
            stmt.bindLong(BIND_CREATED_AT, backfill.createdAtEpochMs)
            stmt.bindLong(BIND_LAST_CHANGED_AT, backfill.lastChangedAtEpochMs)
            stmt.bindLong(BIND_LAST_SEQ, backfill.lastSeq)
            stmt.executeInsert()
        }
    }
}

private class BackfillState {
    val pageIdUpdates = ArrayList<Pair<Long, String>>()
    val backfills = LinkedHashMap<String, BoardBackfill>()
    val corruptBoards = HashSet<String>()

    fun processRow(seq: Long, boardIdRaw: String, payloadJson: String?) {
        val op = payloadJson?.let(::decodeOpOrNull)
        if (op == null) {
            corruptBoards.add(boardIdRaw)
            return
        }
        op.pageId?.value?.let { pageId -> pageIdUpdates.add(seq to pageId) }
        if (boardIdRaw !in corruptBoards) {
            applyOpToSummary(seq, boardIdRaw, op)
        }
    }

    private fun decodeOpOrNull(payloadJson: String) = try {
        CanvasOpJson.decodeOp(payloadJson)
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun applyOpToSummary(seq: Long, boardIdRaw: String, op: CanvasOp) {
        try {
            val backfill = backfills.getOrPut(boardIdRaw) {
                BoardBackfill(boardId = BoardId(boardIdRaw), createdAtEpochMs = op.createdAt.toEpochMilliseconds())
            }
            backfill.session.apply(op)
            backfill.lastChangedAtEpochMs = op.createdAt.toEpochMilliseconds()
            backfill.lastSeq = seq
        } catch (_: IllegalArgumentException) {
            corruptBoards.add(boardIdRaw)
        }
    }
}

private class BoardBackfill(val boardId: BoardId, val createdAtEpochMs: Long) {
    val session: BoardReducer.Session = BoardReducer.Session(boardId)
    var lastChangedAtEpochMs: Long = createdAtEpochMs
    var lastSeq: Long = 0L
}
