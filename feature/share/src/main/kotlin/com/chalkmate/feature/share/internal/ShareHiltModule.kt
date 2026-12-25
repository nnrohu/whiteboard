package com.chalkmate.feature.share.internal

import com.chalkmate.core.domain.api.BoardBackupExporter
import com.chalkmate.core.domain.api.BoardImageExporter
import com.chalkmate.core.domain.api.BoardPdfExporter
import com.chalkmate.core.domain.api.BoardPdfOptionsExporter
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.BoardTitleFormatter
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ExportBoardBackupUseCase
import com.chalkmate.core.domain.api.ExportBoardPdfUseCase
import com.chalkmate.core.domain.api.ExportBoardPdfWithOptionsUseCase
import com.chalkmate.core.domain.api.ExportPageImageUseCase
import com.chalkmate.core.domain.api.ExportedBackup
import com.chalkmate.core.domain.api.ExportedImage
import com.chalkmate.core.domain.api.ExportedPdf
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageId
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.Optional
import kotlin.time.Instant
import java.time.Instant as JavaInstant

/** Bundles domain interfaces and use cases for [com.chalkmate.feature.share.api.ShareViewModel]. */
internal class ShareViewModelDependencies(
    val boardSummaryReader: BoardSummaryReader,
    val boardReader: BoardReader,
    val exportBoardPdf: ExportBoardPdfUseCase,
    val exportPageImage: ExportPageImageUseCase,
    val boardTitleFormatter: BoardTitleFormatter,
    val dispatchers: DispatcherProvider,
    val exportBoardBackup: ExportBoardBackupUseCase? = null,
    val exportBoardPdfWithOptions: ExportBoardPdfWithOptionsUseCase? = null,
)

@Module
@InstallIn(ViewModelComponent::class)
internal abstract class ShareHiltModule {
    @BindsOptionalOf
    abstract fun bindOptionalDispatcherProvider(): DispatcherProvider

    @BindsOptionalOf
    abstract fun bindOptionalBoardTitleFormatter(): BoardTitleFormatter

    @BindsOptionalOf
    abstract fun bindOptionalBoardPdfExporter(): BoardPdfExporter

    @BindsOptionalOf
    abstract fun bindOptionalBoardPdfOptionsExporter(): BoardPdfOptionsExporter

    @BindsOptionalOf
    abstract fun bindOptionalBoardImageExporter(): BoardImageExporter

    @BindsOptionalOf
    abstract fun bindOptionalBoardBackupExporter(): BoardBackupExporter

    companion object {
        @Suppress("LongParameterList")
        @Provides
        fun provideShareViewModelDependencies(
            boardReader: BoardReader,
            boardSummaryReader: BoardSummaryReader,
            optionalPdfExporter: Optional<BoardPdfExporter>,
            optionalPdfOptionsExporter: Optional<BoardPdfOptionsExporter>,
            optionalImageExporter: Optional<BoardImageExporter>,
            optionalBackupExporter: Optional<BoardBackupExporter>,
            optionalDispatchers: Optional<DispatcherProvider>,
            optionalTitleFormatter: Optional<BoardTitleFormatter>,
        ): ShareViewModelDependencies {
            val dispatchers = optionalDispatchers.orElse(DefaultShareDispatchers)
            val titleFormatter = optionalTitleFormatter.orElseGet { DefaultShareBoardTitleFormatter() }
            val pdfExporter = optionalPdfExporter.orElse(UnboundBoardPdfExporter)
            val imageExporter = optionalImageExporter.orElse(UnboundBoardImageExporter)
            val backupExporter = optionalBackupExporter.orElse(UnboundBoardBackupExporter)
            val pdfWithOptions = optionalPdfOptionsExporter.orElse(null)?.let {
                ExportBoardPdfWithOptionsUseCase(boardReader, it)
            }
            return ShareViewModelDependencies(
                boardSummaryReader = boardSummaryReader,
                boardReader = boardReader,
                exportBoardPdf = ExportBoardPdfUseCase(boardReader, pdfExporter),
                exportPageImage = ExportPageImageUseCase(boardReader, imageExporter),
                boardTitleFormatter = titleFormatter,
                dispatchers = dispatchers,
                exportBoardBackup = ExportBoardBackupUseCase(boardReader, backupExporter),
                exportBoardPdfWithOptions = pdfWithOptions,
            )
        }
    }
}

private object UnboundBoardPdfExporter : BoardPdfExporter {
    override suspend fun export(board: Board): ExportedPdf = error("BoardPdfExporter is not bound")
}

private object UnboundBoardImageExporter : BoardImageExporter {
    override suspend fun exportPagePng(boardId: BoardId, pageId: PageId): Result<ExportedImage> =
        Result.failure(IllegalStateException("BoardImageExporter is not bound"))
}

private object UnboundBoardBackupExporter : BoardBackupExporter {
    override suspend fun exportBackup(boardId: BoardId): Result<ExportedBackup> =
        Result.failure(IllegalStateException("BoardBackupExporter is not bound"))
}

private object DefaultShareDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}

private class DefaultShareBoardTitleFormatter(
    private val localeProvider: () -> Locale = Locale::getDefault,
    private val zoneIdProvider: () -> ZoneId = ZoneId::systemDefault,
) : BoardTitleFormatter {
    override fun formatDefaultTitle(createdAt: Instant): String {
        val zoned = JavaInstant.ofEpochMilli(createdAt.toEpochMilliseconds()).atZone(zoneIdProvider())
        val formatted = DateTimeFormatter.ofPattern("d MMM, HH:mm", localeProvider()).format(zoned).trim()
        return if (formatted.codePointCount(0, formatted.length) <= CanvasOp.BOARD_TITLE_MAX_CODE_POINTS) {
            formatted
        } else {
            formatted.substring(0, formatted.offsetByCodePoints(0, CanvasOp.BOARD_TITLE_MAX_CODE_POINTS))
        }
    }
}
