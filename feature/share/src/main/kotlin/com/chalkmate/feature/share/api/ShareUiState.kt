package com.chalkmate.feature.share.api

import androidx.compose.runtime.Immutable
import com.chalkmate.core.domain.api.ExportedBackup
import com.chalkmate.core.domain.api.ExportedImage
import com.chalkmate.core.domain.api.ExportedPdf
import com.chalkmate.core.domain.api.PdfExportScope
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId

/** Export output formats selectable on [ShareScreen] (`S6-09`, `PNG2`, `S8-09`, `BK1`). */
@Immutable
enum class ShareFormat {
    /** Multi-page A4 landscape Notes PDF (default). */
    PDF,

    /** Single `1600 x 900` light-paper PNG image. */
    PNG,

    /** Full offline `.chalkmate` ZIP backup archive containing history and image assets. */
    BACKUP,
}

/** Lightweight page metadata rendered in the PNG page picker (`S6-09`, `PNG2`). */
@Immutable
data class SharePageOption(val pageId: PageId, val pageNumber: Int, val title: String?, val background: PageBackground)

/** Error classification rendered by [ShareScreen] (`S5-09`, `PDF3`, `S6-09`, `PNG2`). */
@Immutable
enum class ShareErrorKind {
    /** The board's op log could not be decoded; export is disabled and not retryable. */
    CORRUPT_BOARD,

    /** The requested board ID is absent, invalid, or has no exportable pages. */
    MISSING_BOARD,

    /** A transient failure (such as I/O or out-of-storage) interrupted loading or export. */
    EXPORT_FAILED,
}

/** Immutable UI state exposed by [ShareViewModel] (`S5-09`, `S6-09`). */
@Immutable
data class ShareUiState(
    val isLoading: Boolean = true,
    val isLoadingPages: Boolean = false,
    val boardId: BoardId? = null,
    val boardTitle: String? = null,
    val pageCount: Int = 0,
    val format: ShareFormat = ShareFormat.PDF,
    val pages: List<SharePageOption> = emptyList(),
    val selectedPageId: PageId? = null,
    val isExporting: Boolean = false,
    val pdfScope: PdfExportScope = PdfExportScope.ALL_PAGES,
    val pdfIncludeTitleHeader: Boolean = true,
    val pdfIncludePageNumbers: Boolean = true,
    val canSelectCurrentPagePdf: Boolean = false,
    val errorKind: ShareErrorKind? = null,
    val pendingShare: ExportedPdf? = null,
    val pendingShareImage: ExportedImage? = null,
    val pendingShareBackup: ExportedBackup? = null,
) {
    /** Number of pages that will be written under the active PDF scope (`PDF4`). */
    val effectivePdfPageCount: Int
        get() = if (pdfScope == PdfExportScope.CURRENT_PAGE && canSelectCurrentPagePdf) 1 else pageCount

    /** Currently selected page option when [pages] contains [selectedPageId]. */
    val selectedPage: SharePageOption?
        get() = pages.firstOrNull { it.pageId == selectedPageId }

    /** 1-based page number of [selectedPage], or `0` when no page is selected. */
    val selectedPageNumber: Int
        get() = selectedPage?.pageNumber ?: 0

    private val selectedPageIndex: Int
        get() = pages.indexOfFirst { it.pageId == selectedPageId }

    /** `true` when the PNG page picker can step to a previous page. */
    val canSelectPreviousPage: Boolean
        get() = !isLoading && !isLoadingPages && !isExporting && selectedPageIndex > 0

    /** `true` when the PNG page picker can step to a next page. */
    val canSelectNextPage: Boolean
        get() = !isLoading && !isLoadingPages && !isExporting && selectedPageIndex in 0 until pages.lastIndex

    /** `true` when the primary export button may trigger export for the selected [format]. */
    val canExport: Boolean
        get() = !isLoading &&
            !isExporting &&
            boardId != null &&
            pageCount > 0 &&
            errorKind != ShareErrorKind.CORRUPT_BOARD &&
            errorKind != ShareErrorKind.MISSING_BOARD &&
            (format != ShareFormat.PNG || (!isLoadingPages && selectedPage != null))
}
