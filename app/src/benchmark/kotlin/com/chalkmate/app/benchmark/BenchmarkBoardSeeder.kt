package com.chalkmate.app.benchmark

import android.content.Context
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.withContext

/**
 * Pre-launch benchmark fixture seeder (`S1-19` -> `S1-21`).
 *
 * Packaged only into the `benchmark` build type so `debug` and `release` carry neither the asset
 * nor any seeding code. Idempotently commits `benchmark-1000-strokes.json` into the op log and
 * points [SessionSettingsRepository] at its board and page before the measured cold launch.
 */
internal class BenchmarkBoardSeeder(
    private val appContext: Context,
    private val opLogReader: OpLogReader,
    private val opLogWriter: OpLogWriter,
    private val sessionSettingsRepository: SessionSettingsRepository,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun seed(): BenchmarkSeedResult = withContext(dispatchers.io) {
        val ops = appContext.assets.open(ASSET_NAME).bufferedReader().use { reader ->
            CanvasOpJson.decodeOps(reader.readText())
        }
        check(ops.isNotEmpty()) { "$ASSET_NAME contains zero CanvasOps." }
        val firstOp = ops.first()
        val boardId = firstOp.boardId
        val pageId = ops.filterIsInstance<CanvasOp.CreatePage>().firstOrNull()?.pageId
            ?: error("$ASSET_NAME contains no create_page op.")
        val strokeCount = ops.count { it is CanvasOp.AddElement }

        val existing = opLogReader.getOps(boardId)
        val seeded = if (existing.isEmpty()) {
            opLogWriter.appendAll(ops)
            true
        } else {
            check(existing.size == ops.size) {
                "Unexpected op count for seeded board ${boardId.value}: ${existing.size} != ${ops.size}"
            }
            false
        }
        sessionSettingsRepository.updateSettings { current ->
            current.withLastLocation(boardId, pageId)
        }

        BenchmarkSeedResult(
            boardId = boardId,
            pageId = pageId,
            opCount = ops.size,
            strokeCount = strokeCount,
            seeded = seeded,
        )
    }

    companion object {
        const val ASSET_NAME: String = "benchmark-1000-strokes.json"
    }
}

internal data class BenchmarkSeedResult(
    val boardId: BoardId,
    val pageId: PageId,
    val opCount: Int,
    val strokeCount: Int,
    val seeded: Boolean,
)
