package com.chalkmate.core.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Guarded DAO authorized to delete a whole board's rows from `canvas_ops` (ADR 0009).
 *
 * Only `RoomBoardDeleter` may call this DAO. Every `canvas_ops` delete runs inside one database
 * transaction while a matching `board_id` row exists in `board_deletions`.
 */
@Dao
internal interface BoardDeleteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletionGuard(guard: BoardDeletionEntity)

    @Query("DELETE FROM canvas_ops WHERE board_id = :boardId")
    suspend fun deleteOpsForBoard(boardId: String): Int

    @Query("DELETE FROM board_summaries WHERE board_id = :boardId")
    suspend fun deleteSummaryForBoard(boardId: String): Int

    @Query("DELETE FROM board_deletions WHERE board_id = :boardId")
    suspend fun deleteDeletionGuard(boardId: String): Int
}
