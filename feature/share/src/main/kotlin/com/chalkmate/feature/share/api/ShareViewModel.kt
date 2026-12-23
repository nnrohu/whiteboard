package com.chalkmate.feature.share.api

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.BoardTitleFormatter
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ExportBoardPdfUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.feature.share.internal.ShareViewModelDependencies
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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

/**
 * State holder for the offline Notes PDF share screen (`S5-09`, `PDF2`, `PDF3`).
 *
 * Loads board metadata via [BoardSummaryReader] without decoding full op logs, runs
 * [ExportBoardPdfUseCase] on [DispatcherProvider.io], and exposes one-shot [ShareUiState.pendingShare]
 * events for the navigation host to pass to Android's share sheet.
 */
@HiltViewModel
class ShareViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val boardSummaryReader: BoardSummaryReader,
    private val exportBoardPdf: ExportBoardPdfUseCase,
    private val boardTitleFormatter: BoardTitleFormatter,
    dispatchers: DispatcherProvider,
) : ViewModel(CoroutineScope(SupervisorJob() + dispatchers.main)) {

    @Inject
    internal constructor(
        savedStateHandle: SavedStateHandle,
        dependencies: ShareViewModelDependencies,
    ) : this(
        savedStateHandle = savedStateHandle,
        boardSummaryReader = dependencies.boardSummaryReader,
        exportBoardPdf = dependencies.exportBoardPdf,
        boardTitleFormatter = dependencies.boardTitleFormatter,
        dispatchers = dependencies.dispatchers,
    )

    private val ioDispatcher = dispatchers.io
    private val _uiState = MutableStateFlow(ShareUiState())

    /** Observable state for [ShareScreen]. */
    val uiState: StateFlow<ShareUiState> = _uiState.asStateFlow()

    init {
        loadBoardSummary()
    }

    /** Generates the offline PDF for the active board and emits [ShareUiState.pendingShare]. */
    @Suppress("TooGenericExceptionCaught")
    fun onExportClicked() {
        val state = _uiState.value
        val boardId = state.boardId ?: return
        if (!state.canExport) return

        _uiState.update { it.copy(isExporting = true, errorKind = null, pendingShare = null) }
        viewModelScope.launch {
            try {
                val exported = withContext(ioDispatcher) { exportBoardPdf(boardId) }
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        errorKind = null,
                        pendingShare = exported,
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isExporting = false) }
                throw e
            } catch (_: CorruptOpLogException) {
                _uiState.update { it.copy(isExporting = false, errorKind = ShareErrorKind.CORRUPT_BOARD) }
            } catch (_: IllegalArgumentException) {
                _uiState.update { it.copy(isExporting = false, errorKind = ShareErrorKind.MISSING_BOARD) }
            } catch (_: IOException) {
                _uiState.update { it.copy(isExporting = false, errorKind = ShareErrorKind.EXPORT_FAILED) }
            } catch (_: Exception) {
                _uiState.update { it.copy(isExporting = false, errorKind = ShareErrorKind.EXPORT_FAILED) }
            }
        }
    }

    /** Clears [ShareUiState.pendingShare] after the platform share sheet has been launched. */
    fun onShareHandled() {
        _uiState.update { it.copy(pendingShare = null) }
    }

    /** Retries the failed load or export action when [ShareUiState.errorKind] is retryable. */
    fun onRetryClicked() {
        val state = _uiState.value
        if (state.isLoading || state.isExporting) return
        if (state.errorKind != ShareErrorKind.EXPORT_FAILED) return
        if (state.boardTitle == null) {
            loadBoardSummary()
        } else {
            onExportClicked()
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
                            errorKind = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw e
            } catch (_: CorruptOpLogException) {
                _uiState.update { it.copy(isLoading = false, errorKind = ShareErrorKind.CORRUPT_BOARD) }
            } catch (_: IllegalArgumentException) {
                _uiState.update { it.copy(isLoading = false, errorKind = ShareErrorKind.MISSING_BOARD) }
            } catch (_: IOException) {
                _uiState.update { it.copy(isLoading = false, errorKind = ShareErrorKind.EXPORT_FAILED) }
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoading = false, errorKind = ShareErrorKind.EXPORT_FAILED) }
            }
        }
    }
}
