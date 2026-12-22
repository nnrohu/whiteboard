package com.chalkmate.core.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Append-only DAO for `canvas_ops`; exposes only inserts and ordered reads. */
@Dao
internal interface CanvasOpDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<CanvasOpEntity>): List<Long>

    @Query("SELECT * FROM canvas_ops WHERE board_id = :boardId ORDER BY seq ASC")
    suspend fun getByBoardId(boardId: String): List<CanvasOpEntity>

    @Query("SELECT * FROM canvas_ops WHERE board_id = :boardId AND page_id = :pageId ORDER BY seq ASC")
    suspend fun getByBoardAndPageId(boardId: String, pageId: String): List<CanvasOpEntity>

    @Query(
        "SELECT * FROM canvas_ops " +
            "WHERE board_id = :boardId " +
            "AND (page_id IS NULL OR page_id != :pageId OR seq > :maxSeq) " +
            "ORDER BY seq ASC",
    )
    suspend fun getByBoardExcludingPageUpTo(boardId: String, pageId: String, maxSeq: Long): List<CanvasOpEntity>

    @Query("SELECT * FROM canvas_ops WHERE board_id = :boardId AND seq > :afterSeq ORDER BY seq ASC")
    suspend fun getByBoardIdAfter(boardId: String, afterSeq: Long): List<CanvasOpEntity>

    @Query("SELECT * FROM canvas_ops WHERE board_id = :boardId ORDER BY seq ASC")
    fun observeByBoardId(boardId: String): Flow<List<CanvasOpEntity>>

    @Query("SELECT COALESCE(MAX(seq), 0) FROM canvas_ops WHERE board_id = :boardId")
    fun observeMaxSeq(boardId: String): Flow<Long>

    @Query("SELECT board_id FROM canvas_ops GROUP BY board_id ORDER BY MIN(seq) ASC")
    fun observeBoardIds(): Flow<List<String>>
}
