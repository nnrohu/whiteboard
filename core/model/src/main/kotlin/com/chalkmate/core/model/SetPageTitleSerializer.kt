package com.chalkmate.core.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * Custom serializer for [CanvasOp.SetPageTitle] so `"title": null` is always emitted explicitly
 * and required even though [CanvasOpJson.format] configures `explicitNulls = false`.
 */
@OptIn(ExperimentalSerializationApi::class)
internal object SetPageTitleSerializer : KSerializer<CanvasOp.SetPageTitle> {
    private const val IDX_OP_ID = 0
    private const val IDX_BOARD_ID = 1
    private const val IDX_PAGE_ID = 2
    private const val IDX_AUTHOR = 3
    private const val IDX_TITLE = 4
    private const val IDX_CREATED_AT = 5
    private const val IDX_REVERTS_OP_ID = 6
    private const val IDX_SCHEMA_VERSION = 7

    private val ALLOWED_KEYS: Set<String> = setOf(
        "type",
        "opId",
        "boardId",
        "pageId",
        "author",
        "title",
        "createdAt",
        "revertsOpId",
        "schemaVersion",
    )

    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("set_page_title") {
        element("opId", OpId.serializer().descriptor)
        element("boardId", BoardId.serializer().descriptor)
        element("pageId", PageId.serializer().descriptor)
        element("author", Author.serializer().descriptor)
        element("title", NullablePageTitleSerializer.descriptor)
        element("createdAt", UtcInstantSerializer.descriptor)
        element("revertsOpId", OpId.serializer().descriptor, isOptional = true)
        element("schemaVersion", String.serializer().descriptor)
    }

    override fun serialize(encoder: Encoder, value: CanvasOp.SetPageTitle) {
        val composite = encoder.beginStructure(descriptor)
        composite.encodeSerializableElement(descriptor, IDX_OP_ID, OpId.serializer(), value.opId)
        composite.encodeSerializableElement(descriptor, IDX_BOARD_ID, BoardId.serializer(), value.boardId)
        composite.encodeSerializableElement(descriptor, IDX_PAGE_ID, PageId.serializer(), value.pageId)
        composite.encodeSerializableElement(descriptor, IDX_AUTHOR, Author.serializer(), value.author)
        composite.encodeSerializableElement(descriptor, IDX_TITLE, NullablePageTitleSerializer, value.title)
        composite.encodeSerializableElement(descriptor, IDX_CREATED_AT, UtcInstantSerializer, value.createdAt)
        value.revertsOpId?.let { reverts ->
            composite.encodeSerializableElement(descriptor, IDX_REVERTS_OP_ID, OpId.serializer(), reverts)
        }
        composite.encodeStringElement(descriptor, IDX_SCHEMA_VERSION, value.schemaVersion)
        composite.endStructure(descriptor)
    }

    override fun deserialize(decoder: Decoder): CanvasOp.SetPageTitle {
        val jsonDecoder = decoder as? JsonDecoder
            ?: throw SerializationException("SetPageTitleSerializer only supports JSON")
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        validateEnvelope(obj)
        val json = jsonDecoder.json
        val title = decodeTitle(obj)
        val revertsOpId = decodeOptionalRevertsOpId(json, obj)
        return CanvasOp.SetPageTitle(
            opId = json.decodeRequired(obj, "opId", OpId.serializer()),
            boardId = json.decodeRequired(obj, "boardId", BoardId.serializer()),
            pageId = json.decodeRequired(obj, "pageId", PageId.serializer()),
            author = json.decodeRequired(obj, "author", Author.serializer()),
            title = title,
            createdAt = json.decodeRequired(obj, "createdAt", UtcInstantSerializer),
            revertsOpId = revertsOpId,
            schemaVersion = json.decodeRequired(obj, "schemaVersion", String.serializer()),
        )
    }

    private fun validateEnvelope(obj: JsonObject) {
        val unknownKeys = obj.keys - ALLOWED_KEYS
        if (unknownKeys.isNotEmpty()) {
            throw SerializationException("Unknown field(s) in set_page_title: ${unknownKeys.joinToString()}")
        }
        val typeValue = obj["type"] ?: return
        val isMatchingType = typeValue is JsonPrimitive && typeValue.isString && typeValue.content == "set_page_title"
        if (!isMatchingType) {
            throw SerializationException("Expected type 'set_page_title', got $typeValue")
        }
    }

    private fun decodeTitle(obj: JsonObject): String? {
        val titleElement = obj["title"]
            ?: throw SerializationException("Field 'title' is required for set_page_title")
        return when {
            titleElement is JsonNull -> null
            titleElement is JsonPrimitive && titleElement.isString -> titleElement.content
            else -> throw SerializationException("Field 'title' must be a string or null, got $titleElement")
        }
    }

    private fun decodeOptionalRevertsOpId(json: Json, obj: JsonObject): OpId? {
        val revertsElement = obj["revertsOpId"] ?: return null
        if (revertsElement is JsonNull) {
            throw SerializationException("Field 'revertsOpId' must not be null")
        }
        return json.decodeFromJsonElement(OpId.serializer(), revertsElement)
    }

    private fun <T> Json.decodeRequired(obj: JsonObject, key: String, serializer: KSerializer<T>): T {
        val element = obj[key] ?: throw SerializationException("Field '$key' is required for set_page_title")
        if (element is JsonNull) throw SerializationException("Field '$key' must not be null")
        return decodeFromJsonElement(serializer, element)
    }

    private object NullablePageTitleSerializer : KSerializer<String?> {
        override val descriptor: SerialDescriptor =
            PrimitiveSerialDescriptor("com.chalkmate.core.model.NullablePageTitle", PrimitiveKind.STRING).nullable

        override fun serialize(encoder: Encoder, value: String?) {
            if (value == null) encoder.encodeNull() else encoder.encodeString(value)
        }

        override fun deserialize(decoder: Decoder): String? =
            if (decoder.decodeNotNullMark()) decoder.decodeString() else decoder.decodeNull()
    }
}
