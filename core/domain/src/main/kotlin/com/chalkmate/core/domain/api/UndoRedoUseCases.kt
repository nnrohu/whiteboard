package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/**
 * Appends the ADR 0008 inverse ops for the top undoable teacher group on a board, preserving that
 * group's teacher author (`G1`, `G5`, `U1`, `U2`, `U8`, `U9`).
 *
 * Single-op groups omit `groupId` (`canvas-ops` 1.0); multi-op groups share one new `groupId`
 * (`canvas-ops` 1.1) committed atomically via [OpLogWriter.appendAll].
 */
class UndoUseCase(
    private val opLogReader: OpLogReader,
    private val opLogWriter: OpLogWriter,
    private val idGenerator: IdGenerator,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock = Clock.System,
    private val teacherIdProvider: TeacherIdProvider? = null,
) {
    /**
     * Appends the inverse ops for the top group of [boardId]'s undo stack and returns them, or an
     * empty list when there is nothing undoable (such as a board with only its `system/template`
     * first page). AI-authored groups are reverted under the local teacher author (ADR 0018).
     */
    suspend fun undoGroup(boardId: BoardId): List<CanvasOp> {
        val ops = opLogReader.getOps(boardId)
        val pendingGroup = if (ops.isEmpty()) {
            null
        } else {
            withContext(dispatchers.default) { UndoRedoHistory.rebuild(boardId, ops).nextUndoGroup }
        } ?: return emptyList()
        val revertAuthor = resolveRevertAuthor(pendingGroup.author, teacherIdProvider)
        val groupId = if (pendingGroup.size > 1) idGenerator.nextGroupId() else null
        val inverseOps = pendingGroup.toCanvasOps(
            groupId = groupId,
            revertAuthor = revertAuthor,
            nextOpId = idGenerator::nextOpId,
            createdAt = clock.now(),
        )
        opLogWriter.appendAll(inverseOps)
        return inverseOps
    }

    /**
     * Reverts the top group of [boardId]'s undo stack atomically and returns its last inverse op,
     * or `null` when nothing is undoable. Call [undoGroup] to inspect all inverse ops.
     */
    suspend operator fun invoke(boardId: BoardId): CanvasOp? = undoGroup(boardId).lastOrNull()
}

/**
 * Appends the ADR 0008 inverse ops for the top undone group on a board's redo stack, preserving
 * its teacher author (`G1`, `G5`, `U2`, `U3`).
 *
 * Single-op groups omit `groupId` (`canvas-ops` 1.0); multi-op groups share one new `groupId`
 * (`canvas-ops` 1.1) committed atomically via [OpLogWriter.appendAll].
 */
class RedoUseCase(
    private val opLogReader: OpLogReader,
    private val opLogWriter: OpLogWriter,
    private val idGenerator: IdGenerator,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock = Clock.System,
    private val teacherIdProvider: TeacherIdProvider? = null,
) {
    /**
     * Appends the inverse ops for the top group of [boardId]'s redo stack and returns them, or an
     * empty list when the redo stack is empty.
     */
    suspend fun redoGroup(boardId: BoardId): List<CanvasOp> {
        val ops = opLogReader.getOps(boardId)
        val pendingGroup = if (ops.isEmpty()) {
            null
        } else {
            withContext(dispatchers.default) { UndoRedoHistory.rebuild(boardId, ops).nextRedoGroup }
        } ?: return emptyList()
        val revertAuthor = resolveRevertAuthor(pendingGroup.author, teacherIdProvider)
        val groupId = if (pendingGroup.size > 1) idGenerator.nextGroupId() else null
        val inverseOps = pendingGroup.toCanvasOps(
            groupId = groupId,
            revertAuthor = revertAuthor,
            nextOpId = idGenerator::nextOpId,
            createdAt = clock.now(),
        )
        opLogWriter.appendAll(inverseOps)
        return inverseOps
    }

    /**
     * Reverts the top group of [boardId]'s redo stack atomically and returns its last inverse op,
     * or `null` when the redo stack is empty. Call [redoGroup] to inspect all inverse ops.
     */
    suspend operator fun invoke(boardId: BoardId): CanvasOp? = redoGroup(boardId).lastOrNull()
}

private suspend fun resolveRevertAuthor(targetAuthor: Author, teacherIdProvider: TeacherIdProvider?): Author =
    if (targetAuthor is Author.Ai) {
        val provider = checkNotNull(teacherIdProvider) {
            "TeacherIdProvider is required to undo or redo AI-authored ops (ADR 0018)"
        }
        Author.Teacher(provider.getOrCreateTeacherId())
    } else {
        targetAuthor
    }

/**
 * Observes a board's reconstructed scene graph alongside its ADR 0008 two-stack undo/redo group
 * state off the main thread, emitting `null` when no ops exist for the board.
 *
 * Each flow collection maintains its own [IncrementalHistoryProjector] so append-only op-log
 * updates apply only the new ops instead of replaying the entire log (`O2`).
 */
class ObserveBoardHistoryUseCase(private val opLogReader: OpLogReader, private val dispatchers: DispatcherProvider) {
    operator fun invoke(boardId: BoardId): Flow<UndoRedoHistory.Snapshot?> = flow {
        val projector = IncrementalHistoryProjector(boardId)
        opLogReader.observeOps(boardId).collect { ops ->
            emit(projector.project(ops))
        }
    }
        .flowOn(dispatchers.default)
        .distinctUntilChanged()
}

/**
 * Projects sequential op-log emissions onto an [UndoRedoHistory.Session], replaying from scratch
 * only on the first non-empty emission or when a new emission diverges from the applied prefix.
 */
internal class IncrementalHistoryProjector(
    private val boardId: BoardId,
    private val onFullReplay: () -> Unit = {},
    private val onDeltaApplied: (Int) -> Unit = {},
) {
    private var session: UndoRedoHistory.Session? = null
    private var appliedOps: List<CanvasOp> = emptyList()
    private var lastSnapshot: UndoRedoHistory.Snapshot? = null

    fun project(ops: List<CanvasOp>): UndoRedoHistory.Snapshot? {
        if (ops.isEmpty()) {
            reset()
            return null
        }

        val currentSession = session
        return if (currentSession != null && ops.size >= appliedOps.size && hasSamePrefix(appliedOps, ops)) {
            val deltaSize = ops.size - appliedOps.size
            if (deltaSize == 0) lastSnapshot else applyDelta(currentSession, ops, deltaSize)
        } else {
            fullReplay(ops)
        }
    }

    private fun applyDelta(
        currentSession: UndoRedoHistory.Session,
        ops: List<CanvasOp>,
        deltaSize: Int,
    ): UndoRedoHistory.Snapshot {
        var committed = false
        try {
            onDeltaApplied(deltaSize)
            for (index in appliedOps.size until ops.size) {
                currentSession.apply(ops[index])
            }
            val snapshot = currentSession.snapshot()
            appliedOps = ops.toList()
            lastSnapshot = snapshot
            committed = true
            return snapshot
        } finally {
            if (!committed) reset()
        }
    }

    private fun fullReplay(ops: List<CanvasOp>): UndoRedoHistory.Snapshot {
        var committed = false
        try {
            onFullReplay()
            val freshSession = UndoRedoHistory.Session(boardId)
            ops.forEach(freshSession::apply)
            val snapshot = freshSession.snapshot()
            session = freshSession
            appliedOps = ops.toList()
            lastSnapshot = snapshot
            committed = true
            return snapshot
        } finally {
            if (!committed) reset()
        }
    }

    private fun reset() {
        session = null
        appliedOps = emptyList()
        lastSnapshot = null
    }

    private fun hasSamePrefix(previous: List<CanvasOp>, current: List<CanvasOp>): Boolean {
        for (index in previous.indices) {
            val a = previous[index]
            val b = current[index]
            if (a !== b && a != b) {
                return false
            }
        }
        return true
    }
}
