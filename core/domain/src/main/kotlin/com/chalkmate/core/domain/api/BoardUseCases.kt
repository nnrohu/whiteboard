package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.SystemReason
import kotlinx.coroutines.flow.first
import kotlin.time.Clock

/**
 * Opens an existing board or initializes a new board with one plain empty page authored by
 * `system/template` (`P1`, `U9`).
 */
class OpenOrCreateBoardUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Returns the reconstructed [Board] for [boardId] (or the first stored board when [boardId] is
     * `null`) without writing ops if it already has pages; otherwise creates page 0 with
     * [PageBackground.PLAIN] and `Author.System(SystemReason.TEMPLATE)`.
     */
    suspend operator fun invoke(boardId: BoardId? = null): Board {
        val existingId = boardId ?: boardReader.observeBoardIds().first().firstOrNull()
        if (existingId != null) {
            val existingBoard = boardReader.getBoard(existingId)
            if (existingBoard != null && existingBoard.pages.isNotEmpty()) {
                return existingBoard
            }
        }

        val targetBoardId = existingId ?: idGenerator.nextBoardId()
        val firstPageOp = CanvasOp.CreatePage(
            opId = idGenerator.nextOpId(),
            boardId = targetBoardId,
            pageId = idGenerator.nextPageId(),
            author = Author.System(SystemReason.TEMPLATE),
            page = PageSpec(index = 0, background = PageBackground.PLAIN),
            createdAt = clock.now(),
        )
        opLogWriter.append(firstPageOp)
        return boardReader.getBoard(targetBoardId) ?: Board(
            id = targetBoardId,
            pages = listOf(Page(id = firstPageOp.pageId, background = firstPageOp.page.background)),
        )
    }
}

/**
 * Appends one `add_element` op per finished [Element.Stroke] part on the target page with the
 * persistent local teacher author (`D4`, `D7`, `T1`).
 */
class AddStrokeUseCase(
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Atomically appends N `add_element` ops for the N parts in [strokes] on [pageId] in list
     * order, returning the appended ops (no-op when [strokes] is empty).
     */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        strokes: List<Element.Stroke>,
    ): List<CanvasOp.AddElement> {
        if (strokes.isEmpty()) return emptyList()
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val createdAt = clock.now()
        val ops = strokes.map { stroke ->
            CanvasOp.AddElement(idGenerator.nextOpId(), boardId, pageId, author, stroke, createdAt)
        }
        opLogWriter.appendAll(ops)
        return ops
    }

    /** Appends one `add_element` op for [stroke] on [pageId]. */
    suspend operator fun invoke(boardId: BoardId, pageId: PageId, stroke: Element.Stroke): CanvasOp.AddElement =
        invoke(boardId, pageId, listOf(stroke)).single()
}

/**
 * Appends one `remove_element` op per erased stroke ID on the target page with the persistent local
 * teacher author (`E1`, `T1`).
 */
class EraseStrokesUseCase(
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Atomically appends one `remove_element` op per distinct element ID in [elementIds] on
     * [pageId], returning the appended ops (no-op when [elementIds] is empty).
     */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        elementIds: List<ElementId>,
    ): List<CanvasOp.RemoveElement> {
        if (elementIds.isEmpty()) return emptyList()
        val distinctIds = elementIds.distinct()
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val createdAt = clock.now()
        val ops = distinctIds.map { elementId ->
            CanvasOp.RemoveElement(idGenerator.nextOpId(), boardId, pageId, author, elementId, createdAt)
        }
        opLogWriter.appendAll(ops)
        return ops
    }

    /** Appends one `remove_element` op for [elementId] on [pageId]. */
    suspend operator fun invoke(boardId: BoardId, pageId: PageId, elementId: ElementId): CanvasOp.RemoveElement =
        invoke(boardId, pageId, listOf(elementId)).single()
}

/**
 * Inserts a new empty page directly after an existing page with the persistent local teacher
 * author (`P2`, `T1`).
 */
class AddPageUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Appends a `create_page` op inserting a new [background] page right after [afterPageId] on
     * [boardId] and returns the appended op.
     *
     * @throws IllegalArgumentException if [boardId] or [afterPageId] does not exist.
     */
    suspend operator fun invoke(
        boardId: BoardId,
        afterPageId: PageId,
        background: PageBackground = PageBackground.PLAIN,
    ): CanvasOp.CreatePage {
        val board = requireNotNull(boardReader.getBoard(boardId)) {
            "Board ${boardId.value} does not exist"
        }
        val afterIndex = board.pages.indexOfFirst { it.id == afterPageId }
        require(afterIndex >= 0) {
            "Page ${afterPageId.value} does not exist on board ${boardId.value}"
        }
        val op = CanvasOp.CreatePage(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = idGenerator.nextPageId(),
            author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
            page = PageSpec(index = afterIndex + 1, background = background),
            createdAt = clock.now(),
        )
        opLogWriter.append(op)
        return op
    }
}
