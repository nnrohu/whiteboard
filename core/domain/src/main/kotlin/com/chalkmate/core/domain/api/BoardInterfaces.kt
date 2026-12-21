package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.flow.Flow

/**
 * Read-only view of stored boards reconstructed from their op logs.
 *
 * Implementations throw or emit [CorruptOpLogException] if a stored op row cannot be decoded (`Q5`).
 */
interface BoardReader {
    /** Observes all known board identifiers in deterministic display order. */
    fun observeBoardIds(): Flow<List<BoardId>>

    /**
     * Observes the current [Board] state for [boardId], or `null` when no ops exist for that board.
     * Emits [CorruptOpLogException] downstream if a stored op row cannot be decoded (`Q5`).
     */
    fun observeBoard(boardId: BoardId): Flow<Board?>

    /**
     * Returns the current [Board] state for [boardId], or `null` when no ops exist for that board.
     *
     * @throws CorruptOpLogException if a stored op row cannot be decoded (`Q5`).
     */
    suspend fun getBoard(boardId: BoardId): Board?
}

/**
 * Read-only view over a board's append-only [CanvasOp] log, emitted oldest-op-first.
 *
 * Implementations throw or emit [CorruptOpLogException] if a stored op row cannot be decoded (`Q5`).
 */
interface OpLogReader {
    /**
     * Observes every [CanvasOp] recorded for [boardId] in append order. Emits empty list if unknown.
     * Emits [CorruptOpLogException] downstream if a stored op row cannot be decoded (`Q5`).
     */
    fun observeOps(boardId: BoardId): Flow<List<CanvasOp>>

    /**
     * Returns every [CanvasOp] recorded for [boardId] in append order.
     *
     * @throws CorruptOpLogException if a stored op row cannot be decoded (`Q5`).
     */
    suspend fun getOps(boardId: BoardId): List<CanvasOp>
}

/**
 * Single write path for appending validated [CanvasOp] records to a board's append-only log
 * (ADR 0002, ADR 0008).
 *
 * Existing ops are never edited or removed. Grouped writes pass all ops sharing one new `groupId`
 * (with `schemaVersion = "1.1"`) together in a single [appendAll] call (`G2`, `SV1`).
 * Implementations validate group invariants (`G3`, `G6`, `G8`), `revertsOpId`, inverse payloads,
 * ID reuse, and empty-page / non-last-page `remove_page` rules (`DP3`, `DP4`), committing all or
 * nothing before returning.
 */
interface OpLogWriter {
    /**
     * Validates and durably appends [op] to its board's op log. Suspends until committed.
     *
     * @throws InvalidCanvasOpException if [op] violates op-log or ADR 0008 invariants.
     */
    suspend fun append(op: CanvasOp)

    /**
     * Validates and durably appends [ops] in list order within one atomic transaction (`G2`, `SV1`).
     * No-op when [ops] is empty. Multi-op gesture batches and their undo/redo inverses are written
     * through this method with one shared `groupId` (ADR 0008). Suspends until committed.
     *
     * @throws IllegalArgumentException if [ops] span more than one board.
     * @throws InvalidCanvasOpException if any op or group violates ADR 0008 invariants
     * (`G3`, `G6`, `G8`, `DP3`, `DP4`).
     */
    suspend fun appendAll(ops: List<CanvasOp>)
}

/**
 * Contract for deleting a page together with every element on it as one atomic undoable group
 * via [OpLogWriter.appendAll] (`DP1`, `DP3`, `DP4`, `DP8`, ADR 0008).
 *
 * Implemented in `S2-10` by `DeletePageUseCase`; removes elements from top of stacking order down,
 * followed by `remove_page`.
 */
fun interface PageDeleter {
    /**
     * Deletes [pageId] on [boardId] and returns the committed ops (empty when the page does not
     * exist or is the last remaining page, per `DP4`).
     *
     * @throws InvalidCanvasOpException if the underlying [OpLogWriter.appendAll] rejects the group.
     * @throws CorruptOpLogException if the board's stored op log cannot be decoded (`Q5`).
     */
    suspend operator fun invoke(boardId: BoardId, pageId: PageId): List<CanvasOp>
}

/** Raised when a [CanvasOp] or group violates op-log invariants on write (ADR 0008). */
class InvalidCanvasOpException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)

/**
 * Raised by [BoardReader] or [OpLogReader] when a stored op row for [boardId] cannot be decoded
 * (`Q5`, `board-essentials-v2.md`). Callers must show an error and avoid writing to [boardId].
 */
class CorruptOpLogException(val boardId: BoardId, message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)
