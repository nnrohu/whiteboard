package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.SystemReason
import kotlin.time.Clock

private const val DEFAULT_FALLBACK_BOARD_TITLE: String = "Board"

/** Page definition inside a starter [BoardTemplate] (`TP1`). */
data class BoardTemplatePageSpec(val background: PageBackground, val title: String? = null) {
    init {
        if (title != null) CanvasOp.requireValidBoardTitle(title)
    }
}

/** Built-in offline starter decks selectable on Home (`TP1`, Sprint 9). */
enum class BoardTemplate(val defaultTitle: String, val pages: List<BoardTemplatePageSpec>) {
    BLANK(
        defaultTitle = "Blank",
        pages = listOf(BoardTemplatePageSpec(PageBackground.PLAIN)),
    ),
    RULED_LESSON(
        defaultTitle = "Ruled lesson",
        pages = listOf(
            BoardTemplatePageSpec(PageBackground.RULED, "Warm-up"),
            BoardTemplatePageSpec(PageBackground.RULED, "Lesson"),
            BoardTemplatePageSpec(PageBackground.RULED, "Practice"),
        ),
    ),
    GRID_MATH(
        defaultTitle = "Grid math",
        pages = listOf(
            BoardTemplatePageSpec(PageBackground.GRID, "Setup"),
            BoardTemplatePageSpec(PageBackground.GRID, "Worked examples"),
        ),
    ),
    DOT_NOTES(
        defaultTitle = "Dot notes",
        pages = listOf(
            BoardTemplatePageSpec(PageBackground.DOTS),
            BoardTemplatePageSpec(PageBackground.DOTS),
        ),
    ),
}

/**
 * Pure-Kotlin read-only provider supplying downscaled cached PNG bytes for Home board cards
 * (`HT1`, `F9`). Returns `null` when no cached dry-page preview exists yet.
 */
fun interface BoardThumbnailProvider {
    /** Returns PNG bytes (typically `<= 320 x 180`) for [boardId], or `null` on cache miss. */
    suspend fun loadThumbnailPng(boardId: BoardId): ByteArray?
}

/**
 * Creates a multi-page board from a starter [BoardTemplate] in one atomic ungrouped `appendAll`
 * batch using `Author.System(SystemReason.TEMPLATE)` (`TP1`, zero contract bump).
 */
class CreateBoardFromTemplateUseCase(
    private val opLogWriter: OpLogWriter,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Appends `create_page` (`1.0`) ops for each template page plus `set_board_title` (`1.2`) and
     * returns the initialized [Board].
     */
    suspend operator fun invoke(template: BoardTemplate, customTitle: String? = null): Board {
        val boardId = idGenerator.nextBoardId()
        val createdAt = clock.now()
        val resolvedTitle = (customTitle ?: template.defaultTitle).trim { it.isWhitespace() }
        CanvasOp.requireValidBoardTitle(resolvedTitle)
        val systemAuthor = Author.System(SystemReason.TEMPLATE)
        val pages = mutableListOf<Page>()
        val ops = mutableListOf<CanvasOp>()

        template.pages.forEachIndexed { index, spec ->
            val pageId = idGenerator.nextPageId()
            ops += CanvasOp.CreatePage(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = systemAuthor,
                page = PageSpec(index = index, background = spec.background, title = spec.title),
                createdAt = createdAt,
                schemaVersion = CanvasOp.SCHEMA_VERSION_1_0,
            )
            pages += Page(id = pageId, background = spec.background, title = spec.title)
        }
        ops += CanvasOp.SetBoardTitle(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            author = systemAuthor,
            title = resolvedTitle,
            createdAt = createdAt,
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_2,
        )
        opLogWriter.appendAll(ops)
        return Board(id = boardId, pages = pages, title = resolvedTitle)
    }
}

/**
 * Clones an entire board into a fresh `BoardId` with fresh `PageId`s and `ElementId`s while
 * reusing existing `AssetId`s safely (protected by `RoomBoardDeleter`'s cross-board check) (`BD1`).
 */
class DuplicateBoardUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
    private val fallbackTitle: String = DEFAULT_FALLBACK_BOARD_TITLE,
) {
    /**
     * Duplicates [sourceBoardId] into a new board titled `"<title> copy"` (truncated on Unicode
     * code-point boundary to 80 code points). Returns `null` without writing if the source board
     * does not exist or has no pages.
     */
    suspend operator fun invoke(sourceBoardId: BoardId): Board? {
        val source = boardReader.getBoard(sourceBoardId)
        if (source == null || source.pages.isEmpty()) return null

        val newBoardId = idGenerator.nextBoardId()
        val createdAt = clock.now()
        val copyTitle = duplicatePageTitle(source.title?.takeIf(String::isNotBlank) ?: fallbackTitle)
        CanvasOp.requireValidBoardTitle(copyTitle)
        val systemAuthor = Author.System(SystemReason.TEMPLATE)
        val ops = mutableListOf<CanvasOp>()
        val clonedPages = mutableListOf<Page>()

        source.pages.forEachIndexed { index, page ->
            val newPageId = idGenerator.nextPageId()
            ops += CanvasOp.CreatePage(
                opId = idGenerator.nextOpId(),
                boardId = newBoardId,
                pageId = newPageId,
                author = systemAuthor,
                page = PageSpec(index = index, background = page.background, title = page.title),
                createdAt = createdAt,
                schemaVersion = CanvasOp.SCHEMA_VERSION_1_0,
            )
            val clonedElements = page.elements.map { element ->
                val cloned = cloneElementWithNewId(element, idGenerator.nextElementId())
                ops += CanvasOp.AddElement(
                    opId = idGenerator.nextOpId(),
                    boardId = newBoardId,
                    pageId = newPageId,
                    author = systemAuthor,
                    element = cloned,
                    createdAt = createdAt,
                    schemaVersion = CanvasOp.SCHEMA_VERSION_1_0,
                )
                cloned
            }
            clonedPages += Page(
                id = newPageId,
                background = page.background,
                elements = clonedElements,
                title = page.title,
            )
        }
        ops += CanvasOp.SetBoardTitle(
            opId = idGenerator.nextOpId(),
            boardId = newBoardId,
            author = systemAuthor,
            title = copyTitle,
            createdAt = createdAt,
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_2,
        )
        opLogWriter.appendAll(ops)
        return Board(id = newBoardId, pages = clonedPages, title = copyTitle)
    }
}
