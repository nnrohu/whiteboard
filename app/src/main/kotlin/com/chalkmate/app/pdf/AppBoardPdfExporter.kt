package com.chalkmate.app.pdf

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.chalkmate.app.R
import com.chalkmate.app.withExportImageProvider
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.BoardPdfExporter
import com.chalkmate.core.domain.api.BoardPdfOptionsExporter
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ExportedPdf
import com.chalkmate.core.domain.api.LocalImageAssetStore
import com.chalkmate.core.domain.api.PdfExportOptions
import com.chalkmate.core.domain.api.PdfExportScope
import com.chalkmate.core.ink.api.InkPdfExporter
import com.chalkmate.core.ink.api.InkPlaceholderColors
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.ink.api.PdfPageLayoutOptions
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

internal const val EXPORTS_DIR_NAME: String = "exports"
private const val PDF_MIME_TYPE: String = "application/pdf"
private const val FILE_PROVIDER_AUTHORITY_SUFFIX: String = ".fileprovider"
private const val HASH_PREFIX_BYTES: Int = 8

/**
 * [BoardPdfExporter] adapter delegating offline rendering to `core:ink`'s [InkPdfExporter] on
 * light paper inside `cacheDir/exports/`, pruning stale exports, and returning a least-privilege
 * [FileProvider] `content://` URI (`PDF1`–`PDF3`, Q5, Q9).
 */
internal class AppBoardPdfExporter(
    private val context: Context,
    private val dispatchers: DispatcherProvider,
    private val assetStore: LocalImageAssetStore? = null,
) : BoardPdfOptionsExporter,
    BoardPdfExporter {
    override suspend fun export(board: Board): ExportedPdf = export(
        board = board,
        options = PdfExportOptions(
            scope = PdfExportScope.ALL_PAGES,
            includeTitleHeader = false,
            includePageNumbers = false,
        ),
    )

    override suspend fun export(board: Board, options: PdfExportOptions): ExportedPdf = withContext(dispatchers.io) {
        val exportsDir = File(context.cacheDir, EXPORTS_DIR_NAME)
        val fileName = safePdfExportFileName(board.id, options)
        val outputFile = File(exportsDir, fileName)
        pruneExports(exportsDir, keepFileName = fileName)

        val layoutOptions = toPdfPageLayoutOptions(options)
        val pagesForAssets = layoutOptions.pageIds?.toSet()?.let { ids -> board.pages.filter { it.id in ids } }
            ?: board.pages
        val result = withExportImageProvider(assetStore, pagesForAssets) { imageProvider ->
            InkPdfExporter.exportBoardToPdf(
                board = board,
                outputFile = outputFile,
                lightPalette = lightPaperInkPalette(),
                imageProvider = imageProvider,
                options = layoutOptions,
            )
        }
        val contentUri = resolveValidatedShareUri(context, outputFile)
        ExportedPdf(
            fileName = fileName,
            pageCount = result.pageCount,
            sizeBytes = result.sizeBytes,
            shareHandle = contentUri.toString(),
        )
    }
}

/** Builds a safe, hashed PDF filename containing no board title or raw board identifier. */
internal fun safeExportFileName(boardId: BoardId): String = "notes_${safeExportHash(boardId.value)}.pdf"

/** Builds a safe, hashed PNG filename containing no board title or raw board/page identifier. */
internal fun safeImageExportFileName(boardId: BoardId, pageId: PageId): String =
    "page_${safeExportHash("${boardId.value}:${pageId.value}")}.png"

internal fun safeExportHash(raw: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return digest.take(HASH_PREFIX_BYTES).joinToString(separator = "") { "%02x".format(it) }
}

/** Deletes stale files in [exportsDir] other than [keepFileName]. */
internal fun pruneExports(exportsDir: File, keepFileName: String? = null) {
    if (!exportsDir.isDirectory) return
    exportsDir.listFiles()?.forEach { child ->
        if (child.name != keepFileName) {
            if (child.isDirectory) child.deleteRecursively() else child.delete()
        }
    }
}

internal fun fileProviderAuthority(packageName: String): String = "$packageName$FILE_PROVIDER_AUTHORITY_SUFFIX"

internal fun isValidShareUri(scheme: String?, authority: String?, packageName: String): Boolean =
    scheme == "content" && authority == fileProviderAuthority(packageName)

internal fun resolveValidatedShareUri(context: Context, outputFile: File): Uri {
    val authority = fileProviderAuthority(context.packageName)
    val contentUri = FileProvider.getUriForFile(context, authority, outputFile)
    require(isValidShareUri(contentUri.scheme, contentUri.authority, context.packageName)) {
        "Unexpected share URI produced by FileProvider"
    }
    return contentUri
}

internal fun createValidatedShareIntent(
    context: Context,
    shareHandle: String,
    displayName: String,
    mimeType: String,
): Intent? {
    val uri = shareHandle.toUri()
    if (!isValidShareUri(uri.scheme, uri.authority, context.packageName)) return null
    return Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(displayName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

internal fun startShareChooser(context: Context, sendIntent: Intent, titleResId: Int): Boolean {
    val chooser = Intent.createChooser(sendIntent, context.getString(titleResId)).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        context.startActivity(chooser)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

internal fun lightPaperInkPalette(): InkSurfacePalette {
    val light = ChalkmateTheme.colors(darkTheme = false)
    return InkSurfacePalette(
        pageColor = light.board.page,
        isDarkTheme = false,
        strokeColors = light.strokeColors,
        patternLineColor = light.board.patternLine,
        patternDotColor = light.board.patternDot,
        placeholderColors = InkPlaceholderColors(
            surface = light.board.imagePlaceholderSurface,
            border = light.board.imagePlaceholderBorder,
            icon = light.board.imagePlaceholderIcon,
        ),
    )
}

/** Opens Android's share chooser with read-only URI permission for [exportedPdf]. */
internal fun launchPdfShareChooser(context: Context, exportedPdf: ExportedPdf): Boolean {
    val sendIntent = createValidatedShareIntent(
        context = context,
        shareHandle = exportedPdf.shareHandle,
        displayName = exportedPdf.fileName,
        mimeType = PDF_MIME_TYPE,
    ) ?: return false
    return startShareChooser(context, sendIntent, R.string.share_pdf_chooser_title)
}
