package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * In-memory append-only fake implementing [BoardReader], [OpLogReader], and [OpLogWriter] over
 * one reactive op log.
 *
 * Appended ops are immediately visible through [observeOps]/[getOps] and projected into
 * [observeBoard]/[getBoard].
 *
 * By default the fake behaves like the Room writer: every op goes through
 * [UndoRedoHistory.validateAppend] (failing with [InvalidCanvasOpException]) and boards are built
 * with [BoardReducer], so a test cannot pass with an op the device would reject. Pass a custom
 * [validator] or [projector] only to test behaviour the real rules forbid.
 */
class FakeBoardRepository(
    initialOps: List<CanvasOp> = emptyList(),
    private val validator: (existing: List<CanvasOp>, op: CanvasOp) -> Unit = ::strictValidator,
    private val projector: (BoardId, List<CanvasOp>) -> Board? = BoardReducer::reduce,
) : BoardReader,
    OpLogReader,
    OpLogWriter {
    private val lock = Any()
    private val opsByBoard = MutableStateFlow<Map<BoardId, List<CanvasOp>>>(emptyMap())
    private var pendingWriteFailure: Throwable? = null

    init {
        if (initialOps.isNotEmpty()) {
            seedOps(initialOps)
        }
    }

    override fun observeBoardIds(): Flow<List<BoardId>> = opsByBoard.map { it.keys.toList() }.distinctUntilChanged()

    override fun observeBoard(boardId: BoardId): Flow<Board?> =
        opsByBoard.map { logs -> logs[boardId]?.let { projector(boardId, it) } }.distinctUntilChanged()

    override suspend fun getBoard(boardId: BoardId): Board? = opsByBoard.value[boardId]?.let { projector(boardId, it) }

    override fun observeOps(boardId: BoardId): Flow<List<CanvasOp>> =
        opsByBoard.map { logs -> logs[boardId].orEmpty() }.distinctUntilChanged()

    override suspend fun getOps(boardId: BoardId): List<CanvasOp> = opsByBoard.value[boardId].orEmpty()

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
            val current = opsByBoard.value
            val updatedBoardOps = validateAndAppend(current[boardId].orEmpty(), ops, validator)
            opsByBoard.value = LinkedHashMap(current).apply { put(boardId, updatedBoardOps) }
        }
    }

    /** Seeds [ops] (across one or more boards) directly without triggering [failNextWriteWith]. */
    fun seedOps(ops: List<CanvasOp>) {
        if (ops.isEmpty()) return
        synchronized(lock) {
            val next = LinkedHashMap(opsByBoard.value)
            ops.groupBy { it.boardId }.forEach { (boardId, boardOps) ->
                next[boardId] = validateAndAppend(next[boardId].orEmpty(), boardOps, validator)
            }
            opsByBoard.value = next
        }
    }

    /** Returns a snapshot of every appended op across all boards in deterministic order. */
    fun allOps(): List<CanvasOp> = opsByBoard.value.values.flatten()

    /** Causes the next non-empty [append] or [appendAll] call to throw [error] atomically. */
    fun failNextWriteWith(error: Throwable) {
        synchronized(lock) {
            pendingWriteFailure = error
        }
    }

    /** Removes all seeded/appended ops and clears any queued write failure. */
    fun clear() {
        synchronized(lock) {
            pendingWriteFailure = null
            opsByBoard.value = emptyMap()
        }
    }
}

private fun validateAndAppend(
    existing: List<CanvasOp>,
    incoming: List<CanvasOp>,
    validator: (existing: List<CanvasOp>, op: CanvasOp) -> Unit,
): List<CanvasOp> {
    val knownOpIds = existing.mapTo(HashSet()) { it.opId }
    val accumulated = existing.toMutableList()
    incoming.forEach { op ->
        if (!knownOpIds.add(op.opId)) {
            throw InvalidCanvasOpException("Duplicate opId: ${op.opId.value}")
        }
        validator(accumulated, op)
        accumulated.add(op)
    }
    return accumulated
}

/**
 * Default validator: the same ADR 0006 rules the Room writer enforces, failing with
 * [InvalidCanvasOpException] exactly as the production [OpLogWriter] does.
 */
private fun strictValidator(existing: List<CanvasOp>, op: CanvasOp) {
    try {
        UndoRedoHistory.validateAppend(op.boardId, existing, op)
    } catch (e: IllegalArgumentException) {
        throw InvalidCanvasOpException(e.message ?: "Invalid CanvasOp", e)
    }
}
