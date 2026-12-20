package com.chalkmate.core.domain.api

import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/**
 * Appends the ADR 0006 inverse of the most recent undoable teacher op on a board, preserving that
 * op's teacher author (`U1`, `U2`, `U8`, `U9`).
 */
class UndoUseCase(
    private val opLogReader: OpLogReader,
    private val opLogWriter: OpLogWriter,
    private val idGenerator: IdGenerator,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock = Clock.System,
) {
    /**
     * Appends the inverse op for the top of [boardId]'s undo stack and returns it, or `null` when
     * there is nothing undoable (such as a board with only its `system/template` first page).
     */
    suspend operator fun invoke(boardId: BoardId): CanvasOp? {
        val ops = opLogReader.getOps(boardId)
        val pending = if (ops.isEmpty()) {
            null
        } else {
            withContext(dispatchers.default) { UndoRedoHistory.rebuild(boardId, ops).nextUndo }
        }
        return pending?.toCanvasOp(opId = idGenerator.nextOpId(), createdAt = clock.now())?.also {
            opLogWriter.append(it)
        }
    }
}

/**
 * Appends the ADR 0006 inverse of the most recent undone op on a board's redo stack, preserving
 * its teacher author (`U2`, `U3`).
 */
class RedoUseCase(
    private val opLogReader: OpLogReader,
    private val opLogWriter: OpLogWriter,
    private val idGenerator: IdGenerator,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock = Clock.System,
) {
    /**
     * Appends the inverse op for the top of [boardId]'s redo stack and returns it, or `null` when
     * the redo stack is empty.
     */
    suspend operator fun invoke(boardId: BoardId): CanvasOp? {
        val ops = opLogReader.getOps(boardId)
        val pending = if (ops.isEmpty()) {
            null
        } else {
            withContext(dispatchers.default) { UndoRedoHistory.rebuild(boardId, ops).nextRedo }
        }
        return pending?.toCanvasOp(opId = idGenerator.nextOpId(), createdAt = clock.now())?.also {
            opLogWriter.append(it)
        }
    }
}

/**
 * Observes a board's reconstructed scene graph alongside its ADR 0006 two-stack undo/redo state
 * off the main thread, emitting `null` when no ops exist for the board.
 */
class ObserveBoardHistoryUseCase(private val opLogReader: OpLogReader, private val dispatchers: DispatcherProvider) {
    operator fun invoke(boardId: BoardId): Flow<UndoRedoHistory.Snapshot?> = opLogReader.observeOps(boardId)
        .map { ops -> if (ops.isEmpty()) null else UndoRedoHistory.rebuild(boardId, ops) }
        .flowOn(dispatchers.default)
        .distinctUntilChanged()
}
