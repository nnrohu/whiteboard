package com.chalkmate.app.pdf

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.chalkmate.app.R
import com.chalkmate.core.data.api.BoardBackupArchive
import com.chalkmate.core.domain.api.BACKUP_FILE_EXTENSION
import com.chalkmate.core.domain.api.BoardBackupExporter
import com.chalkmate.core.domain.api.BoardBackupImporter
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ExportedBackup
import com.chalkmate.core.domain.api.ImportedBoardResult
import com.chalkmate.core.domain.api.MIME_TYPE_CHALKMATE_BACKUP
import com.chalkmate.core.model.BoardId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * [BoardBackupExporter] adapter writing `.chalkmate` archives into `cacheDir/exports/` with a
 * SHA-256 filename, pruning stale exports, and returning a least-privilege
 * [androidx.core.content.FileProvider] `content://` URI (`BK1`, `S1`, `S8-10`).
 */
internal class AppBoardBackupExporter(
    private val context: Context,
    private val backupArchive: BoardBackupArchive,
    private val dispatchers: DispatcherProvider,
) : BoardBackupExporter {
    @Suppress("TooGenericExceptionCaught")
    override suspend fun exportBackup(boardId: BoardId): Result<ExportedBackup> = withContext(dispatchers.io) {
        val exportsDir = File(context.cacheDir, EXPORTS_DIR_NAME)
        val fileName = safeBackupExportFileName(boardId)
        val outputFile = File(exportsDir, fileName)
        try {
            pruneExports(exportsDir, keepFileName = fileName)
            val sizeBytes = backupArchive.exportToFile(boardId, outputFile).getOrThrow()
            val contentUri = resolveValidatedShareUri(context, outputFile)
            Result.success(
                ExportedBackup(
                    uri = contentUri.toString(),
                    displayName = fileName,
                    mimeType = MIME_TYPE_CHALKMATE_BACKUP,
                    sizeBytes = sizeBytes,
                ),
            )
        } catch (e: CancellationException) {
            outputFile.delete()
            throw e
        } catch (e: Exception) {
            outputFile.delete()
            Result.failure(e)
        }
    }
}

/**
 * [BoardBackupImporter] adapter reading transient Storage Access Framework (`OpenDocument`)
 * `content://` streams without requesting storage permissions or persisting URI grants (`BK2`,
 * `S1`, `S8-10`).
 */
internal class AppBoardBackupImporter(
    private val context: Context,
    private val backupArchive: BoardBackupArchive,
    private val dispatchers: DispatcherProvider,
) : BoardBackupImporter {
    @Suppress("TooGenericExceptionCaught")
    override suspend fun importBackup(uri: String): Result<ImportedBoardResult> = withContext(dispatchers.io) {
        try {
            val parsed = uri.toUri()
            require(isAllowedBackupImportUri(parsed.scheme, parsed.authority)) {
                "Unsupported backup URI scheme"
            }
            val stream = context.contentResolver.openInputStream(parsed)
                ?: throw IOException("Unable to open selected backup document")
            stream.use { input ->
                backupArchive.importFromStream(input)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

/** Builds a safe, hashed `.chalkmate` filename containing no board title or raw board ID. */
internal fun safeBackupExportFileName(boardId: BoardId): String =
    "board_${safeExportHash(boardId.value)}$BACKUP_FILE_EXTENSION"

/** Allows only `content://` URIs carrying a non-blank provider authority for SAF imports. */
internal fun isAllowedBackupImportUri(scheme: String?, authority: String?): Boolean =
    scheme == ContentResolver.SCHEME_CONTENT && !authority.isNullOrBlank()

/** Builds a validated `ACTION_SEND` `application/zip` intent with read-only URI permission. */
internal fun createShareBackupIntent(context: Context, exportedBackup: ExportedBackup): Intent? {
    if (exportedBackup.mimeType != MIME_TYPE_CHALKMATE_BACKUP) return null
    return createValidatedShareIntent(
        context = context,
        shareHandle = exportedBackup.uri,
        displayName = exportedBackup.displayName,
        mimeType = MIME_TYPE_CHALKMATE_BACKUP,
    )
}

/** Opens Android's share chooser with read-only URI permission for [exportedBackup]. */
internal fun launchBackupShareChooser(context: Context, exportedBackup: ExportedBackup): Boolean {
    val sendIntent = createShareBackupIntent(context, exportedBackup) ?: return false
    return startShareChooser(context, sendIntent, R.string.app_share_backup_chooser_title)
}
