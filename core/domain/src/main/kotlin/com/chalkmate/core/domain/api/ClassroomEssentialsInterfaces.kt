package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

/**
 * Pure-Kotlin metadata describing a rendered offline Notes PDF ready to pass to the platform share
 * sheet (`PDF2`, `classroom-essentials`). [shareHandle] is an opaque reference resolved by `app`.
 */
data class ExportedPdf(val fileName: String, val pageCount: Int, val sizeBytes: Long, val shareHandle: String) {
    init {
        require(fileName.isNotBlank()) { "fileName must not be blank" }
        require(pageCount > 0) { "pageCount must be > 0, got $pageCount" }
        require(sizeBytes > 0L) { "sizeBytes must be > 0, got $sizeBytes" }
        require(shareHandle.isNotBlank()) { "shareHandle must not be blank" }
    }
}

/** Exports every page of a [Board] as an offline multi-page PDF (`PDF1`, `PDF2`). */
fun interface BoardPdfExporter {
    /** Renders [board] to a PDF file and returns its [ExportedPdf] descriptor. */
    suspend fun export(board: Board): ExportedPdf
}

/**
 * Changes an existing page's background by appending one teacher-authored `set_page_background` op
 * (`canvas-ops` `1.3`, ADR 0011). Returns `null` without writing when already set.
 */
class SetPageBackgroundUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Appends `set_page_background` (`1.3`) on [pageId] of [boardId], returning `null` if the page
     * already uses [background].
     *
     * @throws IllegalArgumentException if [boardId] or [pageId] does not exist.
     * @throws CorruptOpLogException if the board's op log cannot be decoded.
     */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        background: PageBackground,
    ): CanvasOp.SetPageBackground? {
        val board = requireNotNull(boardReader.getBoard(boardId)) {
            "Board ${boardId.value} does not exist"
        }
        val page = requireNotNull(board.pages.find { it.id == pageId }) {
            "Page ${pageId.value} does not exist on board ${boardId.value}"
        }
        if (page.background == background) return null

        val op = CanvasOp.SetPageBackground(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId()),
            background = background,
            createdAt = clock.now(),
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_3,
        )
        opLogWriter.append(op)
        return op
    }
}

/** Loads a board from its op log and exports all pages as an offline Notes PDF (`PDF2`, `PDF3`). */
class ExportBoardPdfUseCase(private val boardReader: BoardReader, private val pdfExporter: BoardPdfExporter) {
    /**
     * Exports [boardId] via [pdfExporter].
     *
     * @throws IllegalArgumentException if [boardId] does not exist or has no pages.
     * @throws CorruptOpLogException if the board's op log cannot be decoded.
     */
    suspend operator fun invoke(boardId: BoardId): ExportedPdf {
        val board = requireNotNull(boardReader.getBoard(boardId)) {
            "Board ${boardId.value} does not exist"
        }
        require(board.pages.isNotEmpty()) { "Board ${boardId.value} has no pages to export" }
        return pdfExporter.export(board)
    }
}

/** Observes the persisted [ThemeMode] (`classroom-essentials`, Q6). */
class ObserveThemeModeUseCase(private val sessionSettingsRepository: SessionSettingsRepository) {
    operator fun invoke(): Flow<ThemeMode> =
        sessionSettingsRepository.observeSettings().map { it.themeMode }.distinctUntilChanged()
}

/** Persists the user's selected [ThemeMode] (`classroom-essentials`, Q6). */
class UpdateThemeModeUseCase(private val sessionSettingsRepository: SessionSettingsRepository) {
    suspend operator fun invoke(mode: ThemeMode) {
        sessionSettingsRepository.updateSettings { it.withThemeMode(mode) }
    }
}

/** Persists the user's default [PageBackground] for new pages and boards (`Q3`). */
class UpdateDefaultPageBackgroundUseCase(private val sessionSettingsRepository: SessionSettingsRepository) {
    suspend operator fun invoke(background: PageBackground) {
        sessionSettingsRepository.updateSettings { it.withDefaultPageBackground(background) }
    }
}

/** Persists whether drawing accepts stylus/mouse input only (`SO1`, `Q6`). */
class UpdateStylusOnlyUseCase(private val sessionSettingsRepository: SessionSettingsRepository) {
    suspend operator fun invoke(enabled: Boolean) {
        sessionSettingsRepository.updateSettings { it.withStylusOnly(enabled) }
    }
}
