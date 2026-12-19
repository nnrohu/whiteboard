package com.chalkmate.core.model

import kotlin.time.Instant

/**
 * Reconstructs two-stack undo/redo history from an append-only [CanvasOp] log and validates
 * incoming ops (`revertsOpId`, exact inverse payloads, teacher author parity, and ID reuse)
 * according to ADR 0006.
 */
object UndoRedoHistory {
    /** Replays [ops] from an empty board and returns the reconstructed [Snapshot]. */
    fun rebuild(boardId: BoardId, ops: List<CanvasOp>): Snapshot =
        Session(boardId).apply { ops.forEach(::apply) }.snapshot()

    /** Validates appending [op] after [existing] on [boardId], throwing [IllegalArgumentException] if invalid. */
    fun validateAppend(boardId: BoardId, existing: List<CanvasOp>, op: CanvasOp) {
        validateAppendAll(boardId, existing, listOf(op))
    }

    /**
     * Validates appending [incoming] sequentially after [existing] on [boardId], throwing
     * [IllegalArgumentException] on the first invalid op.
     */
    fun validateAppendAll(boardId: BoardId, existing: List<CanvasOp>, incoming: List<CanvasOp>) {
        if (incoming.isEmpty()) return
        Session(boardId).apply {
            existing.forEach(::apply)
            incoming.forEach(::apply)
        }
    }

    /** Reconstructed undo/redo stacks alongside the reduced [board] state. */
    data class Snapshot(val board: Board, val undoStack: List<PendingOp>, val redoStack: List<PendingOp>) {
        val canUndo: Boolean get() = undoStack.isNotEmpty()
        val canRedo: Boolean get() = redoStack.isNotEmpty()
        val nextUndo: PendingOp? get() = undoStack.lastOrNull()
        val nextRedo: PendingOp? get() = redoStack.lastOrNull()
    }

    /** One stack entry paired with the exact inverse template needed to revert [revertedOp]. */
    class PendingOp internal constructor(val revertedOp: CanvasOp, internal val inverse: InverseSpec) {
        /** Builds the schema-valid inverse [CanvasOp] with `revertsOpId = revertedOp.opId`. */
        fun toCanvasOp(opId: OpId, createdAt: Instant): CanvasOp =
            inverse.toCanvasOp(opId, revertedOp.boardId, revertedOp.author, revertedOp.opId, createdAt)

        internal fun matchesInverse(candidate: CanvasOp): Boolean = inverse.matches(candidate)

        override fun equals(other: Any?): Boolean =
            other is PendingOp && revertedOp == other.revertedOp && inverse == other.inverse

        override fun hashCode(): Int = 31 * revertedOp.hashCode() + inverse.hashCode()

        override fun toString(): String = "PendingOp(revertedOp=${revertedOp.opId.value}, inverse=$inverse)"
    }

    /** Incremental ADR 0006 stack-and-scene replay session for one board. */
    class Session(val boardId: BoardId) {
        private val boardSession = BoardReducer.Session(boardId)
        private val seenPageIds = hashSetOf<PageId>()
        private val seenElementIds = hashSetOf<ElementId>()
        private val undoStack = mutableListOf<PendingOp>()
        private val redoStack = mutableListOf<PendingOp>()

        /** Applies [op] atomically after validating ADR 0006 rules and updating scene + stacks. */
        fun apply(op: CanvasOp) {
            require(op.boardId == boardId) { "Expected op for board ${boardId.value}, got ${op.boardId.value}" }
            if (op.author is Author.Teacher) {
                applyTeacherOp(op)
            } else {
                require(op.revertsOpId == null) { "Non-teacher op ${op.opId.value} cannot carry revertsOpId" }
                requireFreshIds(op)
                boardSession.apply(op)
                recordIds(op)
            }
        }

        /** Returns an immutable [Snapshot] of the reduced board and both stacks. */
        fun snapshot(): Snapshot = Snapshot(
            board = boardSession.snapshot(),
            undoStack = undoStack.toList(),
            redoStack = redoStack.toList(),
        )

        private fun applyTeacherOp(op: CanvasOp) {
            val revertsOpId = op.revertsOpId
            if (revertsOpId == null) {
                requireFreshIds(op)
                val nextInverse = computeInverseSpec(boardSession, op)
                boardSession.apply(op)
                recordIds(op)
                undoStack.add(PendingOp(op, nextInverse))
                redoStack.clear()
                return
            }

            val undoTop = undoStack.lastOrNull()
            val redoTop = redoStack.lastOrNull()
            val (isUndo, targetEntry) = when (revertsOpId) {
                undoTop?.revertedOp?.opId -> true to undoTop

                redoTop?.revertedOp?.opId -> false to redoTop

                else -> throw IllegalArgumentException(
                    "revertsOpId ${revertsOpId.value} does not match top of undo or redo stack",
                )
            }

            require(op.author == targetEntry.revertedOp.author) {
                "Undo/redo op ${op.opId.value} must have the same teacher author as ${revertsOpId.value}"
            }
            require(targetEntry.matchesInverse(op)) {
                "Op ${op.opId.value} is not the exact inverse of ${revertsOpId.value}"
            }

            val nextInverse = computeInverseSpec(boardSession, op)
            boardSession.apply(op)
            recordIds(op)
            if (isUndo) {
                undoStack.removeAt(undoStack.lastIndex)
                redoStack.add(PendingOp(op, nextInverse))
            } else {
                redoStack.removeAt(redoStack.lastIndex)
                undoStack.add(PendingOp(op, nextInverse))
            }
        }

        private fun requireFreshIds(op: CanvasOp) {
            when (op) {
                is CanvasOp.CreatePage -> require(op.pageId !in seenPageIds) {
                    "Page id ${op.pageId.value} cannot be reused outside undo/redo"
                }

                is CanvasOp.AddElement -> require(op.element.id !in seenElementIds) {
                    "Element id ${op.element.id.value} cannot be reused outside undo/redo"
                }

                else -> Unit
            }
        }

        private fun recordIds(op: CanvasOp) {
            when (op) {
                is CanvasOp.CreatePage -> seenPageIds.add(op.pageId)
                is CanvasOp.AddElement -> seenElementIds.add(op.element.id)
                else -> Unit
            }
        }
    }
}
