package com.chalkmate.core.domain.api

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementChanges
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ElementTransform
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import kotlin.time.Clock

/** Default stroke width (page units) for inserted shapes (`teaching-elements-and-page-order`, Q4). */
const val DEFAULT_SHAPE_STROKE_WIDTH: Double = 4.0

/** Default font size (page units) for inserted text elements (`teaching-elements-and-page-order`, Q5). */
const val DEFAULT_TEXT_FONT_SIZE: Double = 36.0

/** Default font size (page units) for inserted equation elements (`EQ1`). */
const val DEFAULT_EQUATION_SIZE: Double = 48.0

/**
 * Pure-Kotlin storage contract for normalized app-private PNG assets referenced by [Element.Image]
 * (`EL3`, `EL4`, `S1`). Implementations enforce strict [AssetId] validation and atomic writes.
 */
interface LocalImageAssetStore {
    /** Persists normalized [pngBytes] under [assetId], replacing any existing file atomically. */
    suspend fun putPng(assetId: AssetId, pngBytes: ByteArray): Result<Unit>

    /** Returns stored PNG bytes for [assetId], or `null` when missing or unreadable. */
    suspend fun getPngBytes(assetId: AssetId): ByteArray?

    /** Deletes the stored file for [assetId] if present. */
    suspend fun deleteAsset(assetId: AssetId)

    /** Lists all valid [AssetId]s currently persisted on disk. */
    suspend fun listAssetIds(): Set<AssetId>

    /** Deletes every persisted asset not in [referencedAssetIds] and returns how many were removed. */
    suspend fun deleteUnreferenced(referencedAssetIds: Set<AssetId>): Int
}

/** Appends a single teacher-authored [Element.Shape] (`canvas-ops` `1.0`, `EL1`). */
class AddShapeUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Inserts a [shape] covering [bounds] using [strokeColor], optional [fillColor], and
     * [strokeWidth] (default `4.0` page units).
     */
    @Suppress("LongParameterList")
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        shape: ShapeKind,
        bounds: Bounds,
        strokeColor: ColorToken,
        fillColor: ColorToken? = null,
        strokeWidth: Double = DEFAULT_SHAPE_STROKE_WIDTH,
    ): CanvasOp.AddElement {
        requireExistingBoardPage(boardReader, boardId, pageId)
        val element = Element.Shape(
            id = idGenerator.nextElementId(),
            bounds = bounds,
            shape = shape,
            style = ShapeStyle(stroke = strokeColor, fill = fillColor, strokeWidth = strokeWidth),
        )
        val op = CanvasOp.AddElement(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
            element = element,
            createdAt = clock.now(),
        )
        opLogWriter.append(op)
        return op
    }
}

/** Appends a single teacher-authored [Element.Text] (`canvas-ops` `1.0`, `EL2`). */
class AddTextUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Validates [rawText] (`1..5000` trimmed chars) and appends an [Element.Text] on [pageId]. */
    @Suppress("LongParameterList")
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        bounds: Bounds,
        rawText: String,
        font: TextFont = TextFont.PRINT,
        color: ColorToken,
        size: Double = DEFAULT_TEXT_FONT_SIZE,
    ): CanvasOp.AddElement {
        val text = requireValidElementText(rawText)
        requireExistingBoardPage(boardReader, boardId, pageId)
        val element = Element.Text(
            id = idGenerator.nextElementId(),
            bounds = bounds,
            text = text,
            style = TextStyle(font = font, color = color, size = size),
        )
        val op = CanvasOp.AddElement(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
            element = element,
            createdAt = clock.now(),
        )
        opLogWriter.append(op)
        return op
    }
}

/** Updates an existing [Element.Text]'s content and style via `update_element` (`EL2`). */
class UpdateTextUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Validates [rawText] and [style] and appends `update_element`, returning `null` if unchanged.
     */
    @Suppress("LongParameterList")
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        elementId: ElementId,
        rawText: String,
        style: TextStyle,
        bounds: Bounds? = null,
    ): CanvasOp.UpdateElement? {
        val text = requireValidElementText(rawText)
        val page = requireExistingBoardPage(boardReader, boardId, pageId)
        val existing = requireNotNull(page.elements.find { it.id == elementId } as? Element.Text) {
            "Text element ${elementId.value} does not exist on page ${pageId.value}"
        }
        val nextBounds = bounds ?: existing.bounds
        return if (existing.text == text && existing.style == style && existing.bounds == nextBounds) {
            null
        } else {
            val op = CanvasOp.UpdateElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
                elementId = elementId,
                changes = ElementChanges(
                    bounds = nextBounds.takeIf { it != existing.bounds },
                    text = text,
                    style = style,
                ),
                createdAt = clock.now(),
            )
            opLogWriter.append(op)
            op
        }
    }
}

/** Appends a single teacher-authored [Element.Equation] (`canvas-ops` `1.0`, `EQ1`). */
class AddEquationUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Validates [rawLatex] (`1..5000` trimmed chars) and appends an [Element.Equation] on [pageId]. */
    @Suppress("LongParameterList")
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        bounds: Bounds,
        rawLatex: String,
        color: ColorToken,
        size: Double = DEFAULT_EQUATION_SIZE,
    ): CanvasOp.AddElement {
        val latex = requireValidEquationLatex(rawLatex)
        requireExistingBoardPage(boardReader, boardId, pageId)
        val element = Element.Equation(
            id = idGenerator.nextElementId(),
            bounds = bounds,
            latex = latex,
            style = TextStyle(font = TextFont.PRINT, color = color, size = size),
        )
        val op = CanvasOp.AddElement(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
            element = element,
            createdAt = clock.now(),
        )
        opLogWriter.append(op)
        return op
    }
}

/** Updates an existing [Element.Equation]'s LaTeX and style via `update_element` (`EQ1`). */
class UpdateEquationUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Validates [rawLatex] and [style] and appends `update_element`, returning `null` if unchanged. */
    @Suppress("LongParameterList")
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        elementId: ElementId,
        rawLatex: String,
        style: TextStyle,
        bounds: Bounds? = null,
    ): CanvasOp.UpdateElement? {
        val latex = requireValidEquationLatex(rawLatex)
        val page = requireExistingBoardPage(boardReader, boardId, pageId)
        val existing = requireNotNull(page.elements.find { it.id == elementId } as? Element.Equation) {
            "Equation element ${elementId.value} does not exist on page ${pageId.value}"
        }
        val nextBounds = bounds ?: existing.bounds
        return if (existing.latex == latex && existing.style == style && existing.bounds == nextBounds) {
            null
        } else {
            val op = CanvasOp.UpdateElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
                elementId = elementId,
                changes = ElementChanges(
                    bounds = nextBounds.takeIf { it != existing.bounds },
                    latex = latex,
                    style = style,
                ),
                createdAt = clock.now(),
            )
            opLogWriter.append(op)
            op
        }
    }
}

/**
 * Persists normalized PNG bytes into [LocalImageAssetStore] and appends a teacher-authored
 * [Element.Image] op with required accessibility `alt` text (`EL3`, `S1`).
 */
class InsertImageUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val assetStore: LocalImageAssetStore,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Stores [pngBytes] under a new [AssetId], appends `add_element` (`kind = "image"`), and
     * cleans up the newly written asset if appending the op fails.
     */
    @Suppress("LongParameterList")
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        bounds: Bounds,
        pngBytes: ByteArray,
        rawAlt: String,
    ): Result<CanvasOp.AddElement> {
        val alt = runCatching { requireValidImageAlt(rawAlt) }.getOrElse { error ->
            return Result.failure(error)
        }
        val pageError = validateBoardPageOrNull(boardId, pageId)
        return if (pageError != null) {
            Result.failure(pageError)
        } else {
            persistAndAppendImage(boardId, pageId, bounds, pngBytes, alt)
        }
    }

    private suspend fun validateBoardPageOrNull(boardId: BoardId, pageId: PageId): Throwable? = try {
        requireExistingBoardPage(boardReader, boardId, pageId)
        null
    } catch (e: CorruptOpLogException) {
        e
    } catch (e: IllegalArgumentException) {
        e
    }

    @Suppress("LongParameterList")
    private suspend fun persistAndAppendImage(
        boardId: BoardId,
        pageId: PageId,
        bounds: Bounds,
        pngBytes: ByteArray,
        alt: String,
    ): Result<CanvasOp.AddElement> {
        val assetId = idGenerator.nextAssetId()
        val storeResult = assetStore.putPng(assetId, pngBytes)
        if (storeResult.isFailure) {
            return Result.failure(storeResult.exceptionOrNull() ?: IllegalStateException("Failed to store image"))
        }
        val op = CanvasOp.AddElement(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
            element = Element.Image(
                id = idGenerator.nextElementId(),
                bounds = bounds,
                assetId = assetId,
                alt = alt,
            ),
            createdAt = clock.now(),
        )
        return try {
            opLogWriter.append(op)
            Result.success(op)
        } catch (e: InvalidCanvasOpException) {
            assetStore.deleteAsset(assetId)
            Result.failure(e)
        } catch (e: CorruptOpLogException) {
            assetStore.deleteAsset(assetId)
            Result.failure(e)
        }
    }
}

/** Updates an existing [Element.Image]'s required accessibility `alt` text (`EL3`, `X1`). */
class UpdateImageAltUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Validates [rawAlt] (`1..1000` trimmed chars) and appends `update_element`, or `null` if unchanged. */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        elementId: ElementId,
        rawAlt: String,
    ): CanvasOp.UpdateElement? {
        val alt = requireValidImageAlt(rawAlt)
        val page = requireExistingBoardPage(boardReader, boardId, pageId)
        val existing = requireNotNull(page.elements.find { it.id == elementId } as? Element.Image) {
            "Image element ${elementId.value} does not exist on page ${pageId.value}"
        }
        return if (existing.alt == alt) {
            null
        } else {
            val op = CanvasOp.UpdateElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
                elementId = elementId,
                changes = ElementChanges(alt = alt),
                createdAt = clock.now(),
            )
            opLogWriter.append(op)
            op
        }
    }
}

/**
 * Resizes selected elements (`stroke`, `shape`, `text`, `image`) proportionally from [fromBounds]
 * into [toBounds] in one atomic undoable batch (`LS6`).
 */
class ResizeElementsUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Emits `1.0` single or `1.1` grouped `update_element` ops scaling matching elements from
     * [fromBounds] into [toBounds], returning an empty list when unchanged or no elements match.
     */
    @Suppress("LongParameterList")
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        elementIds: List<ElementId>,
        fromBounds: Bounds,
        toBounds: Bounds,
    ): List<CanvasOp.UpdateElement> {
        if (fromBounds == toBounds) return emptyList()
        val page = requireExistingBoardPage(boardReader, boardId, pageId)
        val targetIds = elementIds.toSet()
        val selected = page.elements.filter { it.id in targetIds && it.isEditableElement() }
        return if (selected.isEmpty()) {
            emptyList()
        } else {
            val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
            val createdAt = clock.now()
            val groupId = if (selected.size > 1) idGenerator.nextGroupId() else null
            val ops = selected.map { element ->
                CanvasOp.UpdateElement(
                    opId = idGenerator.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = author,
                    elementId = element.id,
                    changes = ElementTransform.resizeChanges(element, fromBounds, toBounds),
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
 * Reorders a board's live pages with one undoable board-level `reorder_pages` op (`1.5`, ADR 0013,
 * `RO1`, `RO2`).
 */
class ReorderPagesUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Validates that [newOrder] is an exact permutation of the board's live pages and appends
     * `reorder_pages` (`1.5`). Returns `null` without writing when [newOrder] already matches.
     */
    suspend operator fun invoke(boardId: BoardId, newOrder: List<PageId>): CanvasOp.ReorderPages? {
        val board = requireNotNull(boardReader.getBoard(boardId)) {
            "Board ${boardId.value} does not exist"
        }
        val currentOrder = board.pages.map(Page::id)
        require(newOrder.size == currentOrder.size && newOrder.toSet() == currentOrder.toSet()) {
            "newOrder must be an exact permutation of live pages ${currentOrder.map(PageId::value)}"
        }
        return if (newOrder == currentOrder) {
            null
        } else {
            val op = CanvasOp.ReorderPages(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
                pageIds = newOrder,
                createdAt = clock.now(),
            )
            opLogWriter.append(op)
            op
        }
    }
}

internal fun Element.isEditableElement(): Boolean = when (this) {
    is Element.Stroke,
    is Element.Shape,
    is Element.Text,
    is Element.Image,
    is Element.Equation,
    -> true
}

private suspend fun requireExistingBoardPage(boardReader: BoardReader, boardId: BoardId, pageId: PageId): Page {
    val board = requireNotNull(boardReader.getBoard(boardId)) {
        "Board ${boardId.value} does not exist"
    }
    return requireNotNull(board.pages.find { it.id == pageId }) {
        "Page ${pageId.value} does not exist on board ${boardId.value}"
    }
}

private fun requireValidElementText(rawText: String): String {
    val trimmed = rawText.trim()
    require(trimmed.length in 1..Element.Text.MAX_LENGTH) {
        "Text length must be in 1..${Element.Text.MAX_LENGTH}, got ${trimmed.length}"
    }
    return trimmed
}

private fun requireValidEquationLatex(rawLatex: String): String {
    val trimmed = rawLatex.trim()
    require(trimmed.length in 1..Element.Equation.MAX_LENGTH) {
        "Equation latex length must be in 1..${Element.Equation.MAX_LENGTH}, got ${trimmed.length}"
    }
    return trimmed
}

private fun requireValidImageAlt(rawAlt: String): String {
    val trimmed = rawAlt.trim()
    require(trimmed.length in 1..Element.Image.MAX_ALT_LENGTH) {
        "Image alt length must be in 1..${Element.Image.MAX_ALT_LENGTH}, got ${trimmed.length}"
    }
    return trimmed
}
