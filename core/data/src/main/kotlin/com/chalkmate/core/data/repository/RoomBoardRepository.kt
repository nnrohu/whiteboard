package com.chalkmate.core.data.repository

import com.chalkmate.core.data.room.CanvasOpDao
import com.chalkmate.core.data.room.CanvasOpEntity
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.CorruptOpLogException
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Durable Room-backed implementation of [BoardReader], [OpLogReader], and [OpLogWriter].
 *
 * Every write validates ADR 0006 `revertsOpId`, inverse payloads, author parity, and ID reuse
 * against the committed log inside an atomic transaction before committing new JSON rows.
 * Any stored row that fails decoding raises [CorruptOpLogException] on reads and blocks writes to
 * that board (`Q5`).
 */
internal class RoomBoardRepository(
    private val dao: CanvasOpDao,
    private val transactions: OpLogTransactionRunner,
    private val dispatchers: DispatcherProvider,
) : BoardReader,
    OpLogReader,
    OpLogWriter {
    override fun observeBoardIds(): Flow<List<BoardId>> =
        dao.observeBoardIds().map { ids -> ids.map(::BoardId) }.flowOn(dispatchers.io).distinctUntilChanged()

    override fun observeBoard(boardId: BoardId): Flow<Board?> = observeOps(boardId)
        .map { ops -> if (ops.isEmpty()) null else BoardReducer.reduce(boardId, ops) }
        .flowOn(dispatchers.default)
        .distinctUntilChanged()

    override suspend fun getBoard(boardId: BoardId): Board? {
        val ops = getOps(boardId)
        if (ops.isEmpty()) return null
        return withContext(dispatchers.default) { BoardReducer.reduce(boardId, ops) }
    }

    override fun observeOps(boardId: BoardId): Flow<List<CanvasOp>> = dao.observeByBoardId(boardId.value)
        .map { rows -> rows.map { decodeEntity(boardId, it) } }
        .flowOn(dispatchers.io)
        .distinctUntilChanged()

    override suspend fun getOps(boardId: BoardId): List<CanvasOp> = withContext(dispatchers.io) {
        dao.getByBoardId(boardId.value).map { decodeEntity(boardId, it) }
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
            transactions.runInTransaction {
                // Decode existing rows before the InvalidCanvasOpException block so corrupt rows
                // always surface as CorruptOpLogException and abort the write (Q5).
                val existing = dao.getByBoardId(boardId.value).map { decodeEntity(boardId, it) }
                try {
                    UndoRedoHistory.validateAppendAll(boardId, existing, ops)
                } catch (e: IllegalArgumentException) {
                    throw InvalidCanvasOpException(e.message ?: "Invalid CanvasOp", e)
                }
                val entities = ops.map { op ->
                    CanvasOpEntity(
                        opId = op.opId.value,
                        boardId = op.boardId.value,
                        payloadJson = CanvasOpJson.encodeOp(op),
                    )
                }
                dao.insertAll(entities)
            }
        }
    }

    private fun decodeEntity(boardId: BoardId, entity: CanvasOpEntity): CanvasOp = try {
        CanvasOpJson.decodeOp(entity.payloadJson)
    } catch (e: IllegalArgumentException) {
        // kotlinx.serialization.SerializationException subclasses IllegalArgumentException, so this
        // covers malformed JSON, schema violations, and core:model init validation failures.
        throw CorruptOpLogException(
            boardId = boardId,
            message = "Failed to decode op row seq=${entity.seq} opId=${entity.opId} for board ${boardId.value}",
            cause = e,
        )
    }
}
