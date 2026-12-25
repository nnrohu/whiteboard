package com.chalkmate.feature.share.api

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.BoardTitleFormatter
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ExportBoardBackupUseCase
import com.chalkmate.core.domain.api.ExportBoardPdfUseCase
import com.chalkmate.core.domain.api.ExportBoardPdfWithOptionsUseCase
import com.chalkmate.core.domain.api.ExportPageImageUseCase
import com.chalkmate.core.domain.api.PdfExportOptions
import com.chalkmate.core.domain.api.PdfExportScope
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.share.internal.ShareViewModelDependencies
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** Navigation / [SavedStateHandle] argument key specifying the board ID to export (`S5-09`). */
const val SHARE_BOARD_ID_ARG: String = "boardId"

/** Optional navigation / [SavedStateHandle] argument key preselecting a page for PNG export (`S6-09`, Q6). */
const val SHARE_PAGE_ID_ARG: String = "initialPageId"

/**
 * State holder for the offline Notes PDF and single-page PNG share screen (`S5-09`, `S6-09`,
 * `PDF2`, `PDF3`, `PNG2`).
 *
 * Loads board metadata via [BoardSummaryReader] without decoding full op logs on startup, loads
 * page metadata lazily via [BoardReader] when [ShareFormat.PNG] is chosen, runs exports on
 * [DispatcherProvider.io], and exposes one-shot share events for the navigation host.
 */
@HiltViewModel
@Suppress("LongParameterList", "TooManyFunctions")
class ShareViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val boardSummaryReader: BoardSummaryReader,
    private val boardReader: BoardReader,
    private val exportBoardPdf: ExportBoardPdfUseCase,
    private val exportPageImage: ExportPageImageUseCase,
    private val boardTitleFormatter: BoardTitleFormatter,
    dispatchers: DispatcherProvider,
    private val exportBoardBackup: ExportBoardBackupUseCase? = null,
    private val exportBoardPdfWithOptions: ExportBoardPdfWithOptionsUseCase? = null,
) : ViewModel(CoroutineScope(SupervisorJob() + dispatchers.main)) {

    @Inject
    internal constructor(
        savedStateHandle: SavedStateHandle,
        dependencies: ShareViewModelDependencies,
    ) : this(
        savedStateHandle = savedStateHandle,
        boardSummaryReader = dependencies.boardSummaryReader,
        boardReader = dependencies.boardReader,
        exportBoardPdf = dependencies.exportBoardPdf,
        exportPageImage = dependencies.exportPageImage,
        boardTitleFormatter = dependencies.boardTitleFormatter,
        dispatchers = dependencies.dispatchers,
        exportBoardBackup = dependencies.exportBoardBackup,
        exportBoardPdfWithOptions = dependencies.exportBoardPdfWithOptions,
    )

    private val ioDispatcher = dispatchers.io
    private val initialPageId: PageId? = savedStateHandle.get<String>(SHARE_PAGE_ID_ARG)
        ?.takeIf(PageId::isValid)
        ?.let(::PageId)
    private val _uiState = MutableStateFlow(ShareUiState())
    private var loadPagesJob: Job? = null

    /** Observable state for [ShareScreen]. */
    val uiState: StateFlow<ShareUiState> = _uiState.asStateFlow()

    init {
        loadBoardSummary()
    }

    /** Switches between [ShareFormat.PDF], [ShareFormat.PNG], and [ShareFormat.BACKUP]. */
    fun onFormatSelected(format: ShareFormat) {
        val state = _uiState.value
        if (state.isLoading || state.isExporting || state.format == format) return

        val clearedError = if (state.errorKind == ShareErrorKind.EXPORT_FAILED) null else state.errorKind
        if (format != ShareFormat.PNG) {
            loadPagesJob?.cancel()
            loadPagesJob = null
            _uiState.update { it.copy(format = format, isLoadingPages = false, errorKind = clearedError) }
        } else {
            _uiState.update { it.copy(format = format, errorKind = clearedError) }
            val canLoadPages = state.pages.isEmpty() &&
                clearedError != ShareErrorKind.CORRUPT_BOARD &&
                clearedError != ShareErrorKind.MISSING_BOARD
            if (canLoadPages) {
                loadPages()
            }
        }
    }

    /** Selects the previous page in [ShareUiState.pages] when available. */
    fun onPreviousPage() {
        val state = _uiState.value
        val index = state.pages.indexOfFirst { it.pageId == state.selectedPageId }
        if (state.canSelectPreviousPage && index > 0) {
            _uiState.update { it.withSelectedPage(state.pages[index - 1].pageId) }
        }
    }

    /** Selects the next page in [ShareUiState.pages] when available. */
    fun onNextPage() {
        val state = _uiState.value
        val index = state.pages.indexOfFirst { it.pageId == state.selectedPageId }
        if (state.canSelectNextPage && index in 0 until state.pages.lastIndex) {
            _uiState.update { it.withSelectedPage(state.pages[index + 1].pageId) }
        }
    }

    /** Selects [pageId] when present in [ShareUiState.pages]. */
    fun onSelectPage(pageId: PageId) {
        val state = _uiState.value
        val editable = !state.isLoading && !state.isLoadingPages && !state.isExporting
        if (editable && state.pages.any { it.pageId == pageId }) {
            _uiState.update { it.withSelectedPage(pageId) }
        }
    }

    /** Generates a PDF or single-page PNG for the active [ShareUiState.format]. */
    fun onExportClicked() {
        val state = _uiState.value
        val boardId = state.boardId
        if (boardId != null && state.canExport) {
            runExport(state, boardId)
        }
    }

    /** Updates the PDF export page scope (`ALL_PAGES` vs `CURRENT_PAGE`, `PDF4`). */
    fun onPdfScopeSelected(scope: PdfExportScope) {
        val state = _uiState.value
        if (state.isLoading || state.isExporting) return
        if (scope == PdfExportScope.CURRENT_PAGE && !state.canSelectCurrentPagePdf) return
        _uiState.update { it.copy(pdfScope = scope) }
    }

    /** Toggles whether the board title header renders on Notes PDF pages (`PDF4`). */
    fun onPdfIncludeTitleHeaderChanged(enabled: Boolean) {
        if (!_uiState.value.isExporting) _uiState.update { it.copy(pdfIncludeTitleHeader = enabled) }
    }

    /** Toggles whether page numbers render in the Notes PDF footer (`PDF4`). */
    fun onPdfIncludePageNumbersChanged(enabled: Boolean) {
        if (!_uiState.value.isExporting) _uiState.update { it.copy(pdfIncludePageNumbers = enabled) }
    }

    /** Clears [ShareUiState.pendingShare] after the platform PDF share sheet has been launched. */
    fun onShareHandled() {
        _uiState.update { it.copy(pendingShare = null) }
    }

    /** Clears [ShareUiState.pendingShareImage] after the platform PNG share sheet has been launched. */
    fun onShareImageHandled() {
        _uiState.update { it.copy(pendingShareImage = null) }
    }

    /** Clears [ShareUiState.pendingShareBackup] after the backup share sheet has been launched. */
    fun onShareBackupHandled() {
        _uiState.update { it.copy(pendingShareBackup = null) }
    }

    /** Retries the failed load or export action when [ShareUiState.errorKind] is retryable. */
    fun onRetryClicked() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingPages || state.isExporting) return
        if (state.errorKind != ShareErrorKind.EXPORT_FAILED) return
        when {
            state.boardTitle == null -> loadBoardSummary()
            state.format == ShareFormat.PNG && state.pages.isEmpty() -> loadPages()
            else -> onExportClicked()
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun runExport(state: ShareUiState, boardId: BoardId) {
        val pageId = state.selectedPage?.pageId
        if (state.format == ShareFormat.PNG && pageId == null) return

        _uiState.update {
            it.copy(
                isExporting = true,
                errorKind = null,
                pendingShare = null,
                pendingShareImage = null,
                pendingShareBackup = null,
            )
        }
        viewModelScope.launch {
            try {
                executeExportForFormat(state.format, boardId, pageId)
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isExporting = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isExporting = false, errorKind = mapShareErrorKind(e)) }
            }
        }
    }

    private suspend fun executeExportForFormat(format: ShareFormat, boardId: BoardId, pageId: PageId?) {
        when (format) {
            ShareFormat.PDF -> {
                val snapshot = _uiState.value
                val exported = withContext(ioDispatcher) {
                    val optionsExporter = exportBoardPdfWithOptions
                    if (optionsExporter != null) {
                        val resolvedScope = if (
                            snapshot.pdfScope == PdfExportScope.CURRENT_PAGE && snapshot.canSelectCurrentPagePdf
                        ) {
                            PdfExportScope.CURRENT_PAGE
                        } else {
                            PdfExportScope.ALL_PAGES
                        }
                        optionsExporter(
                            boardId = boardId,
                            options = PdfExportOptions(
                                scope = resolvedScope,
                                includeTitleHeader = snapshot.pdfIncludeTitleHeader,
                                includePageNumbers = snapshot.pdfIncludePageNumbers,
                                currentPageId = if (resolvedScope == PdfExportScope.CURRENT_PAGE) {
                                    initialPageId
                                } else {
                                    null
                                },
                            ),
                        )
                    } else {
                        exportBoardPdf(boardId)
                    }
                }
                _uiState.update { it.copy(isExporting = false, errorKind = null, pendingShare = exported) }
            }

            ShareFormat.PNG -> {
                val result = withContext(ioDispatcher) { exportPageImage(boardId, checkNotNull(pageId)) }
                applyResultExport(result) { exported -> copy(pendingShareImage = exported) }
            }

            ShareFormat.BACKUP -> {
                val exporter = checkNotNull(exportBoardBackup) { "ExportBoardBackupUseCase is not configured" }
                val result = withContext(ioDispatcher) { exporter(boardId) }
                applyResultExport(result) { exported -> copy(pendingShareBackup = exported) }
            }
        }
    }

    private fun <T> applyResultExport(result: Result<T>, attach: ShareUiState.(T) -> ShareUiState) {
        result
            .onSuccess { exported ->
                _uiState.update { it.copy(isExporting = false, errorKind = null).attach(exported) }
            }
            .onFailure { error ->
                if (error is CancellationException) {
                    _uiState.update { it.copy(isExporting = false) }
                    throw error
                }
                _uiState.update { it.copy(isExporting = false, errorKind = mapShareErrorKind(error)) }
            }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun loadPages() {
        val boardId = _uiState.value.boardId ?: return
        loadPagesJob?.cancel()
        _uiState.update { it.copy(isLoadingPages = true, errorKind = null) }
        loadPagesJob = viewModelScope.launch {
            try {
                val board = withContext(ioDispatcher) { boardReader.getBoard(boardId) }
                if (board == null || board.pages.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoadingPages = false,
                            pages = emptyList(),
                            selectedPageId = null,
                            errorKind = ShareErrorKind.MISSING_BOARD,
                        )
                    }
                } else {
                    val options = board.pages.mapIndexed { index, page ->
                        SharePageOption(
                            pageId = page.id,
                            pageNumber = index + 1,
                            title = page.title?.takeIf(String::isNotBlank),
                            background = page.background,
                        )
                    }
                    _uiState.update { current ->
                        val preferred = current.selectedPageId ?: initialPageId
                        val selected = options.firstOrNull { it.pageId == preferred }?.pageId
                            ?: options.first().pageId
                        current.copy(
                            isLoadingPages = false,
                            pages = options,
                            pageCount = options.size,
                            selectedPageId = selected,
                            errorKind = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isLoadingPages = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingPages = false, errorKind = mapShareErrorKind(e)) }
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun loadBoardSummary() {
        val boardId = savedStateHandle.get<String>(SHARE_BOARD_ID_ARG)
            ?.takeIf(BoardId::isValid)
            ?.let(::BoardId)
        if (boardId == null) {
            _uiState.value = ShareUiState(
                isLoading = false,
                errorKind = ShareErrorKind.MISSING_BOARD,
            )
            return
        }

        _uiState.update { it.copy(isLoading = true, boardId = boardId, errorKind = null) }
        viewModelScope.launch {
            try {
                val summary = withContext(ioDispatcher) { boardSummaryReader.getSummary(boardId) }
                if (summary == null || summary.pageCount <= 0) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            boardId = boardId,
                            boardTitle = null,
                            pageCount = 0,
                            errorKind = ShareErrorKind.MISSING_BOARD,
                        )
                    }
                } else {
                    val title = summary.title?.takeIf { it.isNotBlank() }
                        ?: boardTitleFormatter.formatDefaultTitle(summary.createdAt)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            boardId = boardId,
                            boardTitle = title,
                            pageCount = summary.pageCount,
                            canSelectCurrentPagePdf = initialPageId != null,
                            errorKind = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorKind = mapShareErrorKind(e)) }
            }
        }
    }
}

private fun ShareUiState.withSelectedPage(pageId: PageId): ShareUiState {
    val nextError = if (errorKind == ShareErrorKind.EXPORT_FAILED) null else errorKind
    return copy(selectedPageId = pageId, errorKind = nextError)
}

private fun mapShareErrorKind(error: Throwable): ShareErrorKind = when (error) {
    is CorruptOpLogException -> ShareErrorKind.CORRUPT_BOARD
    is IllegalArgumentException -> ShareErrorKind.MISSING_BOARD
    is IOException -> ShareErrorKind.EXPORT_FAILED
    else -> ShareErrorKind.EXPORT_FAILED
}
