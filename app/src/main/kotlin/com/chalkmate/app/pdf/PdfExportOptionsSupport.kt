package com.chalkmate.app.pdf

import com.chalkmate.core.domain.api.PdfExportOptions
import com.chalkmate.core.domain.api.PdfExportScope
import com.chalkmate.core.ink.api.PdfPageLayoutOptions
import com.chalkmate.core.model.BoardId

/** Maps domain [PdfExportOptions] to `core:ink`'s [PdfPageLayoutOptions] (`PDF4`, `S14-05`). */
internal fun toPdfPageLayoutOptions(options: PdfExportOptions): PdfPageLayoutOptions {
    val pageIds = if (options.scope == PdfExportScope.CURRENT_PAGE && options.currentPageId != null) {
        listOf(checkNotNull(options.currentPageId))
    } else {
        null
    }
    return PdfPageLayoutOptions(
        pageIds = pageIds,
        includeTitleHeader = options.includeTitleHeader,
        includePageNumbers = options.includePageNumbers,
    )
}

/** Builds a safe, hashed PDF filename containing no board title or raw board/page identifier. */
internal fun safePdfExportFileName(boardId: BoardId, options: PdfExportOptions): String {
    val pageId = options.currentPageId
    return if (options.scope == PdfExportScope.CURRENT_PAGE && pageId != null) {
        "notes_${safeExportHash("${boardId.value}:${pageId.value}")}.pdf"
    } else {
        safeExportFileName(boardId)
    }
}
