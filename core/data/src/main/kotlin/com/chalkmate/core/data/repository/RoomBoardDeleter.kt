package com.chalkmate.core.data.repository

import com.chalkmate.core.data.room.BoardDeleteDao
import com.chalkmate.core.data.room.BoardDeletionEntity
import com.chalkmate.core.data.room.BoardSummaryDao
import com.chalkmate.core.domain.api.BoardDeleter
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.UNSCOPED_DERIVED_FILES_FOLDER
import com.chalkmate.core.model.derivedFilesFolderName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Best-effort cleaner for `cacheDir/dry_pages/` (`F7`, `O3`, ADR 0009).
 *
 * `core:ink`'s `DryPageDiskCache` keeps each board's saved page images in its own folder, named by
 * [derivedFilesFolderName] so no raw board id is on disk (`#91`). `core:data` cannot import
 * `core:ink`, so both sides use that `core:model` function. Deleting one board removes only its
 * folder, the [UNSCOPED_DERIVED_FILES_FOLDER] folder (images that can't be tied to a board) and
 * loose files from the flat layout used before per-board folders. Other boards keep their images,
 * so their next open stays fast.
 */
internal interface DryPageCacheCleaner {
    /** Removes everything under `dry_pages/`. */
    fun clearAll()

    /** Removes [boardId]'s folder, the unscoped folder and loose legacy files. */
    fun clearBoard(boardId: BoardId)

    /**
     * Removes every board folder not in [liveBoardIds] and loose legacy files. Keeps the unscoped
     * folder: a board delete already cleared it, and it may hold live boards' images.
     */
    fun clearAllExcept(liveBoardIds: Set<BoardId>)
}

internal fun fileDryPageCacheCleaner(dryPagesDir: File): DryPageCacheCleaner = FileDryPageCacheCleaner(dryPagesDir)

private class FileDryPageCacheCleaner(private val dryPagesDir: File) : DryPageCacheCleaner {
    override fun clearAll() = deleteChildren { true }

    override fun clearBoard(boardId: BoardId) {
        val folder = boardId.derivedFilesFolderName()
        deleteChildren { it.name == folder || it.isUnscopedOrLegacy() }
    }

    override fun clearAllExcept(liveBoardIds: Set<BoardId>) {
        val liveFolders = liveBoardIds.mapTo(HashSet(liveBoardIds.size)) { it.derivedFilesFolderName() }
        deleteChildren { !it.isDirectory || (it.name != UNSCOPED_DERIVED_FILES_FOLDER && it.name !in liveFolders) }
    }

    private fun File.isUnscopedOrLegacy(): Boolean = !isDirectory || name == UNSCOPED_DERIVED_FILES_FOLDER

    private fun deleteChildren(predicate: (File) -> Boolean) {
        val entries = try {
            dryPagesDir.listFiles()
        } catch (_: SecurityException) {
            null
        } ?: return
        for (entry in entries) {
            try {
                if (predicate(entry)) entry.deleteRecursively()
            } catch (_: SecurityException) {
                // Best-effort cache cleanup: never crash on cache deletion failures.
            }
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
    private val assetStore: FileLocalImageAssetStore? = null,
) : BoardDeleter {
    override suspend fun invoke(boardId: BoardId) {
        withContext(dispatchers.io) {
            var deletedRows = 0
            var deletedBoardAssets: Set<com.chalkmate.core.model.AssetId>? = null
            var remainingLiveAssets: Set<com.chalkmate.core.model.AssetId>? = null
            transactions.runInTransaction {
                if (assetStore != null) {
                    deletedBoardAssets = extractReferencedAssetIdsOrNull(
                        deleteDao.getImageOpPayloadsForBoard(boardId.value),
                    )
                }
                deleteDao.insertDeletionGuard(BoardDeletionEntity(boardId.value))
                val deletedOps = deleteDao.deleteOpsForBoard(boardId.value)
                val deletedSummaries = deleteDao.deleteSummaryForBoard(boardId.value)
                deleteDao.deleteDeletionGuard(boardId.value)
                if (assetStore != null) {
                    remainingLiveAssets = extractReferencedAssetIdsOrNull(deleteDao.getAllImageOpPayloads())
                }
                deletedRows = deletedOps + deletedSummaries
            }
            val shouldCleanDerived = deletedRows > 0 || sessionSettingsRepository.getSettings().containsBoard(boardId)
            if (shouldCleanDerived) {
                boardRepository.evictBoard(boardId)
                dryPageCacheCleaner.clearBoard(boardId)
                sessionSettingsRepository.updateSettings { it.withoutBoard(boardId) }
                cleanDeletedBoardAssets(deletedBoardAssets, remainingLiveAssets)
            }
        }
    }

    private suspend fun cleanDeletedBoardAssets(
        deletedAssets: Set<com.chalkmate.core.model.AssetId>?,
        remainingAssets: Set<com.chalkmate.core.model.AssetId>?,
    ) {
        val store = assetStore ?: return
        if (deletedAssets == null || remainingAssets == null) return
        (deletedAssets - remainingAssets).forEach { assetId ->
            store.deleteAsset(assetId)
        }
    }
}

private const val ORPHAN_CLEANUP_STARTUP_DELAY_MS: Long = 5_000L
internal const val ORPHAN_ASSET_MIN_AGE_MS: Long = 60_000L

/**
 * Idempotent startup cleanup removing derived state for boards with no rows in `canvas_ops`
 * (ADR 0009, `BH5`, `SV2`, `EL4`).
 */
internal class OrphanDerivedDataCleaner(
    private val summaryDao: BoardSummaryDao,
    private val transactions: OpLogTransactionRunner,
    private val dryPageCacheCleaner: DryPageCacheCleaner,
    private val sessionSettingsRepository: SessionSettingsRepository,
    private val dispatchers: DispatcherProvider,
    private val applicationScope: CoroutineScope? = null,
    private val startupDelayMs: Long = ORPHAN_CLEANUP_STARTUP_DELAY_MS,
    private val deleteDao: BoardDeleteDao? = null,
    private val assetStore: FileLocalImageAssetStore? = null,
    private val orphanAssetMinAgeMs: Long = ORPHAN_ASSET_MIN_AGE_MS,
    private val nowEpochMs: () -> Long = System::currentTimeMillis,
) {
    private val scheduled = AtomicBoolean(false)

    fun scheduleCleanupOnce() {
        val scope = applicationScope ?: return
        if (!scheduled.compareAndSet(false, true)) return
        scope.launch(dispatchers.io) {
            if (startupDelayMs > 0L) delay(startupDelayMs)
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

            val orphanSessionBoards = (
                beforeSettings.lastPageByBoard.keys +
                    beforeSettings.boardTags.keys +
                    listOfNotNull(beforeSettings.lastBoardId)
                )
                .filterNot { it.value in liveBoardIds }
                .distinct()
            if (orphanSessionBoards.isNotEmpty()) {
                sessionSettingsRepository.updateSettings { current ->
                    orphanSessionBoards.fold(current) { acc, id -> acc.withoutBoard(id) }
                }
            }
            if (stats.isEmpty()) {
                dryPageCacheCleaner.clearAll()
            } else {
                dryPageCacheCleaner.clearAllExcept(liveBoardIds.mapTo(HashSet(liveBoardIds.size)) { BoardId(it) })
            }
            if (assetStore != null && deleteDao != null) {
                val referencedAssets = extractReferencedAssetIdsOrNull(deleteDao.getAllImageOpPayloads())
                if (referencedAssets != null) {
                    assetStore.deleteUnreferencedOlderThan(
                        referencedAssetIds = referencedAssets,
                        minAgeMs = orphanAssetMinAgeMs,
                        nowMs = nowEpochMs(),
                    )
                }
            }
        }
    }
}

private fun SessionSettings.containsBoard(boardId: BoardId): Boolean =
    lastBoardId == boardId || boardId in lastPageByBoard || boardId in boardTags
