package com.chalkmate.core.data.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Append-only SQLite row storing one schema-valid `CanvasOp` as canonical JSON (`payload_json`)
 * in exact insertion order (`seq`).
 */
@Entity(
    tableName = "canvas_ops",
    indices = [
        Index(value = ["op_id"], unique = true),
        Index(value = ["board_id", "seq"]),
        Index(value = ["board_id", "page_id", "seq"]),
    ],
)
internal data class CanvasOpEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "seq")
    val seq: Long = 0L,
    @ColumnInfo(name = "op_id")
    val opId: String,
    @ColumnInfo(name = "board_id")
    val boardId: String,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "page_id")
    val pageId: String? = null,
)
