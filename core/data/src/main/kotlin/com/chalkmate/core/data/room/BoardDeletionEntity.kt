package com.chalkmate.core.data.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Per-board guard table authorizing whole-board deletion of `canvas_ops` rows (ADR 0009).
 *
 * `prevent_canvas_ops_delete` aborts every `DELETE` on `canvas_ops` unless a matching `board_id`
 * row exists here inside the active transaction.
 */
@Entity(tableName = "board_deletions")
internal data class BoardDeletionEntity(
    @PrimaryKey
    @ColumnInfo(name = "board_id")
    val boardId: String,
)
