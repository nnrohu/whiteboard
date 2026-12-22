package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * Lightweight summary row for the home screen board list, kept up to date inside the op append
 * transaction and rebuildable from each board's op log (`B2`, `F9`, `BH1`, `BH7`, `H2`).
 *
 * [title] is `null` for boards without a `set_board_title` op (such as boards created before
 * `canvas-ops` 1.2); readers format [createdAt] via [BoardTitleFormatter] instead of writing a
 * title back to the op log (`BH2`, ADR 0009).
 */
data class BoardSummary(
    val id: BoardId,
    val title: String?,
    val pageCount: Int,
    val lastChangedAt: Instant,
    val lastSeq: Long,
    val createdAt: Instant = lastChangedAt,
) {
    init {
        require(pageCount >= 0) { "pageCount must be >= 0, got $pageCount" }
        require(lastSeq >= 0L) { "lastSeq must be >= 0, got $lastSeq" }
    }
}

/**
 * Read-only view of [BoardSummary] records behind the home screen board list (`B2`, `F9`, `BH1`,
 * `BH7`, `H2`).
 *
 * Summaries are kept up to date inside the op append transaction and can be rebuilt from the op
 * logs (`F9`). Ordering is most recently changed first (`lastChangedAt DESC`), with a
 * deterministic tie-break on `lastSeq DESC`.
 */
interface BoardSummaryReader {
    /**
     * Observes all [BoardSummary] rows ordered most recently changed first (`lastChangedAt DESC`,
     * deterministic tie-break `lastSeq DESC`) (`F9`, `BH1`, `BH7`, `H2`).
     */
    fun observeSummaries(): Flow<List<BoardSummary>>

    /** Returns the [BoardSummary] for [boardId], or `null` when no board exists (`F9`, `BH1`). */
    suspend fun getSummary(boardId: BoardId): BoardSummary?
}

/**
 * Removes a whole board from the device (`B2`, `BH5`, `SV2`, ADR 0009).
 *
 * This is the **only** caller allowed to delete op rows from `canvas_ops` (ADR 0009).
 * Implementations atomically remove the board's op log and summary inside one transaction before
 * clearing derived files (saved page images) and session state (`BH5`, `SV2`).
 */
fun interface BoardDeleter {
    /**
     * Deletes [boardId], removing its op log and summary atomically before clearing derived caches
     * and session entries (`BH5`, `SV2`, ADR 0009). No-op when [boardId] does not exist.
     */
    suspend operator fun invoke(boardId: BoardId)
}

/**
 * Cheap revision stamp for a single page used to validate saved page images before decoding the
 * board's op log (`B2`, `F5`, `F6`).
 *
 * [lastSeq] is the latest op log sequence number touching [pageId] on [boardId].
 */
data class PageRevision(val boardId: BoardId, val pageId: PageId, val lastSeq: Long) {
    init {
        require(lastSeq >= 0L) { "lastSeq must be >= 0, got $lastSeq" }
    }
}

/**
 * Reads the latest [PageRevision] for a page without decoding any op payload (`B2`, `F5`, `F6`).
 */
interface PageRevisionReader {
    /**
     * Returns the latest `seq` touching [pageId] on [boardId] without decoding any op payload, or
     * `null` when no rows exist for that page (`F5`, `F6`).
     */
    suspend fun getPageRevision(boardId: BoardId, pageId: PageId): PageRevision?
}

/**
 * Page-first reader supplying the ops needed to draw one page without decoding other pages' ops
 * (`F3`, Q7).
 *
 * Returns every page-level [CanvasOp] touching [pageId] on [boardId] in log (`seq`) order,
 * including `revertsOpId` entries on that page, so reducing those ops draws the page identically
 * to reducing the full board log. If the page was deleted, its `remove_page` op is included so
 * reducing yields no page (nothing to draw). Board-level ops (`set_board_title`) are excluded.
 *
 * Note: because ops from earlier pages are omitted, callers reducing the returned list directly
 * with `BoardReducer` should treat `CreatePage.page.index` as `0` for that isolated page.
 */
interface PageOpReader {
    /**
     * Returns all page-level ops for [pageId] on [boardId] in log order without decoding ops
     * belonging to other pages (`F3`). Returns an empty list when no rows exist for that page.
     *
     * @throws CorruptOpLogException if any stored row for [pageId] cannot be decoded (`Q5`).
     */
    suspend fun getPageOps(boardId: BoardId, pageId: PageId): List<CanvasOp>
}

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
 * (ADR 0002, ADR 0008, ADR 0009).
 *
 * Existing ops are never edited, and [BoardDeleter] is the sole exception for removing a whole
 * board's op rows (ADR 0009). Board-level `set_board_title` ops use `schemaVersion = "1.2"` and
 * carry no `pageId`, `groupId`, or `revertsOpId` (ADR 0009). Grouped page-level writes pass all ops
 * sharing one new `groupId` (with `schemaVersion = "1.1"`) together in a single [appendAll] call
 * (`G2`, `SV1`). Implementations validate group invariants (`G3`, `G6`, `G8`), `revertsOpId`,
 * inverse payloads, ID reuse, and empty-page / non-last-page `remove_page` rules (`DP3`, `DP4`),
 * committing all or nothing before returning.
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
