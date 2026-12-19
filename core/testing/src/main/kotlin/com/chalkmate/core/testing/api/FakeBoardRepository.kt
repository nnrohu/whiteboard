package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementChanges
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.TextStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * In-memory append-only fake implementing [BoardReader], [OpLogReader], and [OpLogWriter] over
 * one reactive op log.
 *
 * Appended ops are immediately visible through [observeOps]/[getOps] and deterministically
 * projected into [observeBoard]/[getBoard] following ADR 0006 stacking and page-index rules.
 */
class FakeBoardRepository(
    initialOps: List<CanvasOp> = emptyList(),
    private val validator: (existing: List<CanvasOp>, op: CanvasOp) -> Unit = { _, _ -> },
    private val projector: (BoardId, List<CanvasOp>) -> Board? = ::defaultBoardProjector,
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

private fun defaultBoardProjector(boardId: BoardId, ops: List<CanvasOp>): Board? {
    if (ops.isEmpty()) return null
    val state = BoardProjectionState()
    ops.forEach(state::apply)
    return state.toBoard(boardId)
}

private class BoardProjectionState {
    private val pageOrder = mutableListOf<PageId>()
    private val pageMeta = mutableMapOf<PageId, Pair<PageBackground, String?>>()
    private val elementOrderByPage = mutableMapOf<PageId, MutableList<ElementId>>()
    private val activeElementsByPage = mutableMapOf<PageId, MutableMap<ElementId, Element>>()

    fun apply(op: CanvasOp) {
        when (op) {
            is CanvasOp.CreatePage -> {
                pageOrder.remove(op.pageId)
                pageOrder.add(op.page.index.coerceIn(0, pageOrder.size), op.pageId)
                pageMeta[op.pageId] = op.page.background to op.page.title
                elementOrderByPage.getOrPut(op.pageId) { mutableListOf() }
                activeElementsByPage.getOrPut(op.pageId) { mutableMapOf() }
            }

            is CanvasOp.RemovePage -> pageOrder.remove(op.pageId)

            is CanvasOp.AddElement -> {
                val order = elementOrderByPage.getOrPut(op.pageId) { mutableListOf() }
                if (op.element.id !in order) {
                    order.add(op.element.id)
                }
                activeElementsByPage.getOrPut(op.pageId) { mutableMapOf() }[op.element.id] = op.element
            }

            is CanvasOp.RemoveElement -> activeElementsByPage[op.pageId]?.remove(op.elementId)

            is CanvasOp.UpdateElement -> {
                val active = activeElementsByPage[op.pageId] ?: return
                val current = active[op.elementId] ?: return
                active[op.elementId] = applyElementChanges(current, op.changes)
            }
        }
    }

    fun toBoard(boardId: BoardId): Board = Board(
        id = boardId,
        pages = pageOrder.mapNotNull { pageId ->
            val (background, title) = pageMeta[pageId] ?: return@mapNotNull null
            val orderedIds = elementOrderByPage[pageId].orEmpty()
            val active = activeElementsByPage[pageId].orEmpty()
            Page(
                id = pageId,
                background = background,
                title = title,
                elements = orderedIds.mapNotNull { active[it] },
            )
        },
    )
}

private fun applyElementChanges(element: Element, changes: ElementChanges): Element = when (element) {
    is Element.Stroke -> applyStrokeChanges(element, changes)
    is Element.Text -> applyTextChanges(element, changes)
    is Element.Shape -> applyShapeChanges(element, changes)
    is Element.Equation -> applyEquationChanges(element, changes)
    is Element.Image -> applyImageChanges(element, changes)
}

private fun applyStrokeChanges(e: Element.Stroke, c: ElementChanges) = e.copy(
    bounds = c.bounds ?: e.bounds,
    rotation = c.rotation ?: e.rotation,
    brush = c.brush ?: e.brush,
    points = c.points ?: e.points,
)

private fun applyTextChanges(e: Element.Text, c: ElementChanges) = e.copy(
    bounds = c.bounds ?: e.bounds,
    rotation = c.rotation ?: e.rotation,
    text = c.text ?: e.text,
    style = (c.style as? TextStyle) ?: e.style,
)

private fun applyShapeChanges(e: Element.Shape, c: ElementChanges) = e.copy(
    bounds = c.bounds ?: e.bounds,
    rotation = c.rotation ?: e.rotation,
    shape = c.shape ?: e.shape,
    style = (c.style as? ShapeStyle) ?: e.style,
)

private fun applyEquationChanges(e: Element.Equation, c: ElementChanges) = e.copy(
    bounds = c.bounds ?: e.bounds,
    rotation = c.rotation ?: e.rotation,
    latex = c.latex ?: e.latex,
    style = (c.style as? TextStyle) ?: e.style,
)

private fun applyImageChanges(e: Element.Image, c: ElementChanges) = e.copy(
    bounds = c.bounds ?: e.bounds,
    rotation = c.rotation ?: e.rotation,
    alt = c.alt ?: e.alt,
)
