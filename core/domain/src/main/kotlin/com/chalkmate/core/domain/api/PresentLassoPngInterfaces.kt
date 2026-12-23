package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokeTransform
import javax.inject.Inject
import kotlin.time.Clock

/** MIME type for single-page PNG exports (`PNG1`, `present-and-canvas-editing`). */
const val MIME_TYPE_PNG: String = "image/png"

/**
 * Pure-Kotlin metadata describing a rendered offline single-page PNG ready for the platform share
 * sheet (`PNG1`, `PNG2`, `present-and-canvas-editing`). [uri] is an opaque string handle (such as a
 * `FileProvider` `content://` URI string) so `core:domain` stays free of `android.net.Uri`.
 */
data class ExportedImage(
    val uri: String,
    val displayName: String,
    val mimeType: String = MIME_TYPE_PNG,
    val sizeBytes: Long,
) {
    init {
        require(uri.isNotBlank()) { "uri must not be blank" }
        require(displayName.isNotBlank()) { "displayName must not be blank" }
        require(mimeType.isNotBlank()) { "mimeType must not be blank" }
        require(sizeBytes > 0L) { "sizeBytes must be > 0, got $sizeBytes" }
    }
}

/** Exports one page of a board as an offline light-paper PNG image (`PNG1`, `PNG2`). */
fun interface BoardImageExporter {
    /** Renders [pageId] on [boardId] to a PNG image and returns its [ExportedImage] descriptor. */
    suspend fun exportPagePng(boardId: BoardId, pageId: PageId): Result<ExportedImage>
}

/**
 * Validates that [boardId] and [pageId] exist on a readable board before delegating PNG export to
 * [BoardImageExporter] (`PNG1`, `PNG2`).
 */
class ExportPageImageUseCase @Inject constructor(
    private val boardReader: BoardReader,
    private val imageExporter: BoardImageExporter,
) {
    /**
     * Exports [pageId] on [boardId] as a light-paper PNG, returning [Result.failure] with
     * [CorruptOpLogException] or [IllegalArgumentException] when the board or page cannot be read.
     */
    suspend operator fun invoke(boardId: BoardId, pageId: PageId): Result<ExportedImage> {
        val failure = loadExistingPage(boardReader, boardId, pageId).exceptionOrNull()
        return if (failure != null) Result.failure(failure) else imageExporter.exportPagePng(boardId, pageId)
    }
}

/**
 * Sets or clears an existing page's title by appending one teacher-authored `set_page_title` op
 * (`canvas-ops` `1.4`, ADR 0012, `PT1`, `PT2`). Returns `null` without writing when unchanged.
 */
class SetPageTitleUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Trims [rawTitle], maps blank input to `null` (clearing the title), validates non-null input
     * with [CanvasOp.requireValidBoardTitle], and appends `set_page_title` (`1.4`) when changed.
     *
     * @throws IllegalArgumentException if [rawTitle] is invalid or [boardId]/[pageId] is missing.
     * @throws CorruptOpLogException if the board's op log cannot be decoded.
     */
    suspend operator fun invoke(boardId: BoardId, pageId: PageId, rawTitle: String?): CanvasOp.SetPageTitle? {
        val normalizedTitle = rawTitle?.trim { it.isWhitespace() }?.ifEmpty { null }
        if (normalizedTitle != null) {
            CanvasOp.requireValidBoardTitle(normalizedTitle)
        }
        val page = requireExistingPage(boardReader, boardId, pageId)
        if (page.title == normalizedTitle) return null

        val op = CanvasOp.SetPageTitle(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
            title = normalizedTitle,
            createdAt = clock.now(),
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_4,
        )
        opLogWriter.append(op)
        return op
    }
}

/**
 * Moves selected [Element.Stroke] elements together in one atomic undoable batch clamped inside
 * the `1600 x 900` page coordinate space (`LS2`, `LS4`, Q7).
 *
 * Single-stroke moves emit ungrouped `update_element` (`1.0`); multi-stroke moves share one new
 * `groupId` (`1.1`) committed via [OpLogWriter.appendAll].
 */
class MoveElementsUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Translates existing [Element.Stroke] elements matching [elementIds] on [pageId] by
     * `(dx, dy)` clamped to page bounds, returning the appended ops (empty when no strokes match
     * or the clamped delta is `(0.0, 0.0)`).
     *
     * @throws IllegalArgumentException if delta is non-finite or [boardId]/[pageId] is missing.
     * @throws CorruptOpLogException if the board's op log cannot be decoded.
     */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        elementIds: List<ElementId>,
        dx: Double,
        dy: Double,
    ): List<CanvasOp.UpdateElement> {
        require(dx.isFinite() && dy.isFinite()) { "Delta must be finite: ($dx, $dy)" }
        val page = requireExistingPage(boardReader, boardId, pageId)
        val targetIds = elementIds.toSet()
        val selectedStrokes = page.elements.filterIsInstance<Element.Stroke>().filter { it.id in targetIds }
        val combinedBounds = StrokeTransform.combinedBounds(selectedStrokes)
        val clamped = combinedBounds?.let { StrokeTransform.clampDelta(it, dx, dy) }
        return if (clamped == null || (clamped.dx == 0.0 && clamped.dy == 0.0)) {
            emptyList()
        } else {
            val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
            val createdAt = clock.now()
            val groupId = if (selectedStrokes.size > 1) idGenerator.nextGroupId() else null
            val ops = selectedStrokes.map { stroke ->
                CanvasOp.UpdateElement(
                    opId = idGenerator.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = author,
                    elementId = stroke.id,
                    changes = StrokeTransform.translateChanges(stroke, clamped.dx, clamped.dy),
                    createdAt = createdAt,
                    groupId = groupId,
                )
            }
            opLogWriter.appendAll(ops)
            ops
        }
    }
}

/**
 * Duplicates selected [Element.Stroke] elements in board stacking order with a clamped page-unit
 * offset in one atomic undoable batch (`LS3`, `LS4`).
 *
 * Single-stroke duplicates emit ungrouped `add_element` (`1.0`); multi-stroke duplicates share one
 * new `groupId` (`1.1`) committed via [OpLogWriter.appendAll].
 */
class DuplicateElementsUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Copies existing [Element.Stroke] elements matching [elementIds] on [pageId] with fresh
     * [ElementId]s and returns the new copy IDs in stacking order (empty when no strokes match).
     * Returns [Result.failure] for corrupt/missing boards, missing pages, or rejected writes.
     */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        elementIds: List<ElementId>,
    ): Result<List<ElementId>> {
        val pageResult = loadExistingPage(boardReader, boardId, pageId)
        val page = pageResult.getOrNull() ?: return Result.failure(requireNotNull(pageResult.exceptionOrNull()))
        val targetIds = elementIds.toSet()
        val selectedStrokes = page.elements.filterIsInstance<Element.Stroke>().filter { it.id in targetIds }
        val combinedBounds = StrokeTransform.combinedBounds(selectedStrokes)
        return if (combinedBounds == null) {
            Result.success(emptyList())
        } else {
            appendDuplicates(boardId, pageId, selectedStrokes, combinedBounds)
        }
    }

    private suspend fun appendDuplicates(
        boardId: BoardId,
        pageId: PageId,
        selectedStrokes: List<Element.Stroke>,
        combinedBounds: Bounds,
    ): Result<List<ElementId>> {
        val offset = StrokeTransform.duplicateOffset(combinedBounds)
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val createdAt = clock.now()
        val groupId = if (selectedStrokes.size > 1) idGenerator.nextGroupId() else null
        val ops = selectedStrokes.map { stroke ->
            val changes = StrokeTransform.translateChanges(stroke, offset.dx, offset.dy)
            CanvasOp.AddElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = author,
                element = stroke.copy(
                    id = idGenerator.nextElementId(),
                    bounds = requireNotNull(changes.bounds),
                    points = requireNotNull(changes.points),
                ),
                createdAt = createdAt,
                groupId = groupId,
            )
        }
        return try {
            opLogWriter.appendAll(ops)
            Result.success(ops.map { it.element.id })
        } catch (e: InvalidCanvasOpException) {
            Result.failure(e)
        }
    }
}

/**
 * Deletes selected elements on a page top-down in one atomic undoable batch (`LS3`, `LS4`).
 *
 * Single-element deletes emit ungrouped `remove_element` (`1.0`); multi-element deletes share one
 * new `groupId` (`1.1`) committed via [OpLogWriter.appendAll].
 */
class DeleteElementsUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Atomically removes existing elements matching [elementIds] on [pageId] from top of stacking
     * order down, returning the appended ops (empty when no elements match).
     *
     * @throws IllegalArgumentException if [boardId] or [pageId] does not exist.
     * @throws CorruptOpLogException if the board's op log cannot be decoded.
     */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        elementIds: List<ElementId>,
    ): List<CanvasOp.RemoveElement> {
        val page = requireExistingPage(boardReader, boardId, pageId)
        val targetIds = elementIds.toSet()
        val existingIds = page.elements.asReversed().filter { it.id in targetIds }.map { it.id }
        if (existingIds.isEmpty()) return emptyList()

        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val createdAt = clock.now()
        val groupId = if (existingIds.size > 1) idGenerator.nextGroupId() else null
        val ops = existingIds.map { elementId ->
            CanvasOp.RemoveElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = author,
                elementId = elementId,
                createdAt = createdAt,
                groupId = groupId,
            )
        }
        opLogWriter.appendAll(ops)
        return ops
    }
}

private suspend fun requireExistingPage(boardReader: BoardReader, boardId: BoardId, pageId: PageId): Page {
    val board = requireNotNull(boardReader.getBoard(boardId)) {
        "Board ${boardId.value} does not exist"
    }
    return requireNotNull(board.pages.find { it.id == pageId }) {
        "Page ${pageId.value} does not exist on board ${boardId.value}"
    }
}

private suspend fun loadExistingPage(boardReader: BoardReader, boardId: BoardId, pageId: PageId): Result<Page> = try {
    Result.success(requireExistingPage(boardReader, boardId, pageId))
} catch (e: CorruptOpLogException) {
    Result.failure(e)
} catch (e: IllegalArgumentException) {
    Result.failure(e)
}
