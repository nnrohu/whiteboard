package com.chalkmate.core.data.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Room database persisting board op logs, summaries, and deletion guards with exported schema v2. */
@Database(
    entities = [
        CanvasOpEntity::class,
        BoardSummaryEntity::class,
        BoardDeletionEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
internal abstract class ChalkmateDatabase : RoomDatabase() {
    abstract fun canvasOpDao(): CanvasOpDao
    abstract fun boardSummaryDao(): BoardSummaryDao
    abstract fun boardDeleteDao(): BoardDeleteDao

    companion object {
        const val DATABASE_NAME: String = "chalkmate.db"

        /** Installs SQLite triggers forbidding `UPDATE` and unguarded `DELETE` on `canvas_ops`. */
        val APPEND_ONLY_CALLBACK: Callback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                installAppendOnlyTriggers(db)
            }
        }

        /** Migrates schema v1 to v2 (`page_id`, `board_summaries`, `board_deletions`, guarded delete trigger). */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                migrateChalkmateV1ToV2(db)
            }
        }
    }
}
