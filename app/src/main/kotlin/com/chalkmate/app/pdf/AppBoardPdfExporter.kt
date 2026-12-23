package com.chalkmate.app.pdf

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.chalkmate.app.R
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.BoardPdfExporter
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ExportedPdf
import com.chalkmate.core.ink.api.InkPdfExporter
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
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
internal class AppBoardPdfExporter(private val context: Context, private val dispatchers: DispatcherProvider) :
    BoardPdfExporter {
    override suspend fun export(board: Board): ExportedPdf = withContext(dispatchers.io) {
        val exportsDir = File(context.cacheDir, EXPORTS_DIR_NAME)
        val fileName = safeExportFileName(board.id)
        val outputFile = File(exportsDir, fileName)
        pruneExports(exportsDir, keepFileName = fileName)

        val result = InkPdfExporter.exportBoardToPdf(
            board = board,
            outputFile = outputFile,
            lightPalette = lightPaperInkPalette(),
        )
        val authority = fileProviderAuthority(context.packageName)
        val contentUri = FileProvider.getUriForFile(context, authority, outputFile)
        require(isValidShareUri(contentUri.scheme, contentUri.authority, context.packageName)) {
            "Unexpected share URI produced by FileProvider"
        }
        ExportedPdf(
            fileName = fileName,
            pageCount = result.pageCount,
            sizeBytes = result.sizeBytes,
            shareHandle = contentUri.toString(),
        )
    }
}

/** Builds a safe, hashed PDF filename containing no board title or raw board identifier. */
internal fun safeExportFileName(boardId: BoardId): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(boardId.value.toByteArray(Charsets.UTF_8))
    val hex = digest.take(HASH_PREFIX_BYTES).joinToString(separator = "") { "%02x".format(it) }
    return "notes_$hex.pdf"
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

internal fun lightPaperInkPalette(): InkSurfacePalette {
    val light = ChalkmateTheme.colors(darkTheme = false)
    return InkSurfacePalette(
        pageColor = light.board.page,
        isDarkTheme = false,
        strokeColors = light.strokeColors,
        patternLineColor = light.board.patternLine,
        patternDotColor = light.board.patternDot,
    )
}

/** Opens Android's share chooser with read-only URI permission for [exportedPdf]. */
internal fun launchPdfShareChooser(context: Context, exportedPdf: ExportedPdf): Boolean {
    val uri = exportedPdf.shareHandle.toUri()
    if (!isValidShareUri(uri.scheme, uri.authority, context.packageName)) return false
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = PDF_MIME_TYPE
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(exportedPdf.fileName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(sendIntent, context.getString(R.string.share_pdf_chooser_title)).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        context.startActivity(chooser)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
