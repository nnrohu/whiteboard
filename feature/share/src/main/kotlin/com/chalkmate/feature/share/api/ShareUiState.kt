package com.chalkmate.feature.share.api

import androidx.compose.runtime.Immutable
import com.chalkmate.core.domain.api.ExportedPdf
import com.chalkmate.core.model.BoardId

/** Error classification rendered by [ShareScreen] (`S5-09`, `PDF3`). */
@Immutable
enum class ShareErrorKind {
    /** The board's op log could not be decoded; export is disabled and not retryable. */
    CORRUPT_BOARD,

    /** The requested board ID is absent, invalid, or has no exportable pages. */
    MISSING_BOARD,

    /** A transient failure (such as I/O or out-of-storage) interrupted loading or PDF export. */
    EXPORT_FAILED,
}

/** Immutable UI state exposed by [ShareViewModel] (`S5-09`). */
@Immutable
data class ShareUiState(
    val isLoading: Boolean = true,
    val boardId: BoardId? = null,
    val boardTitle: String? = null,
    val pageCount: Int = 0,
    val isExporting: Boolean = false,
    val errorKind: ShareErrorKind? = null,
    val pendingShare: ExportedPdf? = null,
) {
    /** `true` when the primary `"Export & share PDF"` button may trigger export. */
    val canExport: Boolean
        get() = !isLoading &&
            !isExporting &&
            boardId != null &&
            pageCount > 0 &&
            errorKind != ShareErrorKind.CORRUPT_BOARD &&
            errorKind != ShareErrorKind.MISSING_BOARD
}
