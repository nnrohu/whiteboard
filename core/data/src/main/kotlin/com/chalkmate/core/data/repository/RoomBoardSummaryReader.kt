package com.chalkmate.core.data.repository

import com.chalkmate.core.data.room.BoardLogStatsRow
import com.chalkmate.core.data.room.BoardSummaryDao
import com.chalkmate.core.data.room.BoardSummaryEntity
import com.chalkmate.core.data.room.CanvasOpDao
import com.chalkmate.core.domain.api.BoardSummary
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.PageRevision
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Instant

/**
 * Room-backed [BoardSummaryReader] and [PageRevisionReader] (`F5`, `F6`, `F9`, `BH1`, `BH7`).
 *
 * Summaries are maintained transactionally by [RoomBoardRepository.appendAll]. Before serving
 * summaries, this reader checks table integrity against payload-free `canvas_ops` stats and
 * rebuilds `board_summaries` from op logs inside one transaction when empty, stale, or invalid.
 * Corrupt (`Q5`) boards are skipped without crashing and memoized by `maxSeq` to avoid rebuild loops.
 */
internal class RoomBoardSummaryReader(
    private val opDao: CanvasOpDao,
    private val summaryDao: BoardSummaryDao,
    private val transactions: OpLogTransactionRunner,
    private val dispatchers: DispatcherProvider,
    private val decodeOp: (String) -> CanvasOp = CanvasOpJson::decodeOp,
) : BoardSummaryReader,
    PageRevisionReader {
    private val rebuildMutex = Mutex()
    private val knownCorruptMaxSeq = ConcurrentHashMap<String, Long>()

    override fun observeSummaries(): Flow<List<BoardSummary>> = summaryDao.observeAll()
        .map { rows -> ensureSummariesValid(rows).map(BoardSummaryEntity::toDomain) }
        .flowOn(dispatchers.io)
        .distinctUntilChanged()

    override suspend fun getSummary(boardId: BoardId): BoardSummary? = withContext(dispatchers.io) {
        val summaries = ensureSummariesValid(summaryDao.getAll())
        summaries.firstOrNull { it.boardId == boardId.value }?.toDomain()
    }

    override suspend fun getPageRevision(boardId: BoardId, pageId: PageId): PageRevision? =
        withContext(dispatchers.io) {
            summaryDao.getPageMaxSeq(boardId.value, pageId.value)?.let { lastSeq ->
                PageRevision(boardId = boardId, pageId = pageId, lastSeq = lastSeq)
            }
        }

    private suspend fun ensureSummariesValid(observed: List<BoardSummaryEntity>): List<BoardSummaryEntity> {
        val initialStats = summaryDao.getBoardLogStats()
        pruneResolvedCorruptEntries(initialStats)
        if (!needsRepair(observed, initialStats)) {
            return observed
        }
        return rebuildMutex.withLock {
            val pendingCorrupt = LinkedHashMap<String, Long>()
            var result: List<BoardSummaryEntity> = emptyList()
            transactions.runInTransaction {
                val stats = summaryDao.getBoardLogStats()
                val existing = summaryDao.getAll()
                val plan = planRepair(existing, stats)
                if (plan == null) {
                    result = existing
                    return@runInTransaction
                }
                val toDelete = LinkedHashSet<String>(plan.deleteBoardIds)
                val toUpsert = ArrayList<BoardSummaryEntity>(plan.rebuildBoardIds.size)
                val maxSeqByBoard = stats.associate { it.boardId to it.maxSeq }
                for (boardIdRaw in plan.rebuildBoardIds) {
                    val rebuilt = rebuildBoardSummary(boardIdRaw)
                    if (rebuilt != null) {
                        toUpsert += rebuilt
                    } else {
                        pendingCorrupt[boardIdRaw] = maxSeqByBoard.getValue(boardIdRaw)
                        toDelete += boardIdRaw
                    }
                }
                for (boardIdRaw in toDelete) {
                    summaryDao.deleteByBoardId(boardIdRaw)
                }
                if (toUpsert.isNotEmpty()) {
                    summaryDao.upsertAll(toUpsert)
                }
                result = summaryDao.getAll()
            }
            updateCorruptEntriesAfterCommit(pendingCorrupt, result)
            result
        }
    }

    private fun pruneResolvedCorruptEntries(stats: List<BoardLogStatsRow>) {
        if (knownCorruptMaxSeq.isEmpty()) return
        val maxSeqByBoard = stats.associate { it.boardId to it.maxSeq }
        knownCorruptMaxSeq.entries.removeIf { (boardId, recordedMaxSeq) ->
            maxSeqByBoard[boardId] != recordedMaxSeq
        }
    }

    private fun updateCorruptEntriesAfterCommit(pendingCorrupt: Map<String, Long>, rebuilt: List<BoardSummaryEntity>) {
        rebuilt.forEach { knownCorruptMaxSeq.remove(it.boardId) }
        knownCorruptMaxSeq.putAll(pendingCorrupt)
    }

    private fun needsRepair(existing: List<BoardSummaryEntity>, stats: List<BoardLogStatsRow>): Boolean =
        planRepair(existing, stats) != null

    private fun planRepair(existing: List<BoardSummaryEntity>, stats: List<BoardLogStatsRow>): RepairPlan? {
        val maxSeqByBoard = stats.associate { it.boardId to it.maxSeq }
        val deleteIds = LinkedHashSet<String>()
        val validBoardIds = HashSet<String>(existing.size)
        var hasInvalidRow = false

        for (row in existing) {
            val expectedMaxSeq = maxSeqByBoard[row.boardId]
            val invalid = isInvalidSummary(row, expectedMaxSeq)
            val orphan = expectedMaxSeq == null
            if (invalid || orphan) {
                deleteIds += row.boardId
                hasInvalidRow = hasInvalidRow || invalid
            } else {
                validBoardIds += row.boardId
            }
        }

        val rebuildCandidates = maxSeqByBoard.filter { (boardId, maxSeq) ->
            knownCorruptMaxSeq[boardId] != maxSeq
        }
        val missingIds = rebuildCandidates.keys.filterNot { it in validBoardIds }
        if (deleteIds.isEmpty() && missingIds.isEmpty()) return null

        val fullRebuild = hasInvalidRow || (existing.isEmpty() && stats.isNotEmpty())
        val rebuildIds = if (fullRebuild) rebuildCandidates.keys.toList() else missingIds
        return RepairPlan(deleteBoardIds = deleteIds, rebuildBoardIds = rebuildIds)
    }

    private fun isInvalidSummary(row: BoardSummaryEntity, expectedMaxSeq: Long?): Boolean {
        val invalidShape = !BoardId.isValid(row.boardId) || row.pageCount < 0 || row.lastSeq <= 0L
        val staleSeq = expectedMaxSeq != null && row.lastSeq != expectedMaxSeq
        return invalidShape || staleSeq
    }

    private suspend fun rebuildBoardSummary(boardIdRaw: String): BoardSummaryEntity? {
        val rows = opDao.getByBoardId(boardIdRaw)
        if (rows.isEmpty() || !BoardId.isValid(boardIdRaw)) return null
        val accumulator = BoardSummaryAccumulator(BoardId(boardIdRaw))
        val appliedAll = rows.all { row ->
            val op = decodeOpOrNull(row.payloadJson)
            op != null && accumulator.apply(row.seq, op)
        }
        return if (appliedAll) accumulator.toEntityOrNull() else null
    }

    private fun decodeOpOrNull(payloadJson: String): CanvasOp? = try {
        decodeOp(payloadJson)
    } catch (_: IllegalArgumentException) {
        null
    }

    private class BoardSummaryAccumulator(private val boardId: BoardId) {
        private val session = BoardReducer.Session(boardId)
        private var createdAtEpochMs: Long? = null
        private var lastChangedAtEpochMs: Long = 0L
        private var lastSeq: Long = 0L

        fun apply(seq: Long, op: CanvasOp): Boolean = try {
            session.apply(op)
            val epochMs = op.createdAt.toEpochMilliseconds()
            if (createdAtEpochMs == null) createdAtEpochMs = epochMs
            lastChangedAtEpochMs = epochMs
            lastSeq = seq
            true
        } catch (_: IllegalArgumentException) {
            false
        }

        fun toEntityOrNull(): BoardSummaryEntity? {
            val createdAt = createdAtEpochMs ?: return null
            val board = session.snapshot()
            return BoardSummaryEntity(
                boardId = boardId.value,
                title = board.title,
                pageCount = board.pages.size,
                createdAtEpochMs = createdAt,
                lastChangedAtEpochMs = lastChangedAtEpochMs,
                lastSeq = lastSeq,
            )
        }
    }

    private class RepairPlan(val deleteBoardIds: Set<String>, val rebuildBoardIds: List<String>)
}

internal fun BoardSummaryEntity.toDomain(): BoardSummary = BoardSummary(
    id = BoardId(boardId),
    title = title,
    pageCount = pageCount,
    lastChangedAt = Instant.fromEpochMilliseconds(lastChangedAtEpochMs),
    lastSeq = lastSeq,
    createdAt = Instant.fromEpochMilliseconds(createdAtEpochMs),
)
