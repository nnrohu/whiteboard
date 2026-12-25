package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementChanges
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ElementRotation
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.CancellationException
import kotlin.time.Clock

/** Target page scope for Notes PDF export (`PDF4`, `S14-02`). */
enum class PdfExportScope {
    ALL_PAGES,
    CURRENT_PAGE,
}

/** Options controlling offline Notes PDF generation (`PDF4`, `S14-02`). */
data class PdfExportOptions(
    val scope: PdfExportScope = PdfExportScope.ALL_PAGES,
    val includeTitleHeader: Boolean = true,
    val includePageNumbers: Boolean = true,
    val currentPageId: PageId? = null,
)

/** Open/closed extension of [BoardPdfExporter] accepting [PdfExportOptions] (`PDF4`, `S14-02`). */
fun interface BoardPdfOptionsExporter {
    /** Renders [board] using [options] and returns its [ExportedPdf] descriptor. */
    suspend fun export(board: Board, options: PdfExportOptions): ExportedPdf
}

/** Loads a board from its op log and exports it as an offline Notes PDF using [PdfExportOptions] (`PDF4`). */
class ExportBoardPdfWithOptionsUseCase(
    private val boardReader: BoardReader,
    private val pdfExporter: BoardPdfOptionsExporter,
) {
    /**
     * Exports [boardId] with [options].
     *
     * @throws IllegalArgumentException if [boardId] does not exist, has no pages, or
     * [PdfExportOptions.currentPageId] is missing from the board when scope is `CURRENT_PAGE`.
     * @throws CorruptOpLogException if the board's op log cannot be decoded.
     */
    suspend operator fun invoke(boardId: BoardId, options: PdfExportOptions = PdfExportOptions()): ExportedPdf {
        val board = requireNotNull(boardReader.getBoard(boardId)) {
            "Board ${boardId.value} does not exist"
        }
        require(board.pages.isNotEmpty()) { "Board ${boardId.value} has no pages to export" }
        val pageId = options.currentPageId
        if (options.scope == PdfExportScope.CURRENT_PAGE && pageId != null) {
            require(board.pages.any { it.id == pageId }) {
                "Page ${pageId.value} does not exist on board ${boardId.value}"
            }
        }
        return pdfExporter.export(board, options)
    }
}

/**
 * Rotates or resets a single selected [Element] without bumping `canvas-ops` (`1.6`, `RT1`).
 *
 * - If `element.rotation == null` (first-ever rotation), emits an atomic `remove_element` +
 *   `add_element` group (`ADR 0008`, fresh [ElementId]) because `InverseSpec` forbids inverting
 *   `update_element` from unset `rotation` in `canvas-ops 1.0`. Single-step `Undo` restores the
 *   exact original element at its original stacking slot.
 * - If `element.rotation != null` (subsequent rotations or reset to `0.0`), emits one
 *   `update_element` op preserving both [ElementId] and z-order.
 */
class RotateSelectionUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Rotates [elementId] by [deltaDegrees] clockwise (normalized to `(-180, 180]`). */
    suspend fun rotateBy(
        boardId: BoardId,
        pageId: PageId,
        elementId: ElementId,
        deltaDegrees: Double,
    ): Result<Element?> = loadElement(boardId, pageId, elementId).fold(
        onFailure = { Result.failure(it) },
        onSuccess = { element ->
            if (element == null) {
                Result.success(null)
            } else {
                val nextAngle = ElementRotation.rotatedAngle(element.rotation, deltaDegrees)
                applyRotation(boardId, pageId, element, nextAngle)
            }
        },
    )

    /** Resets [elementId] back to `0.0°` (no-op when already unset or zero). */
    suspend fun resetRotation(boardId: BoardId, pageId: PageId, elementId: ElementId): Result<Element?> =
        loadElement(boardId, pageId, elementId).fold(
            onFailure = { Result.failure(it) },
            onSuccess = { element ->
                when {
                    element == null -> Result.success(null)
                    ElementRotation.isZero(element.rotation) -> Result.success(element)
                    else -> applyRotation(boardId, pageId, element, 0.0)
                }
            },
        )

    private suspend fun loadElement(boardId: BoardId, pageId: PageId, elementId: ElementId): Result<Element?> = try {
        val board = requireNotNull(boardReader.getBoard(boardId)) { "Board ${boardId.value} does not exist" }
        val page = requireNotNull(board.pages.find { it.id == pageId }) {
            "Page ${pageId.value} does not exist on board ${boardId.value}"
        }
        Result.success(page.elements.find { it.id == elementId })
    } catch (e: CancellationException) {
        throw e
    } catch (e: CorruptOpLogException) {
        Result.failure(e)
    } catch (e: IllegalArgumentException) {
        Result.failure(e)
    }

    private suspend fun applyRotation(
        boardId: BoardId,
        pageId: PageId,
        element: Element,
        targetDegrees: Double,
    ): Result<Element?> {
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val createdAt = clock.now()
        return try {
            val rotated = if (element.rotation == null) {
                val replacement = ElementRotation.withRotation(element, targetDegrees, id = idGenerator.nextElementId())
                val groupId = idGenerator.nextGroupId()
                opLogWriter.appendAll(
                    listOf(
                        CanvasOp.RemoveElement(
                            opId = idGenerator.nextOpId(),
                            boardId = boardId,
                            pageId = pageId,
                            author = author,
                            elementId = element.id,
                            createdAt = createdAt,
                            groupId = groupId,
                        ),
                        CanvasOp.AddElement(
                            opId = idGenerator.nextOpId(),
                            boardId = boardId,
                            pageId = pageId,
                            author = author,
                            element = replacement,
                            createdAt = createdAt,
                            groupId = groupId,
                        ),
                    ),
                )
                replacement
            } else {
                val updated = ElementRotation.withRotation(element, targetDegrees, id = element.id)
                opLogWriter.append(
                    CanvasOp.UpdateElement(
                        opId = idGenerator.nextOpId(),
                        boardId = boardId,
                        pageId = pageId,
                        author = author,
                        elementId = element.id,
                        changes = ElementChanges(rotation = targetDegrees),
                        createdAt = createdAt,
                    ),
                )
                updated
            }
            Result.success(rotated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidCanvasOpException) {
            Result.failure(e)
        } catch (e: CorruptOpLogException) {
            Result.failure(e)
        }
    }
}
