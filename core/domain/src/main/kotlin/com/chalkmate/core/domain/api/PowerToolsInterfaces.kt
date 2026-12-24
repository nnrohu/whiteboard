package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.PenWidthPreset
import kotlin.time.Clock

/** MIME type advertised for exported `.chalkmate` ZIP backup archives (`BK1`, `BK2`). */
const val MIME_TYPE_CHALKMATE_BACKUP: String = "application/zip"

/** File extension used for offline Chalkmate board backup archives (`BK1`). */
const val BACKUP_FILE_EXTENSION: String = ".chalkmate"

private const val COPY_SUFFIX: String = " copy"

/** User-selectable Home screen board sorting options (`HS1`). */
enum class BoardSortOrder {
    RECENTLY_EDITED,
    TITLE_ASC,
    MOST_PAGES,
}

/**
 * Pure-Kotlin descriptor for a written `.chalkmate` backup archive ready for the platform share
 * sheet (`BK1`). [uri] is an opaque string handle (`FileProvider` `content://` URI).
 */
data class ExportedBackup(
    val uri: String,
    val displayName: String,
    val mimeType: String = MIME_TYPE_CHALKMATE_BACKUP,
    val sizeBytes: Long,
) {
    init {
        require(uri.isNotBlank()) { "uri must not be blank" }
        require(displayName.isNotBlank()) { "displayName must not be blank" }
        require(mimeType.isNotBlank()) { "mimeType must not be blank" }
        require(sizeBytes > 0L) { "sizeBytes must be > 0, got $sizeBytes" }
    }
}

/** Summary of a board safely imported from a `.chalkmate` backup with remapped IDs (`BK2`). */
data class ImportedBoardResult(
    val boardId: BoardId,
    val title: String?,
    val pageCount: Int,
    val opCount: Int,
    val assetCount: Int,
) {
    init {
        require(pageCount >= 1) { "pageCount must be >= 1, got $pageCount" }
        require(opCount >= 1) { "opCount must be >= 1, got $opCount" }
        require(assetCount >= 0) { "assetCount must be >= 0, got $assetCount" }
    }
}

/** Exports an entire board (op log + referenced PNG assets) as a `.chalkmate` archive (`BK1`). */
fun interface BoardBackupExporter {
    /** Writes a `.chalkmate` backup for [boardId] and returns its [ExportedBackup] handle. */
    suspend fun exportBackup(boardId: BoardId): Result<ExportedBackup>
}

/** Validates and imports a `.chalkmate` backup archive from an opaque document URI (`BK2`). */
fun interface BoardBackupImporter {
    /** Imports the archive at [uri] into a new board with freshly remapped identifiers. */
    suspend fun importBackup(uri: String): Result<ImportedBoardResult>
}

/** Validates board readability before delegating `.chalkmate` export to [BoardBackupExporter] (`BK1`). */
class ExportBoardBackupUseCase(private val boardReader: BoardReader, private val backupExporter: BoardBackupExporter) {
    /** Exports [boardId], failing cleanly when the board is missing, empty, or corrupt. */
    suspend operator fun invoke(boardId: BoardId): Result<ExportedBackup> {
        val boardResult = try {
            val board = requireNotNull(boardReader.getBoard(boardId)) {
                "Board ${boardId.value} does not exist"
            }
            require(board.pages.isNotEmpty()) { "Board ${boardId.value} has no pages to export" }
            Result.success(Unit)
        } catch (e: CorruptOpLogException) {
            Result.failure(e)
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        }
        return if (boardResult.isFailure) {
            Result.failure(requireNotNull(boardResult.exceptionOrNull()))
        } else {
            backupExporter.exportBackup(boardId)
        }
    }
}

/** Validates a non-blank document URI before delegating import to [BoardBackupImporter] (`BK2`). */
class ImportBoardBackupUseCase(private val backupImporter: BoardBackupImporter) {
    /** Imports the `.chalkmate` archive referenced by [uri]. */
    suspend operator fun invoke(uri: String): Result<ImportedBoardResult> = if (uri.isBlank()) {
        Result.failure(IllegalArgumentException("Backup URI must not be blank"))
    } else {
        backupImporter.importBackup(uri)
    }
}

/**
 * Duplicates an existing page immediately after it (matching background, optional `"<title> copy"`
 * truncated to 80 code points, cloned elements with fresh [ElementId]s reusing existing
 * [com.chalkmate.core.model.AssetId]s) inside one atomic undoable group (`PP1`).
 */
class DuplicatePageUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Appends `create_page` followed by cloned `add_element` ops for [pageId] on [boardId],
     * returning the committed ops (empty when the board or page does not exist).
     */
    suspend operator fun invoke(boardId: BoardId, pageId: PageId): List<CanvasOp> {
        val board = boardReader.getBoard(boardId)
        val pageIndex = board?.pages?.indexOfFirst { it.id == pageId } ?: -1
        if (board == null || pageIndex < 0) return emptyList()

        val sourcePage = board.pages[pageIndex]
        val newPageId = idGenerator.nextPageId()
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val createdAt = clock.now()
        val groupId = if (sourcePage.elements.isNotEmpty()) idGenerator.nextGroupId() else null
        val createPageOp = CanvasOp.CreatePage(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = newPageId,
            author = author,
            page = PageSpec(
                index = pageIndex + 1,
                background = sourcePage.background,
                title = sourcePage.title?.let(::duplicatePageTitle),
            ),
            createdAt = createdAt,
            groupId = groupId,
        )
        val addOps = sourcePage.elements.map { element ->
            CanvasOp.AddElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = newPageId,
                author = author,
                element = cloneElementWithNewId(element, idGenerator.nextElementId()),
                createdAt = createdAt,
                groupId = groupId,
            )
        }
        val ops = listOf(createPageOp) + addOps
        opLogWriter.appendAll(ops)
        return ops
    }
}

/**
 * Removes every element on an active page top-down inside one atomic undoable batch (`PP2`).
 * Single-element clears emit `1.0`; multi-element clears share a `1.1` `groupId`.
 */
class ClearPageUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Clears [pageId] on [boardId], returning the appended ops (empty if missing or already empty). */
    suspend operator fun invoke(boardId: BoardId, pageId: PageId): List<CanvasOp.RemoveElement> {
        val board = boardReader.getBoard(boardId)
        val page = board?.pages?.find { it.id == pageId }
        if (board == null || page == null || page.elements.isEmpty()) return emptyList()

        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val createdAt = clock.now()
        val groupId = if (page.elements.size > 1) idGenerator.nextGroupId() else null
        val ops = page.elements.asReversed().map { element ->
            CanvasOp.RemoveElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = author,
                elementId = element.id,
                createdAt = createdAt,
                groupId = groupId,
            )
        }
        opLogWriter.appendAll(ops)
        return ops
    }
}

/**
 * Reorders a page's live elements with one undoable page-level `reorder_elements` op (`1.6`,
 * ADR 0014, `ZO1`, `ZO2`).
 */
class ReorderElementsUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Validates that [newOrder] is an exact permutation of live elements on [pageId] and appends
     * `reorder_elements` (`1.6`), returning `null` without writing when unchanged or `< 2` items.
     */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        newOrder: List<ElementId>,
    ): CanvasOp.ReorderElements? {
        val page = requireExistingPageForPowerTool(boardReader, boardId, pageId)
        val currentOrder = page.elements.map(Element::id)
        require(newOrder.size == currentOrder.size && newOrder.toSet() == currentOrder.toSet()) {
            "newOrder must be an exact permutation of live elements ${currentOrder.map(ElementId::value)}"
        }
        return if (currentOrder.size < CanvasOp.MIN_REORDER_ELEMENTS || newOrder == currentOrder) {
            null
        } else {
            val op = CanvasOp.ReorderElements(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
                elementIds = newOrder,
                createdAt = clock.now(),
            )
            opLogWriter.append(op)
            op
        }
    }

    /** Moves [selectedIds] to the front (end of stacking order), preserving their relative order. */
    suspend fun bringToFront(
        boardId: BoardId,
        pageId: PageId,
        selectedIds: Set<ElementId>,
    ): CanvasOp.ReorderElements? {
        val page = requireExistingPageForPowerTool(boardReader, boardId, pageId)
        val currentOrder = page.elements.map(Element::id)
        val (selected, unselected) = currentOrder.partition { it in selectedIds }
        return if (selected.isEmpty() || unselected.isEmpty()) {
            null
        } else {
            invoke(boardId, pageId, unselected + selected)
        }
    }

    /** Moves [selectedIds] to the back (start of stacking order), preserving their relative order. */
    suspend fun sendToBack(boardId: BoardId, pageId: PageId, selectedIds: Set<ElementId>): CanvasOp.ReorderElements? {
        val page = requireExistingPageForPowerTool(boardReader, boardId, pageId)
        val currentOrder = page.elements.map(Element::id)
        val (selected, unselected) = currentOrder.partition { it in selectedIds }
        return if (selected.isEmpty() || unselected.isEmpty()) {
            null
        } else {
            invoke(boardId, pageId, selected + unselected)
        }
    }
}

/** Updates the persisted pen width preset (`PP3`). */
class UpdatePenWidthPresetUseCase(private val sessionSettingsRepository: SessionSettingsRepository) {
    /** Persists [preset] for future pen strokes without altering existing strokes. */
    suspend operator fun invoke(preset: PenWidthPreset) {
        sessionSettingsRepository.updateSettings { it.withPenWidthPreset(preset) }
    }
}

/** Updates the persisted highlighter width preset (`PP3`). */
class UpdateHighlighterWidthPresetUseCase(private val sessionSettingsRepository: SessionSettingsRepository) {
    /** Persists [preset] for future highlighter strokes without altering existing strokes. */
    suspend operator fun invoke(preset: HighlighterWidthPreset) {
        sessionSettingsRepository.updateSettings { it.withHighlighterWidthPreset(preset) }
    }
}

internal fun duplicatePageTitle(title: String): String {
    val maxBaseCodePoints = CanvasOp.BOARD_TITLE_MAX_CODE_POINTS - COPY_SUFFIX.length
    val base = if (title.codePointCount(0, title.length) > maxBaseCodePoints) {
        val endIndex = title.offsetByCodePoints(0, maxBaseCodePoints)
        title.substring(0, endIndex).trimEnd { it.isWhitespace() }
    } else {
        title
    }
    return "$base$COPY_SUFFIX"
}

internal fun cloneElementWithNewId(element: Element, newId: ElementId): Element = when (element) {
    is Element.Stroke -> element.copy(id = newId)
    is Element.Text -> element.copy(id = newId)
    is Element.Shape -> element.copy(id = newId)
    is Element.Equation -> element.copy(id = newId)
    is Element.Image -> element.copy(id = newId)
}

private suspend fun requireExistingPageForPowerTool(boardReader: BoardReader, boardId: BoardId, pageId: PageId): Page {
    val board = requireNotNull(boardReader.getBoard(boardId)) {
        "Board ${boardId.value} does not exist"
    }
    return requireNotNull(board.pages.find { it.id == pageId }) {
        "Page ${pageId.value} does not exist on board ${boardId.value}"
    }
}
