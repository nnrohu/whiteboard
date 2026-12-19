package com.chalkmate.core.data.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/** Room database persisting board op logs in append order with exported schema v1. */
@Database(
    entities = [CanvasOpEntity::class],
    version = 1,
    exportSchema = true,
)
internal abstract class ChalkmateDatabase : RoomDatabase() {
    abstract fun canvasOpDao(): CanvasOpDao

    companion object {
        const val DATABASE_NAME: String = "chalkmate.db"

        /** Installs SQLite triggers forbidding `UPDATE` or `DELETE` on `canvas_ops`. */
        val APPEND_ONLY_CALLBACK: Callback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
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
        }
    }
}
