package com.chalkmate.core.data.repository

import com.chalkmate.core.data.room.CanvasOpDao
import com.chalkmate.core.data.room.CanvasOpEntity
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.PageOpReader
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

private const val PARALLEL_DECODE_THRESHOLD: Int = 128
private const val MIN_DECODE_CHUNKS: Int = 2
private const val MAX_DECODE_CHUNKS: Int = 8

/**
 * Decoded rows from the most recent [RoomPageOpReader.getPageOps] call, kept in a single slot so
 * [RoomBoardRepository]'s cold open skips re-reading and re-decoding that page.
 */
internal class PreloadedPageOps(
    val boardId: BoardId,
    val pageId: PageId,
    val maxSeq: Long,
    val seqs: LongArray,
    val ops: List<CanvasOp>,
)

/** Thread-safe single-slot handoff between [RoomPageOpReader] and [RoomBoardRepository]. */
@Singleton
internal class PreloadedPageOpsStore @Inject constructor() {
    private val token = AtomicLong(0L)

    @Volatile
    private var entry: PreloadedPageOps? = null

    fun currentToken(): Long = token.get()

    fun putIfUnchanged(expectedToken: Long, value: PreloadedPageOps) {
        synchronized(this) {
            if (token.get() == expectedToken) {
                entry = value
            }
        }
    }

    fun consume(boardId: BoardId): PreloadedPageOps? {
        val current = entry
        return if (current != null && current.boardId == boardId) {
            synchronized(this) {
                val locked = entry
                if (locked != null && locked.boardId == boardId) {
                    entry = null
                    locked
                } else {
                    null
                }
            }
        } else {
            null
        }
    }

    fun clear(boardId: BoardId? = null) {
        synchronized(this) {
            token.incrementAndGet()
            if (boardId == null || entry?.boardId == boardId) {
                entry = null
            }
        }
    }
}

/**
 * Room-backed [PageOpReader] reading and decoding only rows matching `(board_id, page_id)` via
 * the `(board_id, page_id, seq)` index (`S4-06`, `F3`, `Q7`).
 */
internal class RoomPageOpReader(
    private val opDao: CanvasOpDao,
    private val dispatchers: DispatcherProvider,
    private val decodeOp: (String) -> CanvasOp = CanvasOpJson::decodeOp,
    private val preloadedStore: PreloadedPageOpsStore? = null,
) : PageOpReader {
    override suspend fun getPageOps(boardId: BoardId, pageId: PageId): List<CanvasOp> = withContext(dispatchers.io) {
        val startToken = preloadedStore?.currentToken() ?: 0L
        val rows = opDao.getByBoardAndPageId(boardId.value, pageId.value)
        val decoded = decodeCanvasOpEntities(boardId, rows, dispatchers, decodeOp)
        if (preloadedStore != null && rows.isNotEmpty()) {
            val seqs = LongArray(rows.size) { rows[it].seq }
            preloadedStore.putIfUnchanged(
                startToken,
                PreloadedPageOps(boardId, pageId, rows.last().seq, seqs, decoded),
            )
        }
        decoded
    }
}

/**
 * Decodes [rows] for [boardId] in parallel above [PARALLEL_DECODE_THRESHOLD], translating any
 * JSON/schema/model failure into [CorruptOpLogException] (`Q5`).
 */
internal suspend fun decodeCanvasOpEntities(
    boardId: BoardId,
    rows: List<CanvasOpEntity>,
    dispatchers: DispatcherProvider,
    decodeOp: (String) -> CanvasOp,
): List<CanvasOp> {
    if (rows.size < PARALLEL_DECODE_THRESHOLD) {
        return rows.map { decodeCanvasOpEntity(boardId, it, decodeOp) }
    }
    val chunkCount = Runtime.getRuntime().availableProcessors().coerceIn(MIN_DECODE_CHUNKS, MAX_DECODE_CHUNKS)
    val chunkSize = (rows.size + chunkCount - 1) / chunkCount
    return withContext(dispatchers.default) {
        coroutineScope {
            rows.chunked(chunkSize)
                .map { chunk -> async { chunk.map { decodeCanvasOpEntity(boardId, it, decodeOp) } } }
                .awaitAll()
                .flatten()
        }
    }
}

private fun decodeCanvasOpEntity(boardId: BoardId, entity: CanvasOpEntity, decodeOp: (String) -> CanvasOp): CanvasOp =
    try {
        decodeOp(entity.payloadJson)
    } catch (e: IllegalArgumentException) {
        // kotlinx.serialization.SerializationException subclasses IllegalArgumentException, so this
        // covers malformed JSON, schema violations, and core:model init validation failures.
        throw CorruptOpLogException(
            boardId = boardId,
            message = "Failed to decode op row seq=${entity.seq} opId=${entity.opId} for board ${boardId.value}",
            cause = e,
        )
    }
