package com.chalkmate.core.data.repository

import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.MAX_TAGS_PER_BOARD
import com.chalkmate.core.domain.api.normalizeBoardTags
import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.InputStream

internal const val BACKUP_MANIFEST_ENTRY: String = "manifest.json"
internal const val BACKUP_OPS_ENTRY: String = "ops.jsonl"
internal const val BACKUP_ASSETS_PREFIX: String = "assets/"
internal const val BACKUP_PNG_EXTENSION: String = ".png"
internal const val BACKUP_FORMAT_NAME: String = "chalkmate-board"
internal const val BACKUP_FORMAT_VERSION: Int = 1
internal const val BACKUP_FORMAT_VERSION_V2: Int = 2
internal const val BACKUP_MANIFEST_JSON: String = """{"format":"chalkmate-board","version":1}"""
internal const val BACKUP_MAX_ENTRIES: Int = 200
internal const val BACKUP_MAX_TOTAL_BYTES: Long = 50L * 1024L * 1024L
internal const val BACKUP_MAX_ASSET_BYTES: Int = 16 * 1024 * 1024
internal const val BACKUP_MAX_MANIFEST_BYTES: Int = 4096
internal const val BACKUP_MAX_OPS_COUNT: Int = 50_000
private const val READ_BUFFER_BYTES: Int = 8192

private val BACKUP_ASSET_ID_PATTERN = Regex("^a_[A-Za-z0-9]{1,40}$")
private val MANIFEST_JSON = Json {
    ignoreUnknownKeys = false
    encodeDefaults = false
}

@Serializable
internal data class BackupManifest(
    @SerialName("format") val format: String,
    @SerialName("version") val version: Int,
    @SerialName("tags") val tags: List<String> = emptyList(),
)
private val BACKUP_PNG_SIGNATURE = byteArrayOf(
    0x89.toByte(),
    0x50,
    0x4E,
    0x47,
    0x0D,
    0x0A,
    0x1A,
    0x0A,
)

internal fun isUnsafeZipEntryName(name: String): Boolean = name.isEmpty() ||
    name.startsWith("/") ||
    name.startsWith("\\") ||
    '\\' in name ||
    '\u0000' in name ||
    ':' in name ||
    name.split('/').any { segment -> segment == ".." || segment == "." || segment.isEmpty() }

internal fun parseBackupAssetIdOrNull(entryName: String): AssetId? {
    if (!entryName.startsWith(BACKUP_ASSETS_PREFIX) || !entryName.endsWith(BACKUP_PNG_EXTENSION)) return null
    val rawId = entryName.removePrefix(BACKUP_ASSETS_PREFIX).removeSuffix(BACKUP_PNG_EXTENSION)
    return if (BACKUP_ASSET_ID_PATTERN.matches(rawId)) AssetId(rawId) else null
}

internal fun hasBackupPngSignature(bytes: ByteArray): Boolean = bytes.size > BACKUP_PNG_SIGNATURE.size &&
    BACKUP_PNG_SIGNATURE.indices.all { i -> bytes[i] == BACKUP_PNG_SIGNATURE[i] }

internal fun encodeBackupManifest(tags: Set<String>): String {
    val normalized = normalizeBoardTags(tags)
    val manifest = if (normalized.isEmpty()) {
        BackupManifest(format = BACKUP_FORMAT_NAME, version = BACKUP_FORMAT_VERSION)
    } else {
        BackupManifest(
            format = BACKUP_FORMAT_NAME,
            version = BACKUP_FORMAT_VERSION_V2,
            tags = normalized.toList(),
        )
    }
    return MANIFEST_JSON.encodeToString(BackupManifest.serializer(), manifest)
}

internal fun parseAndValidateBackupManifest(rawBytes: ByteArray): Set<String> {
    val text = rawBytes.toString(Charsets.UTF_8)
    val manifest = try {
        MANIFEST_JSON.decodeFromString(BackupManifest.serializer(), text)
    } catch (e: SerializationException) {
        throw IllegalArgumentException("Unsupported or malformed backup manifest.json", e)
    }
    require(manifest.format == BACKUP_FORMAT_NAME) { "Unsupported backup format: ${manifest.format}" }
    return when (manifest.version) {
        BACKUP_FORMAT_VERSION -> {
            require(manifest.tags.isEmpty()) { "v1 backup manifest cannot contain tags" }
            emptySet()
        }

        BACKUP_FORMAT_VERSION_V2 -> {
            require(manifest.tags.isNotEmpty()) { "v2 backup manifest requires non-empty tags" }
            require(manifest.tags.size <= MAX_TAGS_PER_BOARD) {
                "Backup manifest exceeds maximum of $MAX_TAGS_PER_BOARD tags"
            }
            normalizeBoardTags(manifest.tags)
        }

        else -> throw IllegalArgumentException("Unsupported backup manifest version: ${manifest.version}")
    }
}

internal fun readBoundedEntry(
    input: InputStream,
    maxEntryBytes: Long,
    remainingTotalBytes: Long,
    entryName: String,
): ByteArray {
    val limit = minOf(maxEntryBytes, remainingTotalBytes)
    val buffer = ByteArray(READ_BUFFER_BYTES)
    val output = ByteArrayOutputStream()
    var written = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        written += read
        require(written <= limit) { "Backup entry '$entryName' exceeds allowed uncompressed size limit" }
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

internal fun decodeBackupOps(opsBytes: ByteArray, maxOpsCount: Int): List<CanvasOp> {
    val ops = mutableListOf<CanvasOp>()
    opsBytes.toString(Charsets.UTF_8).lineSequence().forEach { line ->
        if (line.isBlank()) return@forEach
        require(ops.size < maxOpsCount) { "Backup exceeds maximum of $maxOpsCount ops" }
        ops.add(CanvasOpJson.decodeOp(line))
    }
    require(ops.isNotEmpty()) { "Backup ops.jsonl contains no operations" }
    val sourceBoardId = ops.first().boardId
    require(ops.all { it.boardId == sourceBoardId }) { "Backup ops.jsonl mixes multiple boardIds" }
    return ops
}

internal fun collectBackupAssetIds(ops: List<CanvasOp>): Set<AssetId> = ops.mapNotNullTo(linkedSetOf()) { op ->
    ((op as? CanvasOp.AddElement)?.element as? Element.Image)?.assetId
}

internal class BackupIdRemapper(private val idGenerator: IdGenerator) {
    val boardId: BoardId = idGenerator.nextBoardId()
    val assetMap: LinkedHashMap<AssetId, AssetId> = linkedMapOf()
    private val opMap = hashMapOf<OpId, OpId>()
    private val pageMap = hashMapOf<PageId, PageId>()
    private val elementMap = hashMapOf<ElementId, ElementId>()
    private val groupMap = hashMapOf<GroupId, GroupId>()

    fun remapAll(sourceOps: List<CanvasOp>): List<CanvasOp> {
        // Pre-allocate opIds so revertsOpId links resolve deterministically even if checked in order.
        sourceOps.forEach { op ->
            if (op.opId !in opMap) opMap[op.opId] = idGenerator.nextOpId()
        }
        return sourceOps.map(::remapOp)
    }

    private fun remapOp(op: CanvasOp): CanvasOp {
        val newOpId = opMap.getValue(op.opId)
        val newReverts = op.revertsOpId?.let(opMap::getValue)
        val newGroup = op.groupId?.let { groupMap.getOrPut(it, idGenerator::nextGroupId) }
        return when (op) {
            is CanvasOp.CreatePage -> op.copy(
                opId = newOpId,
                boardId = boardId,
                pageId = mapPage(op.pageId),
                revertsOpId = newReverts,
                groupId = newGroup,
            )

            is CanvasOp.RemovePage -> op.copy(
                opId = newOpId,
                boardId = boardId,
                pageId = mapPage(op.pageId),
                revertsOpId = newReverts,
                groupId = newGroup,
            )

            is CanvasOp.AddElement -> op.copy(
                opId = newOpId,
                boardId = boardId,
                pageId = mapPage(op.pageId),
                element = remapElement(op.element),
                revertsOpId = newReverts,
                groupId = newGroup,
            )

            is CanvasOp.UpdateElement -> op.copy(
                opId = newOpId,
                boardId = boardId,
                pageId = mapPage(op.pageId),
                elementId = mapElement(op.elementId),
                revertsOpId = newReverts,
                groupId = newGroup,
            )

            is CanvasOp.RemoveElement -> op.copy(
                opId = newOpId,
                boardId = boardId,
                pageId = mapPage(op.pageId),
                elementId = mapElement(op.elementId),
                revertsOpId = newReverts,
                groupId = newGroup,
            )

            else -> remapMetaOrReorderOp(op, newOpId, newReverts)
        }
    }

    private fun remapMetaOrReorderOp(op: CanvasOp, newOpId: OpId, newReverts: OpId?): CanvasOp = when (op) {
        is CanvasOp.SetBoardTitle -> op.copy(opId = newOpId, boardId = boardId)

        is CanvasOp.SetPageBackground -> op.copy(
            opId = newOpId,
            boardId = boardId,
            pageId = mapPage(op.pageId),
            revertsOpId = newReverts,
        )

        is CanvasOp.SetPageTitle -> op.copy(
            opId = newOpId,
            boardId = boardId,
            pageId = mapPage(op.pageId),
            revertsOpId = newReverts,
        )

        is CanvasOp.ReorderPages -> op.copy(
            opId = newOpId,
            boardId = boardId,
            pageIds = op.pageIds.map(::mapPage),
            revertsOpId = newReverts,
        )

        is CanvasOp.ReorderElements -> op.copy(
            opId = newOpId,
            boardId = boardId,
            pageId = mapPage(op.pageId),
            elementIds = op.elementIds.map(::mapElement),
            revertsOpId = newReverts,
        )

        else -> error("Unexpected op handled in remapMetaOrReorderOp: $op")
    }

    private fun remapElement(element: Element): Element {
        val newId = mapElement(element.id)
        return when (element) {
            is Element.Stroke -> element.copy(id = newId)

            is Element.Text -> element.copy(id = newId)

            is Element.Shape -> element.copy(id = newId)

            is Element.Equation -> element.copy(id = newId)

            is Element.Image -> element.copy(
                id = newId,
                assetId = assetMap.getOrPut(element.assetId, idGenerator::nextAssetId),
            )
        }
    }

    private fun mapPage(pageId: PageId): PageId = pageMap.getOrPut(pageId, idGenerator::nextPageId)

    private fun mapElement(elementId: ElementId): ElementId = elementMap.getOrPut(elementId, idGenerator::nextElementId)
}
