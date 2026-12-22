package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardDeleter
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.BoardSummary
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.PageOpReader
import com.chalkmate.core.domain.api.PageRevision
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart

/**
 * In-memory append-only fake implementing [BoardReader], [OpLogReader], [OpLogWriter],
 * [BoardSummaryReader], [BoardDeleter], [PageRevisionReader], and [PageOpReader] over one reactive
 * op log.
 *
 * Appended ops are immediately visible through [observeOps]/[getOps], projected into
 * [observeBoard]/[getBoard], summarized via [observeSummaries]/[getSummary], indexed per page
 * for [getPageRevision], and filtered per page for [getPageOps].
 *
 * By default the fake behaves like the Room writer: every batch goes through
 * [UndoRedoHistory.validateAppendAll] (failing with [InvalidCanvasOpException]) and boards are
 * built with [BoardReducer], so a test cannot pass with an op or group the device would reject.
 * Pass a custom [validator] or [projector] only to test behaviour the real rules forbid.
 */
@Suppress("TooManyFunctions") // Implements 7 domain interfaces (12 overrides) plus test hooks.
class FakeBoardRepository(
    initialOps: List<CanvasOp> = emptyList(),
    private val validator: (existing: List<CanvasOp>, op: CanvasOp) -> Unit = DEFAULT_STRICT_VALIDATOR,
    private val projector: (BoardId, List<CanvasOp>) -> Board? = BoardReducer::reduce,
) : BoardReader,
    OpLogReader,
    OpLogWriter,
    BoardSummaryReader,
    BoardDeleter,
    PageRevisionReader,
    PageOpReader {
    private val lock = Any()
    private val opsByBoard = MutableStateFlow<Map<BoardId, List<RecordedOp>>>(emptyMap())
    private var nextSeq: Long = 1L
    private var pendingWriteFailure: Throwable? = null
    private var pendingAppendFailure: Pair<Int, Throwable>? = null
    private var pendingDeleteFailure: Throwable? = null
    private var fullReads: Int = 0
    private var pageReads: Int = 0
    private var observeEmissions: Int = 0
    private var writes: Int = 0

    /** Total full-log reads via [getOps], [getBoard], or starting [observeOps]/[observeBoard]. */
    val fullReadCount: Int
        get() = synchronized(lock) { fullReads }

    /** Total page-first reads via [getPageOps] (tracked separately from [fullReadCount]). */
    val pageReadCount: Int
        get() = synchronized(lock) { pageReads }

    /** Total downstream emissions delivered by [observeOps] and [observeBoard]. */
    val observeEmissionCount: Int
        get() = synchronized(lock) { observeEmissions }

    /** Total successful non-empty [append]/[appendAll] commits. */
    val writeCount: Int
        get() = synchronized(lock) { writes }

    init {
        if (initialOps.isNotEmpty()) {
            seedOps(initialOps)
        }
    }

    override fun observeBoardIds(): Flow<List<BoardId>> = opsByBoard.map { it.keys.toList() }.distinctUntilChanged()

    override fun observeBoard(boardId: BoardId): Flow<Board?> = opsByBoard
        .map { logs -> logs[boardId]?.let { entries -> projector(boardId, entries.map { it.op }) } }
        .distinctUntilChanged()
        .onStart { synchronized(lock) { fullReads += 1 } }
        .onEach { synchronized(lock) { observeEmissions += 1 } }

    override suspend fun getBoard(boardId: BoardId): Board? {
        synchronized(lock) { fullReads += 1 }
        return opsByBoard.value[boardId]?.let { entries -> projector(boardId, entries.map { it.op }) }
    }

    override fun observeOps(boardId: BoardId): Flow<List<CanvasOp>> = opsByBoard
        .map { logs -> logs[boardId]?.map { it.op }.orEmpty() }
        .distinctUntilChanged()
        .onStart { synchronized(lock) { fullReads += 1 } }
        .onEach { synchronized(lock) { observeEmissions += 1 } }

    override suspend fun getOps(boardId: BoardId): List<CanvasOp> {
        synchronized(lock) { fullReads += 1 }
        return opsByBoard.value[boardId]?.map { it.op }.orEmpty()
    }

    override fun observeSummaries(): Flow<List<BoardSummary>> = opsByBoard
        .map { logs ->
            logs.entries
                .mapNotNull { (boardId, recorded) -> toSummary(boardId, recorded) }
                .sortedWith(SUMMARY_ORDER)
        }
        .distinctUntilChanged()

    override suspend fun getSummary(boardId: BoardId): BoardSummary? =
        opsByBoard.value[boardId]?.let { toSummary(boardId, it) }

    override suspend fun getPageRevision(boardId: BoardId, pageId: PageId): PageRevision? = opsByBoard.value[boardId]
        ?.lastOrNull { it.op.pageId == pageId }
        ?.let { PageRevision(boardId = boardId, pageId = pageId, lastSeq = it.seq) }

    override suspend fun getPageOps(boardId: BoardId, pageId: PageId): List<CanvasOp> {
        synchronized(lock) { pageReads += 1 }
        return opsByBoard.value[boardId]
            ?.asSequence()
            ?.map { it.op }
            ?.filter { it.pageId == pageId }
            ?.toList()
            .orEmpty()
    }

    override suspend fun invoke(boardId: BoardId) {
        synchronized(lock) {
            pendingDeleteFailure?.let { failure ->
                pendingDeleteFailure = null
                throw failure
            }
            val current = opsByBoard.value
            if (boardId !in current) return
            opsByBoard.value = LinkedHashMap(current).apply { remove(boardId) }
        }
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

        synchronized(lock) {
            pendingWriteFailure?.let { failure ->
                pendingWriteFailure = null
                throw failure
            }
            val failAfter = pendingAppendFailure.also { pendingAppendFailure = null }
            val current = opsByBoard.value
            val existingEntries = current[boardId].orEmpty()
            validateAndAppend(existingEntries.map { it.op }, ops, validator, failAfter)
            val appendedEntries = ops.map { RecordedOp(allocateSeq(), it) }
            opsByBoard.value = LinkedHashMap(current).apply { put(boardId, existingEntries + appendedEntries) }
            writes += 1
        }
    }

    /** Seeds [ops] (across one or more boards) directly without triggering queued failures. */
    fun seedOps(ops: List<CanvasOp>) {
        if (ops.isEmpty()) return
        synchronized(lock) {
            val current = opsByBoard.value
            ops.groupBy { it.boardId }.forEach { (boardId, boardOps) ->
                validateAndAppend(current[boardId].orEmpty().map { it.op }, boardOps, validator)
            }
            val next = LinkedHashMap<BoardId, MutableList<RecordedOp>>(current.size)
            current.forEach { (boardId, entries) -> next[boardId] = entries.toMutableList() }
            ops.forEach { op ->
                next.getOrPut(op.boardId) { mutableListOf() }.add(RecordedOp(allocateSeq(), op))
            }
            opsByBoard.value = next
        }
    }

    /** Returns a snapshot of every appended op across all boards in deterministic order. */
    fun allOps(): List<CanvasOp> = opsByBoard.value.values.flatten().map { it.op }

    /** Causes the next non-empty [append] or [appendAll] call to throw [error] atomically. */
    fun failNextWriteWith(error: Throwable) {
        synchronized(lock) {
            pendingWriteFailure = error
        }
    }

    /**
     * Causes the next non-empty [append] or [appendAll] call to validate and stage [opsProcessed]
     * ops before throwing [error], leaving the op log unchanged (all-or-nothing rollback, `SV1`).
     *
     * Pass `0` to fail before validating the first op, or `1` to fail after the first op of a
     * group. If the batch has fewer than [opsProcessed] ops, [error] is thrown after the last op.
     */
    fun failNextAppendAfter(opsProcessed: Int, error: Throwable) {
        require(opsProcessed >= 0) { "opsProcessed must be >= 0, got $opsProcessed" }
        synchronized(lock) {
            pendingAppendFailure = opsProcessed to error
        }
    }

    /** Causes the next [invoke] delete call to throw [error] without removing ops or summaries (`SV2`). */
    fun failNextDelete(error: Throwable) {
        synchronized(lock) {
            pendingDeleteFailure = error
        }
    }

    /** Resets [fullReadCount], [pageReadCount], [observeEmissionCount], and [writeCount] to zero. */
    fun resetReadCounts() {
        synchronized(lock) {
            fullReads = 0
            pageReads = 0
            observeEmissions = 0
            writes = 0
        }
    }

    /** Removes all seeded/appended ops and clears queued failures and counters. */
    fun clear() {
        synchronized(lock) {
            pendingWriteFailure = null
            pendingAppendFailure = null
            pendingDeleteFailure = null
            nextSeq = 1L
            fullReads = 0
            pageReads = 0
            observeEmissions = 0
            writes = 0
            opsByBoard.value = emptyMap()
        }
    }

    private fun allocateSeq(): Long = nextSeq++
}

private data class RecordedOp(val seq: Long, val op: CanvasOp)

private val SUMMARY_ORDER: Comparator<BoardSummary> =
    compareByDescending<BoardSummary> { it.lastChangedAt }.thenByDescending { it.lastSeq }

private fun toSummary(boardId: BoardId, recorded: List<RecordedOp>): BoardSummary? {
    if (recorded.isEmpty()) return null
    val ops = recorded.map { it.op }
    val board = BoardReducer.reduce(boardId, ops)
    return BoardSummary(
        id = boardId,
        title = board.title,
        pageCount = board.pages.size,
        lastChangedAt = ops.last().createdAt,
        lastSeq = recorded.last().seq,
        createdAt = ops.first().createdAt,
    )
}

private fun validateAndAppend(
    existing: List<CanvasOp>,
    incoming: List<CanvasOp>,
    validator: (existing: List<CanvasOp>, op: CanvasOp) -> Unit,
    failAfterOps: Pair<Int, Throwable>? = null,
): List<CanvasOp> {
    throwIfFailureReached(failAfterOps, processed = 0)
    val knownOpIds = existing.mapTo(HashSet()) { it.opId }
    val accumulated = existing.toMutableList()
    if (validator === DEFAULT_STRICT_VALIDATOR && incoming.isNotEmpty()) {
        validateStrictBatch(existing, incoming, knownOpIds)
        accumulated.addAll(incoming)
    } else {
        incoming.forEachIndexed { index, op ->
            if (!knownOpIds.add(op.opId)) {
                throw InvalidCanvasOpException("Duplicate opId: ${op.opId.value}")
            }
            validator(accumulated, op)
            accumulated.add(op)
            throwIfFailureReached(failAfterOps, processed = index + 1)
        }
    }
    failAfterOps?.let { throw it.second }
    return accumulated
}

private fun validateStrictBatch(
    existing: List<CanvasOp>,
    incoming: List<CanvasOp>,
    knownOpIds: MutableSet<com.chalkmate.core.model.OpId>,
) {
    incoming.forEach { op ->
        if (!knownOpIds.add(op.opId)) {
            throw InvalidCanvasOpException("Duplicate opId: ${op.opId.value}")
        }
    }
    try {
        UndoRedoHistory.validateAppendAll(incoming.first().boardId, existing, incoming)
    } catch (e: IllegalArgumentException) {
        throw InvalidCanvasOpException(e.message ?: "Invalid CanvasOp", e)
    }
}

private fun throwIfFailureReached(failAfterOps: Pair<Int, Throwable>?, processed: Int) {
    if (failAfterOps != null && failAfterOps.first == processed) {
        throw failAfterOps.second
    }
}

/**
 * Default validator: the same ADR 0006 rules the Room writer enforces, failing with
 * [InvalidCanvasOpException] exactly as the production [OpLogWriter] does.
 */
private val DEFAULT_STRICT_VALIDATOR: (existing: List<CanvasOp>, op: CanvasOp) -> Unit = ::strictValidator

private fun strictValidator(existing: List<CanvasOp>, op: CanvasOp) {
    try {
        UndoRedoHistory.validateAppend(op.boardId, existing, op)
    } catch (e: IllegalArgumentException) {
        throw InvalidCanvasOpException(e.message ?: "Invalid CanvasOp", e)
    }
}
