package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import kotlinx.coroutines.flow.Flow

/**
 * Read-only view of stored boards reconstructed from their op logs.
 */
interface BoardReader {
    /** Observes all known board identifiers in deterministic display order. */
    fun observeBoardIds(): Flow<List<BoardId>>

    /** Observes the current [Board] state for [boardId], or `null` when no ops exist for that board. */
    fun observeBoard(boardId: BoardId): Flow<Board?>

    /** Returns the current [Board] state for [boardId], or `null` when no ops exist for that board. */
    suspend fun getBoard(boardId: BoardId): Board?
}

/**
 * Read-only view over a board's append-only [CanvasOp] log, emitted oldest-op-first.
 */
interface OpLogReader {
    /** Observes every [CanvasOp] recorded for [boardId] in append order. Emits empty list if unknown. */
    fun observeOps(boardId: BoardId): Flow<List<CanvasOp>>

    /** Returns every [CanvasOp] recorded for [boardId] in append order. */
    suspend fun getOps(boardId: BoardId): List<CanvasOp>
}

/**
 * Single write path for appending validated [CanvasOp] records to a board's append-only log
 * (ADR 0002, ADR 0006).
 *
 * Existing ops are never edited or removed. Implementations must validate `revertsOpId`, inverse
 * payloads, and ID reuse rules against the board's current log and commit durably before returning.
 */
interface OpLogWriter {
    /**
     * Validates and durably appends [op] to its board's op log. Suspends until committed.
     *
     * @throws InvalidCanvasOpException if [op] violates op-log invariants.
     */
    suspend fun append(op: CanvasOp)

    /**
     * Validates and durably appends [ops] in list order within one atomic transaction. No-op when
     * [ops] is empty. Suspends until committed.
     *
     * @throws IllegalArgumentException if [ops] span more than one board.
     * @throws InvalidCanvasOpException if any op violates op-log invariants.
     */
    suspend fun appendAll(ops: List<CanvasOp>)
}

/** Raised when a [CanvasOp] violates op-log invariants on write (ADR 0006). */
class InvalidCanvasOpException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)
