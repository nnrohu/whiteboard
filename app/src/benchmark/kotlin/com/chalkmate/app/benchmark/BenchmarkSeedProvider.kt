package com.chalkmate.app.benchmark

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.SessionSettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking

/**
 * Pre-launch IPC endpoint (`content call --method seed`) for `S1-21` Macrobenchmarks (`benchmark`
 * build type only).
 */
class BenchmarkSeedProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle = when (method) {
        METHOD_SEED -> seedBoard()
        else -> throw IllegalArgumentException("Unsupported benchmark seed method: $method")
    }

    private fun seedBoard(): Bundle {
        val appContext = requireNotNull(context?.applicationContext) {
            "BenchmarkSeedProvider has no applicationContext."
        }
        val entryPoint = EntryPointAccessors.fromApplication(
            appContext,
            BenchmarkSeedEntryPoint::class.java,
        )
        val seeder = BenchmarkBoardSeeder(
            appContext = appContext,
            opLogReader = entryPoint.opLogReader(),
            opLogWriter = entryPoint.opLogWriter(),
            sessionSettingsRepository = entryPoint.sessionSettingsRepository(),
            dispatchers = entryPoint.dispatcherProvider(),
        )
        val result = runBlocking { seeder.seed() }
        return Bundle().apply {
            putString(KEY_BOARD_ID, result.boardId.value)
            putString(KEY_PAGE_ID, result.pageId.value)
            putInt(KEY_OP_COUNT, result.opCount)
            putInt(KEY_STROKE_COUNT, result.strokeCount)
            putBoolean(KEY_SEEDED, result.seeded)
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        0

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    internal interface BenchmarkSeedEntryPoint {
        fun opLogReader(): OpLogReader

        fun opLogWriter(): OpLogWriter

        fun sessionSettingsRepository(): SessionSettingsRepository

        fun dispatcherProvider(): DispatcherProvider
    }

    companion object {
        const val METHOD_SEED: String = "seed"
        const val KEY_BOARD_ID: String = "boardId"
        const val KEY_PAGE_ID: String = "pageId"
        const val KEY_OP_COUNT: String = "opCount"
        const val KEY_STROKE_COUNT: String = "strokeCount"
        const val KEY_SEEDED: String = "seeded"
    }
}
