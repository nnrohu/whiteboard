package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.SystemReason
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlin.time.Clock

/**
 * Creates a new board with one plain template page and its formatted creation-time title in one
 * atomic ungrouped `appendAll` batch (`BH2`, ADR 0009).
 *
 * Neither op enters the undo/redo stacks: page 0 is `system/template` (`U9`) and `set_board_title`
 * is a board-level op (`canvas-ops` 1.2, ADR 0009).
 */
class CreateBoardUseCase(
    private val opLogWriter: OpLogWriter,
    private val boardTitleFormatter: BoardTitleFormatter,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Appends `create_page` (`1.0`) and `set_board_title` (`1.2`) for a new board and returns the
     * initialized [Board].
     *
     * @throws IllegalArgumentException if [boardTitleFormatter] returns an invalid board title.
     */
    suspend operator fun invoke(background: PageBackground = PageBackground.PLAIN): Board {
        val boardId = idGenerator.nextBoardId()
        val pageId = idGenerator.nextPageId()
        val createdAt = clock.now()
        val title = boardTitleFormatter.formatDefaultTitle(createdAt).trim { it.isWhitespace() }
        CanvasOp.requireValidBoardTitle(title)
        val systemAuthor = Author.System(SystemReason.TEMPLATE)
        val createPageOp = CanvasOp.CreatePage(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = systemAuthor,
            page = PageSpec(index = 0, background = background),
            createdAt = createdAt,
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_0,
        )
        val setTitleOp = CanvasOp.SetBoardTitle(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            author = systemAuthor,
            title = title,
            createdAt = createdAt,
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_2,
        )
        opLogWriter.appendAll(listOf(createPageOp, setTitleOp))
        return Board(
            id = boardId,
            pages = listOf(Page(id = pageId, background = background)),
            title = title,
        )
    }
}

/**
 * Renames an existing board by appending one teacher-authored `set_board_title` op (`BH4`,
 * ADR 0009). Board-level ops never enter the undo/redo stacks and never clear redo history.
 */
class RenameBoardUseCase(
    private val boardSummaryReader: BoardSummaryReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Trims and validates [title] (1..80 Unicode code points, single line), returning `null`
     * without writing when the trimmed title matches the board's current summary title.
     *
     * @throws IllegalArgumentException if [title] is invalid or [boardId] does not exist.
     */
    suspend operator fun invoke(boardId: BoardId, title: String): CanvasOp.SetBoardTitle? {
        val trimmed = title.trim { it.isWhitespace() }
        CanvasOp.requireValidBoardTitle(trimmed)
        val summary = requireNotNull(boardSummaryReader.getSummary(boardId)) {
            "Board ${boardId.value} does not exist"
        }
        if (summary.title == trimmed) return null

        val op = CanvasOp.SetBoardTitle(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
            title = trimmed,
            createdAt = clock.now(),
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_2,
        )
        opLogWriter.append(op)
        return op
    }
}

/**
 * Deletes a whole board from the device through [BoardDeleter] (`BH5`, `SV2`, ADR 0009).
 */
class DeleteBoardUseCase(private val boardDeleter: BoardDeleter) {
    /** Removes [boardId], delegating to [boardDeleter]. */
    suspend operator fun invoke(boardId: BoardId) {
        boardDeleter(boardId)
    }
}

/**
 * Observes all [BoardSummary] records ordered most recently changed first (`BH1`, `BH7`, `F9`).
 */
class ObserveBoardSummariesUseCase(private val boardSummaryReader: BoardSummaryReader) {
    /** Returns a reactive stream of board summaries newest-first. */
    operator fun invoke(): Flow<List<BoardSummary>> = boardSummaryReader.observeSummaries()
}

/**
 * Initial route chosen when the app launches (`N1`).
 */
sealed interface StartDestination {
    /** Open [boardId], optionally restoring [pageId] if still present on the board. */
    data class Board(val boardId: BoardId, val pageId: PageId?) : StartDestination

    /** Open the home screen listing all boards (or the empty state). */
    data object Home : StartDestination
}

/**
 * Resolves the initial [StartDestination] at app launch (`N1`):
 * - If [SessionSettings.startOnHome] is `true`, returns [StartDestination.Home].
 * - If [SessionSettings.lastBoardId] still exists, returns [StartDestination.Board] with its last
 *   page from [SessionSettings.lastPageFor].
 * - If any other board exists, returns [StartDestination.Home].
 * - Otherwise (first start with zero boards), creates one titled board via [CreateBoardUseCase]
 *   and opens its first page.
 */
class ResolveStartDestinationUseCase(
    private val boardSummaryReader: BoardSummaryReader,
    private val sessionSettingsRepository: SessionSettingsRepository,
    private val createBoard: CreateBoardUseCase,
) {
    /** Determines the destination to show on app start, creating a board only on first start. */
    suspend operator fun invoke(): StartDestination {
        val settings = sessionSettingsRepository.getSettings()
        val lastBoardId = settings.lastBoardId
        return when {
            settings.startOnHome -> StartDestination.Home

            lastBoardId != null && boardSummaryReader.getSummary(lastBoardId) != null ->
                StartDestination.Board(
                    boardId = lastBoardId,
                    pageId = settings.lastPageFor(lastBoardId),
                )

            boardSummaryReader.observeSummaries().first().isNotEmpty() -> StartDestination.Home

            else -> {
                val board = createBoard()
                StartDestination.Board(
                    boardId = board.id,
                    pageId = board.pages.first().id,
                )
            }
        }
    }
}
