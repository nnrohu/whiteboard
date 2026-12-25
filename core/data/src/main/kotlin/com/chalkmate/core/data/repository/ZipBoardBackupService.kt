package com.chalkmate.core.data.repository

import com.chalkmate.core.data.api.BoardBackupArchive
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.ImportedBoardResult
import com.chalkmate.core.domain.api.LocalImageAssetStore
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.tagsFor
import com.chalkmate.core.domain.api.withBoardTags
import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Hardened JDK `java.util.zip` implementation of [BoardBackupArchive] (`BK1`, `BK2`, `S1`).
 */
internal class ZipBoardBackupService(
    private val opLogReader: OpLogReader,
    private val opLogWriter: OpLogWriter,
    private val assetStore: LocalImageAssetStore,
    private val idGenerator: IdGenerator,
    private val dispatchers: DispatcherProvider,
    private val limits: BackupLimits = BackupLimits(),
    private val sessionSettingsRepository: SessionSettingsRepository? = null,
) : BoardBackupArchive {
    override suspend fun exportToFile(boardId: BoardId, outputFile: File): Result<Long> = withContext(dispatchers.io) {
        try {
            val ops = opLogReader.getOps(boardId)
            require(ops.isNotEmpty()) { "Board ${boardId.value} does not exist" }
            val board = UndoRedoHistory.rebuild(boardId, ops).board
            require(board.pages.isNotEmpty()) { "Board ${boardId.value} has no pages to export" }
            val tags = sessionSettingsRepository?.getSettings()?.tagsFor(boardId).orEmpty()
            val sizeBytes = writeArchiveAtomically(outputFile, ops, collectBackupAssetIds(ops), tags)
            Result.success(sizeBytes)
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: IOException) {
            Result.failure(e)
        } catch (e: SecurityException) {
            Result.failure(e)
        }
    }

    override suspend fun importFromStream(inputStream: InputStream): Result<ImportedBoardResult> =
        withContext(dispatchers.io) {
            try {
                val parsed = readAndValidateArchive(inputStream)
                val result = commitImportedBoard(parsed)
                Result.success(result)
            } catch (e: IllegalArgumentException) {
                Result.failure(e)
            } catch (e: IOException) {
                Result.failure(e)
            } catch (e: SecurityException) {
                Result.failure(e)
            }
        }

    private suspend fun writeArchiveAtomically(
        outputFile: File,
        ops: List<CanvasOp>,
        assetIds: Set<AssetId>,
        tags: Set<String>,
    ): Long {
        ensureParentDirectory(outputFile)
        val tempFile = File(outputFile.parentFile ?: outputFile.absoluteFile.parentFile, "${outputFile.name}.tmp")
        try {
            FileOutputStream(tempFile).use { fileOut ->
                ZipOutputStream(BufferedOutputStream(fileOut)).use { zip ->
                    zip.writeTextEntry(BACKUP_MANIFEST_ENTRY, encodeBackupManifest(tags))
                    zip.writeTextEntry(
                        BACKUP_OPS_ENTRY,
                        ops.joinToString(separator = "\n", transform = CanvasOpJson::encodeOp),
                    )
                    for (assetId in assetIds) {
                        val pngBytes = assetStore.getPngBytes(assetId) ?: continue
                        zip.writeBinaryEntry("$BACKUP_ASSETS_PREFIX${assetId.value}$BACKUP_PNG_EXTENSION", pngBytes)
                    }
                    zip.finish()
                    zip.flush()
                    fileOut.flush()
                    fileOut.fd.sync()
                }
            }
            replaceFileAtomically(tempFile, outputFile)
            return outputFile.length()
        } catch (e: IOException) {
            tempFile.delete()
            throw e
        }
    }

    private fun readAndValidateArchive(inputStream: InputStream): ParsedBackup {
        var manifestBytes: ByteArray? = null
        var opsBytes: ByteArray? = null
        val assets = linkedMapOf<AssetId, ByteArray>()
        val seenEntries = hashSetOf<String>()
        var totalBytes = 0L

        ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(seenEntries.size < limits.maxEntries) {
                    "Backup exceeds maximum of ${limits.maxEntries} entries"
                }
                val name = entry.name
                require(!entry.isDirectory && !isUnsafeZipEntryName(name)) { "Unsafe backup entry name: $name" }
                require(seenEntries.add(name)) { "Duplicate backup entry: $name" }

                val remaining = limits.maxTotalUncompressedBytes - totalBytes
                when {
                    name == BACKUP_MANIFEST_ENTRY -> {
                        val bytes = readBoundedEntry(zip, limits.maxManifestBytes.toLong(), remaining, name)
                        manifestBytes = bytes
                        totalBytes += bytes.size
                    }

                    name == BACKUP_OPS_ENTRY -> {
                        val bytes = readBoundedEntry(zip, limits.maxTotalUncompressedBytes, remaining, name)
                        opsBytes = bytes
                        totalBytes += bytes.size
                    }

                    else -> {
                        val assetId = requireNotNull(parseBackupAssetIdOrNull(name)) {
                            "Unexpected backup archive entry: $name"
                        }
                        val pngBytes = readBoundedEntry(zip, limits.maxAssetBytes.toLong(), remaining, name)
                        require(hasBackupPngSignature(pngBytes)) { "Invalid PNG header in $name" }
                        totalBytes += pngBytes.size
                        assets[assetId] = pngBytes
                    }
                }
                zip.closeEntry()
            }
        }

        val manifest = requireNotNull(manifestBytes) { "Backup is missing $BACKUP_MANIFEST_ENTRY" }
        val opsRaw = requireNotNull(opsBytes) { "Backup is missing $BACKUP_OPS_ENTRY" }
        val tags = parseAndValidateBackupManifest(manifest)
        val sourceOps = decodeBackupOps(opsRaw, limits.maxOpsCount)
        val sourceSnapshot = UndoRedoHistory.rebuild(sourceOps.first().boardId, sourceOps)
        require(sourceSnapshot.board.pages.isNotEmpty()) { "Backup board contains no live pages" }
        return ParsedBackup(sourceOps = sourceOps, assets = assets, tags = tags)
    }

    private suspend fun commitImportedBoard(parsed: ParsedBackup): ImportedBoardResult {
        val remapper = BackupIdRemapper(idGenerator)
        val remappedOps = remapper.remapAll(parsed.sourceOps)
        val snapshot = UndoRedoHistory.rebuild(remapper.boardId, remappedOps)
        val writtenAssets = mutableListOf<AssetId>()
        var committed = false
        try {
            for ((sourceAssetId, newAssetId) in remapper.assetMap) {
                val pngBytes = parsed.assets[sourceAssetId] ?: continue
                assetStore.putPng(newAssetId, pngBytes).getOrThrow()
                writtenAssets.add(newAssetId)
            }
            opLogWriter.appendAll(remappedOps)
            committed = true
            if (parsed.tags.isNotEmpty() && sessionSettingsRepository != null) {
                sessionSettingsRepository.updateSettings { it.withBoardTags(remapper.boardId, parsed.tags) }
            }
        } finally {
            if (!committed) {
                writtenAssets.forEach { assetStore.deleteAsset(it) }
            }
        }
        return ImportedBoardResult(
            boardId = remapper.boardId,
            title = snapshot.board.title,
            pageCount = snapshot.board.pages.size,
            opCount = remappedOps.size,
            assetCount = writtenAssets.size,
        )
    }

    private fun ZipOutputStream.writeTextEntry(name: String, content: String) {
        writeBinaryEntry(name, content.toByteArray(Charsets.UTF_8))
    }

    private fun ZipOutputStream.writeBinaryEntry(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }
}

internal data class BackupLimits(
    val maxEntries: Int = BACKUP_MAX_ENTRIES,
    val maxTotalUncompressedBytes: Long = BACKUP_MAX_TOTAL_BYTES,
    val maxAssetBytes: Int = BACKUP_MAX_ASSET_BYTES,
    val maxManifestBytes: Int = BACKUP_MAX_MANIFEST_BYTES,
    val maxOpsCount: Int = BACKUP_MAX_OPS_COUNT,
)

private class ParsedBackup(
    val sourceOps: List<CanvasOp>,
    val assets: Map<AssetId, ByteArray>,
    val tags: Set<String> = emptySet(),
)

private fun ensureParentDirectory(outputFile: File) {
    val parent = outputFile.parentFile ?: return
    val ready = parent.exists() || parent.mkdirs() || parent.isDirectory
    if (!ready) {
        throw IOException("Failed to create backup directory ${parent.absolutePath}")
    }
}

private fun replaceFileAtomically(tempFile: File, targetFile: File) {
    if (tempFile.renameTo(targetFile)) return
    if (targetFile.exists() && !targetFile.delete()) {
        throw IOException("Failed to replace existing backup ${targetFile.name}")
    }
    if (!tempFile.renameTo(targetFile)) {
        throw IOException("Failed to finalize backup ${targetFile.name}")
    }
}
