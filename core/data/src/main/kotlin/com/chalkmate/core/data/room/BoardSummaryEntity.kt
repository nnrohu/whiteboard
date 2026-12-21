package com.chalkmate.core.data.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Rebuildable summary row backing the home screen board list (`F9`, `BH1`, `BH7`, `H2`).
 *
 * Indexed on `(last_changed_at_epoch_ms, last_seq)` so queries ordering most recently changed first
 * (`lastChangedAt DESC, lastSeq DESC`) avoid full-table sorting.
 */
@Entity(
    tableName = "board_summaries",
    indices = [
        Index(value = ["last_changed_at_epoch_ms", "last_seq"]),
    ],
)
internal data class BoardSummaryEntity(
    @PrimaryKey
    @ColumnInfo(name = "board_id")
    val boardId: String,
    @ColumnInfo(name = "title")
    val title: String?,
    @ColumnInfo(name = "page_count")
    val pageCount: Int,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "last_changed_at_epoch_ms")
    val lastChangedAtEpochMs: Long,
    @ColumnInfo(name = "last_seq")
    val lastSeq: Long,
)
