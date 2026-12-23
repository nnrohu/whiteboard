package com.chalkmate.core.data.repository

import com.chalkmate.core.data.room.BoardSummaryDao
import com.chalkmate.core.data.room.BoardSummaryEntity
import com.chalkmate.core.data.room.CanvasOpDao
import com.chalkmate.core.data.room.CanvasOpEntity
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Durable Room-backed implementation of [BoardReader], [OpLogReader], and [OpLogWriter].
 *
 * Each board's op log is read and decoded once on cache miss and kept in memory as a rebuildable
 * [BoardCacheEntry] keyed by `lastSeq`. Reads and writes sync only rows with `seq > lastSeq` via
 * the `(board_id, seq)` index, catching external writes and corrupt rows (`Q5`) without full
 * re-reads or re-decodes.
 *
 * Every write validates ADR 0008 group rules, `revertsOpId`, inverse payloads, author parity, ID
 * reuse, and empty-page `remove_page` against the in-memory history inside an atomic transaction
 * before inserting new JSON rows. In-memory state and collector triggers advance only after the
 * transaction commits. Any stored row that fails decoding raises [CorruptOpLogException] on reads
 * and blocks writes to that board (`Q5`) without polluting the cache.
 */
internal class RoomBoardRepository(
    private val dao: CanvasOpDao,
    private val summaryDao: BoardSummaryDao,
    private val transactions: OpLogTransactionRunner,
    private val dispatchers: DispatcherProvider,
    private val decodeOp: (String) -> CanvasOp = CanvasOpJson::decodeOp,
    private val beginTrace: (String) -> Unit = {},
    private val endTrace: () -> Unit = {},
    preloadedStore: PreloadedPageOpsStore? = null,
) : BoardReader,
    OpLogReader,
    OpLogWriter {
    private val cache = BoardOpCache(dao, dispatchers, decodeOp, preloadedStore)

    override fun observeBoardIds(): Flow<List<BoardId>> =
        dao.observeBoardIds().map { ids -> ids.map(::BoardId) }.flowOn(dispatchers.io).distinctUntilChanged()

    override fun observeBoard(boardId: BoardId): Flow<Board?> {
        val state = cache.stateFor(boardId)
        return observeMaxSeqAndVersion(boardId, state)
            .map { maxSeq -> cache.syncEntryForObserve(boardId, state, maxSeq) }
            .flowOn(dispatchers.io)
            .map { entry -> cache.resolveBoard(boardId, state, entry) }
            .distinctUntilChanged()
    }

    override suspend fun getBoard(boardId: BoardId): Board? {
        val state = cache.stateFor(boardId)
        val entry = withContext(dispatchers.io) { cache.syncEntry(boardId, state) }
        return cache.resolveBoard(boardId, state, entry)
    }

    override fun observeOps(boardId: BoardId): Flow<List<CanvasOp>> {
        val state = cache.stateFor(boardId)
        return observeMaxSeqAndVersion(boardId, state)
            .map { maxSeq -> cache.syncEntryForObserve(boardId, state, maxSeq)?.ops.orEmpty() }
            .flowOn(dispatchers.io)
            .distinctUntilChanged()
    }

    override suspend fun getOps(boardId: BoardId): List<CanvasOp> = withContext(dispatchers.io) {
        cache.syncEntry(boardId, cache.stateFor(boardId)).ops
    }

    override suspend fun append(op: CanvasOp) {
        appendAll(listOf(op))
    }

    override suspend fun appendAll(ops: List<CanvasOp>) {
        if (ops.isEmpty()) return
        val distinctBoards = ops.mapTo(LinkedHashSet()) { it.boardId }
        require(distinctBoards.size == 1) {
            "appendAll requires ops for a single board, got ${distinctBoards.map { it.value }}"
        }
        val boardId = ops.first().boardId

        withContext(dispatchers.io) {
            val state = cache.stateFor(boardId)
            state.mutex.withLock {
                var committedEntry: BoardCacheEntry? = null
                transactions.runInTransaction {
                    // Sync committed rows before validation so corrupt rows always surface as
                    // CorruptOpLogException instead of InvalidCanvasOpException (Q5).
                    val base = cache.loadAndSyncLocked(boardId, state)
                    try {
                        UndoRedoHistory.validateAppendAll(boardId, base.ops, ops)
                    } catch (e: IllegalArgumentException) {
                        throw InvalidCanvasOpException(e.message ?: "Invalid CanvasOp", e)
                    }
                    val entities = ops.map { op ->
                        CanvasOpEntity(
                            opId = op.opId.value,
                            boardId = op.boardId.value,
                            payloadJson = CanvasOpJson.encodeOp(op),
                            pageId = op.pageId?.value,
                        )
                    }
                    val insertedSeqs = dao.insertAll(entities)
                    val lastSeq = insertedSeqs.maxOrNull()
                        ?: error("DAO insertAll returned no rowids for board ${boardId.value}")
                    val nextOps = base.ops + ops
                    beginTrace(SUMMARY_UPDATE_TRACE_SECTION)
                    try {
                        summaryDao.upsert(computeSummaryEntity(boardId, nextOps, ops.last(), lastSeq))
                    } finally {
                        endTrace()
                    }
                    committedEntry = BoardCacheEntry(
                        lastSeq = lastSeq,
                        ops = nextOps,
                        board = null,
                    )
                }
                // Advance cache only after the transaction returns normally (commit succeeded).
                state.entry = requireNotNull(committedEntry)
            }
            // Emit outside the per-board mutex so collectors never run under a lock.
            state.version.update { it + 1L }
        }
    }

    /** Clears cached board state (for one board or all boards) while keeping active observers wired. */
    internal fun clearCache(boardId: BoardId? = null) {
        cache.clear(boardId)
    }

    /** Evicts one board's cache under its mutex after delete commit and wakes active observers. */
    internal suspend fun evictBoard(boardId: BoardId) {
        val state = cache.evict(boardId)
        state?.version?.update { it + 1L }
    }

    private fun computeSummaryEntity(
        boardId: BoardId,
        allOps: List<CanvasOp>,
        lastAppendedOp: CanvasOp,
        lastSeq: Long,
    ): BoardSummaryEntity {
        var title: String? = null
        var pageCount = 0
        for (op in allOps) {
            when (op) {
                is CanvasOp.CreatePage -> pageCount++

                is CanvasOp.RemovePage -> pageCount--

                is CanvasOp.SetBoardTitle -> title = op.title

                is CanvasOp.AddElement,
                is CanvasOp.RemoveElement,
                is CanvasOp.UpdateElement,
                is CanvasOp.SetPageBackground,
                is CanvasOp.SetPageTitle,
                is CanvasOp.ReorderPages,
                is CanvasOp.ReorderElements,
                -> Unit
            }
        }
        return BoardSummaryEntity(
            boardId = boardId.value,
            title = title,
            pageCount = pageCount,
            createdAtEpochMs = allOps.first().createdAt.toEpochMilliseconds(),
            lastChangedAtEpochMs = lastAppendedOp.createdAt.toEpochMilliseconds(),
            lastSeq = lastSeq,
        )
    }

    private fun observeMaxSeqAndVersion(boardId: BoardId, state: BoardState): Flow<Long> = combine(
        dao.observeMaxSeq(boardId.value),
        state.version,
    ) { maxSeq, _ -> maxSeq }

    internal companion object {
        const val SUMMARY_UPDATE_TRACE_SECTION: String = "chalkmate.summaryUpdate"
    }
}

private class BoardCacheEntry(val lastSeq: Long, val ops: List<CanvasOp>, val board: Board?)

private class BoardState {
    val mutex: Mutex = Mutex()
    val version: MutableStateFlow<Long> = MutableStateFlow(0L)

    @Volatile
    var entry: BoardCacheEntry? = null
}

private class BoardOpCache(
    private val dao: CanvasOpDao,
    private val dispatchers: DispatcherProvider,
    private val decodeOp: (String) -> CanvasOp,
    private val preloadedStore: PreloadedPageOpsStore?,
) {
    private val boardStates = ConcurrentHashMap<BoardId, BoardState>()

    fun stateFor(boardId: BoardId): BoardState = boardStates.getOrPut(boardId) { BoardState() }

    fun clear(boardId: BoardId?) {
        preloadedStore?.clear(boardId)
        if (boardId == null) {
            boardStates.values.forEach { it.entry = null }
        } else {
            boardStates[boardId]?.entry = null
        }
    }

    suspend fun evict(boardId: BoardId): BoardState? {
        preloadedStore?.clear(boardId)
        val state = boardStates[boardId] ?: return null
        state.mutex.withLock { state.entry = null }
        return state
    }

    suspend fun syncEntry(boardId: BoardId, state: BoardState): BoardCacheEntry =
        state.mutex.withLock { loadAndSyncLocked(boardId, state) }

    suspend fun syncEntryForObserve(boardId: BoardId, state: BoardState, observedMaxSeq: Long): BoardCacheEntry? =
        state.mutex.withLock {
            val cached = state.entry
            when {
                observedMaxSeq == 0L -> {
                    state.entry = null
                    null
                }

                cached != null && observedMaxSeq <= cached.lastSeq -> cached

                else -> loadAndSyncLocked(boardId, state)
            }
        }

    suspend fun loadAndSyncLocked(boardId: BoardId, state: BoardState): BoardCacheEntry {
        val cached = state.entry
        val nextEntry = if (cached == null) {
            loadInitialEntry(boardId)
        } else {
            val deltaRows = dao.getByBoardIdAfter(boardId.value, cached.lastSeq)
            if (deltaRows.isEmpty()) {
                cached
            } else {
                val decodedDelta = decodeEntities(boardId, deltaRows)
                BoardCacheEntry(
                    lastSeq = deltaRows.last().seq,
                    ops = cached.ops + decodedDelta,
                    board = null,
                )
            }
        }
        state.entry = nextEntry
        return nextEntry
    }

    private suspend fun loadInitialEntry(boardId: BoardId): BoardCacheEntry {
        val preloaded = preloadedStore?.consume(boardId) ?: return loadAllEntry(boardId)
        val otherRows = dao.getByBoardExcludingPageUpTo(boardId.value, preloaded.pageId.value, preloaded.maxSeq)
        return if (otherRows.isEmpty()) {
            BoardCacheEntry(lastSeq = preloaded.maxSeq, ops = preloaded.ops, board = null)
        } else {
            val decodedOther = decodeEntities(boardId, otherRows)
            val merged = mergeOpsBySeq(preloaded.seqs, preloaded.ops, otherRows, decodedOther)
            val lastSeq = maxOf(preloaded.maxSeq, otherRows.last().seq)
            BoardCacheEntry(lastSeq = lastSeq, ops = merged, board = null)
        }
    }

    private suspend fun loadAllEntry(boardId: BoardId): BoardCacheEntry {
        val rows = dao.getByBoardId(boardId.value)
        val decoded = decodeEntities(boardId, rows)
        return BoardCacheEntry(lastSeq = rows.lastOrNull()?.seq ?: 0L, ops = decoded, board = null)
    }

    private fun mergeOpsBySeq(
        preloadedSeqs: LongArray,
        preloadedOps: List<CanvasOp>,
        otherRows: List<CanvasOpEntity>,
        otherOps: List<CanvasOp>,
    ): List<CanvasOp> {
        val merged = ArrayList<CanvasOp>(preloadedOps.size + otherOps.size)
        var i = 0
        var j = 0
        while (i < preloadedSeqs.size && j < otherRows.size) {
            if (preloadedSeqs[i] <= otherRows[j].seq) {
                merged += preloadedOps[i++]
            } else {
                merged += otherOps[j++]
            }
        }
        while (i < preloadedOps.size) merged += preloadedOps[i++]
        while (j < otherOps.size) merged += otherOps[j++]
        return merged
    }

    suspend fun resolveBoard(boardId: BoardId, state: BoardState, entry: BoardCacheEntry?): Board? = when {
        entry == null || entry.ops.isEmpty() -> null

        entry.board != null -> entry.board

        else -> {
            val reduced = withContext(dispatchers.default) { BoardReducer.reduce(boardId, entry.ops) }
            state.mutex.withLock {
                if (state.entry?.lastSeq == entry.lastSeq) {
                    state.entry = BoardCacheEntry(lastSeq = entry.lastSeq, ops = entry.ops, board = reduced)
                }
            }
            reduced
        }
    }

    private suspend fun decodeEntities(boardId: BoardId, rows: List<CanvasOpEntity>): List<CanvasOp> =
        decodeCanvasOpEntities(boardId, rows, dispatchers, decodeOp)
}
