package com.chalkmate.core.data.repository

import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.LocalImageAssetStore
import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.Element
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

private const val MAX_ASSET_BYTES: Int = 16 * 1024 * 1024
private const val PNG_EXTENSION: String = ".png"
private const val TMP_SUFFIX: String = ".tmp"
private val ASSET_ID_PATTERN: Regex = Regex("^a_[A-Za-z0-9]{1,40}$")
private val PNG_SIGNATURE: ByteArray = byteArrayOf(
    0x89.toByte(),
    0x50,
    0x4E,
    0x47,
    0x0D,
    0x0A,
    0x1A,
    0x0A,
)

/**
 * App-private file-backed [LocalImageAssetStore] storing normalized PNG assets under
 * `filesDir/assets/<assetId>.png` (`EL3`, `EL4`, `S1`).
 *
 * Strictly validates [AssetId] against `^a_[A-Za-z0-9]{1,40}$`, guards against canonical path
 * escapes, verifies the 8-byte PNG signature and maximum byte limit, and commits writes atomically
 * via a synced `.tmp -> .png` rename in the same directory.
 */
internal class FileLocalImageAssetStore(
    private val assetsDir: File,
    private val dispatchers: DispatcherProvider,
    private val maxAssetBytes: Int = MAX_ASSET_BYTES,
) : LocalImageAssetStore {
    init {
        require(maxAssetBytes > PNG_SIGNATURE.size) { "maxAssetBytes must be > ${PNG_SIGNATURE.size}" }
    }

    override suspend fun putPng(assetId: AssetId, pngBytes: ByteArray): Result<Unit> = withContext(dispatchers.io) {
        try {
            validatePngBytes(pngBytes, maxAssetBytes)
            val target = resolveAssetFile(assetId)
            ensureAssetsDirExists()
            val tempFile = resolveTempFile(assetId)
            try {
                FileOutputStream(tempFile).use { stream ->
                    stream.write(pngBytes)
                    stream.flush()
                    stream.fd.sync()
                }
                if (!tempFile.renameTo(target)) {
                    if (target.exists() && !target.delete()) {
                        throw IOException("Failed to replace existing asset ${assetId.value}")
                    }
                    if (!tempFile.renameTo(target)) {
                        throw IOException("Failed to rename temp asset into place for ${assetId.value}")
                    }
                }
            } catch (e: IOException) {
                tempFile.delete()
                throw e
            } catch (e: SecurityException) {
                tempFile.delete()
                throw e
            }
            Result.success(Unit)
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: IOException) {
            Result.failure(e)
        } catch (e: SecurityException) {
            Result.failure(e)
        }
    }

    override suspend fun getPngBytes(assetId: AssetId): ByteArray? = withContext(dispatchers.io) {
        try {
            val target = resolveAssetFile(assetId)
            val length = target.length()
            val isValidFile = target.isFile && length > PNG_SIGNATURE.size && length <= maxAssetBytes
            if (!isValidFile) {
                null
            } else {
                val bytes = target.readBytes()
                bytes.takeIf { hasPngSignature(it) }
            }
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    override suspend fun deleteAsset(assetId: AssetId) {
        withContext(dispatchers.io) {
            try {
                resolveAssetFile(assetId).delete()
                resolveTempFile(assetId).delete()
            } catch (_: IllegalArgumentException) {
                // Invalid id cannot resolve to a stored file.
            } catch (_: IOException) {
                // Best-effort cleanup.
            } catch (_: SecurityException) {
                // Best-effort cleanup.
            }
        }
    }

    override suspend fun listAssetIds(): Set<AssetId> = withContext(dispatchers.io) {
        val entries = try {
            assetsDir.listFiles()
        } catch (_: SecurityException) {
            null
        } ?: return@withContext emptySet()
        entries.mapNotNullTo(linkedSetOf()) { file ->
            if (file.isFile && file.name.endsWith(PNG_EXTENSION)) {
                val rawId = file.name.removeSuffix(PNG_EXTENSION)
                if (ASSET_ID_PATTERN.matches(rawId)) AssetId(rawId) else null
            } else {
                null
            }
        }
    }

    override suspend fun deleteUnreferenced(referencedAssetIds: Set<AssetId>): Int =
        deleteUnreferencedOlderThan(referencedAssetIds = referencedAssetIds, minAgeMs = 0L, nowMs = Long.MAX_VALUE)

    internal suspend fun deleteUnreferencedOlderThan(
        referencedAssetIds: Set<AssetId>,
        minAgeMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = withContext(dispatchers.io) {
        val entries = try {
            assetsDir.listFiles()
        } catch (_: SecurityException) {
            null
        } ?: return@withContext 0
        entries.count { entry ->
            shouldDeleteAssetEntry(entry, referencedAssetIds, minAgeMs, nowMs) &&
                runCatching { entry.delete() }.getOrDefault(false)
        }
    }

    private fun shouldDeleteAssetEntry(
        entry: File,
        referencedAssetIds: Set<AssetId>,
        minAgeMs: Long,
        nowMs: Long,
    ): Boolean {
        val staleEnough = minAgeMs <= 0L || (nowMs - entry.lastModified()) >= minAgeMs
        val candidate = when {
            entry.name.endsWith(PNG_EXTENSION) -> {
                val rawId = entry.name.removeSuffix(PNG_EXTENSION)
                !ASSET_ID_PATTERN.matches(rawId) || AssetId(rawId) !in referencedAssetIds
            }

            entry.name.endsWith(PNG_EXTENSION + TMP_SUFFIX) -> true

            else -> false
        }
        return entry.isFile && staleEnough && candidate
    }

    internal fun resolveAssetFile(assetId: AssetId): File {
        require(ASSET_ID_PATTERN.matches(assetId.value)) {
            "Invalid assetId format: ${assetId.value}"
        }
        val canonicalDir = assetsDir.canonicalFile
        val candidate = File(canonicalDir, "${assetId.value}$PNG_EXTENSION").canonicalFile
        require(candidate.parentFile == canonicalDir) {
            "Resolved asset path escapes assets directory for ${assetId.value}"
        }
        return candidate
    }

    private fun resolveTempFile(assetId: AssetId): File {
        require(ASSET_ID_PATTERN.matches(assetId.value)) {
            "Invalid assetId format: ${assetId.value}"
        }
        val canonicalDir = assetsDir.canonicalFile
        val candidate = File(canonicalDir, "${assetId.value}$PNG_EXTENSION$TMP_SUFFIX").canonicalFile
        require(candidate.parentFile == canonicalDir) {
            "Resolved temp asset path escapes assets directory for ${assetId.value}"
        }
        return candidate
    }

    private fun ensureAssetsDirExists() {
        if (!assetsDir.exists() && !assetsDir.mkdirs() && !assetsDir.isDirectory) {
            throw IOException("Failed to create assets directory ${assetsDir.absolutePath}")
        }
    }
}

private fun validatePngBytes(pngBytes: ByteArray, maxAssetBytes: Int) {
    require(pngBytes.size > PNG_SIGNATURE.size) { "PNG payload is empty or truncated (${pngBytes.size} bytes)" }
    require(pngBytes.size <= maxAssetBytes) { "PNG payload exceeds $maxAssetBytes bytes (${pngBytes.size} bytes)" }
    require(hasPngSignature(pngBytes)) { "Asset payload does not start with a valid PNG signature" }
}

private fun hasPngSignature(bytes: ByteArray): Boolean =
    bytes.size >= PNG_SIGNATURE.size && PNG_SIGNATURE.indices.all { i -> bytes[i] == PNG_SIGNATURE[i] }

/**
 * Decodes `payload_json` rows matching `"image"` into referenced [AssetId]s (including removed
 * elements so undo restores images cleanly). Returns `null` if any row fails decoding so callers
 * can fail safe instead of deleting a potentially live asset.
 */
internal fun extractReferencedAssetIdsOrNull(payloads: List<String>): Set<AssetId>? {
    val result = linkedSetOf<AssetId>()
    for (payload in payloads) {
        val op = try {
            CanvasOpJson.decodeOp(payload)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val image = (op as? CanvasOp.AddElement)?.element as? Element.Image
        if (image != null) {
            result.add(image.assetId)
        }
    }
    return result
}
