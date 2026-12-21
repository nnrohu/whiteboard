package com.chalkmate.core.data.repository

import com.chalkmate.core.data.room.BoardDeleteDao
import com.chalkmate.core.data.room.BoardDeletionEntity
import com.chalkmate.core.data.room.BoardSummaryDao
import com.chalkmate.core.domain.api.BoardDeleter
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.model.BoardId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Best-effort cleaner for `cacheDir/dry_pages/` (`F7`, `O3`, ADR 0009).
 *
 * `core:ink`'s `DryPageDiskCache` stores opaque-hash PNG filenames without raw `boardId`s for
 * privacy (`#91`), and `core:data` cannot import `core:ink`. Clearing the contents of
 * `cacheDir/dry_pages/` guarantees no deleted board image remains while staying strictly
 * cache-only.
 */
internal fun interface DryPageCacheCleaner {
    fun clearAll()
}

internal fun fileDryPageCacheCleaner(dryPagesDir: File): DryPageCacheCleaner = DryPageCacheCleaner {
    if (!dryPagesDir.exists()) return@DryPageCacheCleaner
    val entries = try {
        dryPagesDir.listFiles()
    } catch (_: SecurityException) {
        null
    } ?: return@DryPageCacheCleaner
    for (entry in entries) {
        try {
            entry.deleteRecursively()
        } catch (_: SecurityException) {
            // Best-effort cache cleanup: never crash on cache deletion failures.
        }
    }
}

/**
 * Deletes a whole board atomically under the `board_deletions` trigger guard (ADR 0009, `BH5`,
 * `SV2`).
 *
 * Only after the database transaction commits does this deleter evict the board's in-memory op
 * cache, clear `cacheDir/dry_pages/`, and remove the board from [SessionSettingsRepository].
 */
internal class RoomBoardDeleter(
    private val deleteDao: BoardDeleteDao,
    private val transactions: OpLogTransactionRunner,
    private val boardRepository: RoomBoardRepository,
    private val dryPageCacheCleaner: DryPageCacheCleaner,
    private val sessionSettingsRepository: SessionSettingsRepository,
    private val dispatchers: DispatcherProvider,
) : BoardDeleter {
    override suspend fun invoke(boardId: BoardId) {
        withContext(dispatchers.io) {
            var deletedRows = 0
            transactions.runInTransaction {
                deleteDao.insertDeletionGuard(BoardDeletionEntity(boardId.value))
                val deletedOps = deleteDao.deleteOpsForBoard(boardId.value)
                val deletedSummaries = deleteDao.deleteSummaryForBoard(boardId.value)
                deleteDao.deleteDeletionGuard(boardId.value)
                deletedRows = deletedOps + deletedSummaries
            }
            val shouldCleanDerived = deletedRows > 0 || sessionSettingsRepository.getSettings().containsBoard(boardId)
            if (shouldCleanDerived) {
                boardRepository.evictBoard(boardId)
                dryPageCacheCleaner.clearAll()
                sessionSettingsRepository.updateSettings { it.withoutBoard(boardId) }
            }
        }
    }
}

/**
 * Idempotent startup cleanup removing derived state for boards with no rows in `canvas_ops`
 * (ADR 0009, `BH5`, `SV2`).
 */
internal class OrphanDerivedDataCleaner(
    private val summaryDao: BoardSummaryDao,
    private val transactions: OpLogTransactionRunner,
    private val dryPageCacheCleaner: DryPageCacheCleaner,
    private val sessionSettingsRepository: SessionSettingsRepository,
    private val dispatchers: DispatcherProvider,
) {
    private val scheduled = AtomicBoolean(false)

    fun scheduleCleanupOnce() {
        if (!scheduled.compareAndSet(false, true)) return
        CoroutineScope(SupervisorJob() + dispatchers.io).launch {
            cleanupOrphans()
        }
    }

    suspend fun cleanupOrphans() {
        withContext(dispatchers.io) {
            // Read session settings before querying canvas_ops so a concurrent new-board write
            // (which appends ops before updating session settings) can never be pruned.
            val beforeSettings = sessionSettingsRepository.getSettings()
            val stats = summaryDao.getBoardLogStats()
            val liveBoardIds = stats.mapTo(HashSet(stats.size)) { it.boardId }

            transactions.runInTransaction {
                if (summaryDao.getAll().any { it.boardId !in liveBoardIds }) {
                    summaryDao.deleteOrphanSummaries()
                }
            }

            val orphanSessionBoards = (beforeSettings.lastPageByBoard.keys + listOfNotNull(beforeSettings.lastBoardId))
                .filterNot { it.value in liveBoardIds }
                .distinct()
            if (orphanSessionBoards.isNotEmpty()) {
                sessionSettingsRepository.updateSettings { current ->
                    orphanSessionBoards.fold(current) { acc, id -> acc.withoutBoard(id) }
                }
            }
            if (orphanSessionBoards.isNotEmpty() || stats.isEmpty()) {
                dryPageCacheCleaner.clearAll()
            }
        }
    }
}

private fun SessionSettings.containsBoard(boardId: BoardId): Boolean =
    lastBoardId == boardId || boardId in lastPageByBoard
