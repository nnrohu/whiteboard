package com.chalkmate.feature.share.internal

import com.chalkmate.core.domain.api.BoardPdfExporter
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.BoardTitleFormatter
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ExportBoardPdfUseCase
import com.chalkmate.core.domain.api.ExportedPdf
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.CanvasOp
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
    val exportBoardPdf: ExportBoardPdfUseCase,
    val boardTitleFormatter: BoardTitleFormatter,
    val dispatchers: DispatcherProvider,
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

    companion object {
        @Provides
        fun provideShareViewModelDependencies(
            boardReader: BoardReader,
            boardSummaryReader: BoardSummaryReader,
            optionalPdfExporter: Optional<BoardPdfExporter>,
            optionalDispatchers: Optional<DispatcherProvider>,
            optionalTitleFormatter: Optional<BoardTitleFormatter>,
        ): ShareViewModelDependencies {
            val dispatchers = optionalDispatchers.orElse(DefaultShareDispatchers)
            val titleFormatter = optionalTitleFormatter.orElseGet { DefaultShareBoardTitleFormatter() }
            val pdfExporter = optionalPdfExporter.orElse(UnboundBoardPdfExporter)
            return ShareViewModelDependencies(
                boardSummaryReader = boardSummaryReader,
                exportBoardPdf = ExportBoardPdfUseCase(boardReader, pdfExporter),
                boardTitleFormatter = titleFormatter,
                dispatchers = dispatchers,
            )
        }
    }
}

private object UnboundBoardPdfExporter : BoardPdfExporter {
    override suspend fun export(board: Board): ExportedPdf = error("BoardPdfExporter is not bound")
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
