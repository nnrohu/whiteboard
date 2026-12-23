package com.chalkmate.app.pdf

import android.content.Context
import android.content.Intent
import com.chalkmate.app.R
import com.chalkmate.app.withExportImageProvider
import com.chalkmate.core.domain.api.BoardImageExporter
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ExportedImage
import com.chalkmate.core.domain.api.LocalImageAssetStore
import com.chalkmate.core.domain.api.MIME_TYPE_PNG
import com.chalkmate.core.ink.api.InkPngExporter
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File

/**
 * [BoardImageExporter] adapter delegating single-page light-paper PNG rendering to `core:ink`'s
 * [InkPngExporter] inside `cacheDir/exports/`, pruning stale exports, and returning a
 * least-privilege [androidx.core.content.FileProvider] `content://` URI (`PNG1`, `S6-10`).
 */
internal class AppBoardImageExporter(
    private val context: Context,
    private val boardReader: BoardReader,
    private val dispatchers: DispatcherProvider,
    private val assetStore: LocalImageAssetStore? = null,
) : BoardImageExporter {
    @Suppress("TooGenericExceptionCaught")
    override suspend fun exportPagePng(boardId: BoardId, pageId: PageId): Result<ExportedImage> =
        withContext(dispatchers.io) {
            try {
                val board = requireNotNull(boardReader.getBoard(boardId)) {
                    "Board ${boardId.value} does not exist"
                }
                val page = requireNotNull(board.pages.find { it.id == pageId }) {
                    "Page ${pageId.value} does not exist on board ${boardId.value}"
                }
                val exportsDir = File(context.cacheDir, EXPORTS_DIR_NAME)
                val fileName = safeImageExportFileName(board.id, page.id)
                val outputFile = File(exportsDir, fileName)
                pruneExports(exportsDir, keepFileName = fileName)

                val result = withExportImageProvider(assetStore, listOf(page)) { imageProvider ->
                    InkPngExporter.exportPageToPng(
                        page = page,
                        outputFile = outputFile,
                        palette = lightPaperInkPalette(),
                        imageProvider = imageProvider,
                    )
                }
                val contentUri = resolveValidatedShareUri(context, outputFile)
                Result.success(
                    ExportedImage(
                        uri = contentUri.toString(),
                        displayName = fileName,
                        mimeType = MIME_TYPE_PNG,
                        sizeBytes = result.sizeBytes,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}

/** Builds a validated `ACTION_SEND` `image/png` intent with read-only URI permission, or `null` if invalid. */
internal fun createShareImageIntent(context: Context, exportedImage: ExportedImage): Intent? {
    if (exportedImage.mimeType != MIME_TYPE_PNG) return null
    return createValidatedShareIntent(
        context = context,
        shareHandle = exportedImage.uri,
        displayName = exportedImage.displayName,
        mimeType = MIME_TYPE_PNG,
    )
}

/** Opens Android's share chooser with read-only URI permission for [exportedImage]. */
internal fun launchImageShareChooser(context: Context, exportedImage: ExportedImage): Boolean {
    val sendIntent = createShareImageIntent(context, exportedImage) ?: return false
    return startShareChooser(context, sendIntent, R.string.app_share_image_chooser_title)
}
