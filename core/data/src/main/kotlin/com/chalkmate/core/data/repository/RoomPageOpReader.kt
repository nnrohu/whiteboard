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

private const val PARALLEL_DECODE_THRESHOLD: Int = 128
private const val MIN_DECODE_CHUNKS: Int = 2
private const val MAX_DECODE_CHUNKS: Int = 8

/**
 * Room-backed [PageOpReader] reading and decoding only rows matching `(board_id, page_id)` via
 * the `(board_id, page_id, seq)` index (`S4-06`, `F3`, `Q7`).
 */
internal class RoomPageOpReader(
    private val opDao: CanvasOpDao,
    private val dispatchers: DispatcherProvider,
    private val decodeOp: (String) -> CanvasOp = CanvasOpJson::decodeOp,
) : PageOpReader {
    override suspend fun getPageOps(boardId: BoardId, pageId: PageId): List<CanvasOp> = withContext(dispatchers.io) {
        val rows = opDao.getByBoardAndPageId(boardId.value, pageId.value)
        decodeCanvasOpEntities(boardId, rows, dispatchers, decodeOp)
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
