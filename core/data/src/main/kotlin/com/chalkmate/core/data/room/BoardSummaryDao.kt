package com.chalkmate.core.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Lightweight per-board sequence summary read from `canvas_ops` without decoding payloads. */
internal data class BoardLogStatsRow(val boardId: String, val maxSeq: Long)

/**
 * DAO backing `board_summaries` and payload-free `canvas_ops` revision/integrity reads (`F5`,
 * `F6`, `F9`, `BH1`, `BH7`).
 */
@Dao
internal interface BoardSummaryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BoardSummaryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<BoardSummaryEntity>)

    @Query("SELECT * FROM board_summaries ORDER BY last_changed_at_epoch_ms DESC, last_seq DESC")
    fun observeAll(): Flow<List<BoardSummaryEntity>>

    @Query("SELECT * FROM board_summaries ORDER BY last_changed_at_epoch_ms DESC, last_seq DESC")
    suspend fun getAll(): List<BoardSummaryEntity>

    @Query("SELECT * FROM board_summaries WHERE board_id = :boardId")
    suspend fun getByBoardId(boardId: String): BoardSummaryEntity?

    @Query("DELETE FROM board_summaries WHERE board_id = :boardId")
    suspend fun deleteByBoardId(boardId: String): Int

    @Query(
        "DELETE FROM board_summaries WHERE NOT EXISTS " +
            "(SELECT 1 FROM canvas_ops WHERE canvas_ops.board_id = board_summaries.board_id)",
    )
    suspend fun deleteOrphanSummaries(): Int

    @Query("SELECT board_id AS boardId, MAX(seq) AS maxSeq FROM canvas_ops GROUP BY board_id")
    suspend fun getBoardLogStats(): List<BoardLogStatsRow>

    @Query("SELECT MAX(seq) FROM canvas_ops WHERE board_id = :boardId AND page_id = :pageId")
    suspend fun getPageMaxSeq(boardId: String, pageId: String): Long?
}
