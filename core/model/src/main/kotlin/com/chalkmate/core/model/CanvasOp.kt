package com.chalkmate.core.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Required
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlin.time.Instant

/** Fields replaced on an existing [Element] in a [CanvasOp.UpdateElement] op. */
@Serializable
data class ElementChanges(
    val bounds: Bounds? = null,
    val rotation: Double? = null,
    val brush: Brush? = null,
    val points: List<StrokePoint>? = null,
    val text: String? = null,
    val latex: String? = null,
    val shape: ShapeKind? = null,
    val style: ElementStyle? = null,
    val alt: String? = null,
) {
    init {
        require(
            bounds != null || rotation != null || brush != null || points != null ||
                text != null || latex != null || shape != null || style != null || alt != null,
        ) { "ElementChanges must specify at least one property" }
        requireValidRotation(rotation)
        require(points == null || points.size in 1..Element.Stroke.MAX_POINTS) {
            "Updated stroke points out of range: ${points?.size}"
        }
        require(text == null || text.length in 1..Element.Text.MAX_LENGTH) {
            "Updated text length out of range: ${text?.length}"
        }
        require(latex == null || latex.length in 1..Element.Equation.MAX_LENGTH) {
            "Updated latex length out of range: ${latex?.length}"
        }
        require(alt == null || alt.length in 1..Element.Image.MAX_ALT_LENGTH) {
            "Updated alt length out of range: ${alt?.length}"
        }
    }
}

/** Single append-only whiteboard operation matching `contracts/canvas-ops.schema.json` (1.0 and 1.1). */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("type")
sealed interface CanvasOp {
    val schemaVersion: String
    val opId: OpId
    val boardId: BoardId
    val pageId: PageId
    val author: Author
    val createdAt: Instant
    val revertsOpId: OpId?
    val groupId: GroupId?

    @Suppress("LongParameterList") // Flat top-level envelope matching canvas-ops.schema.json.
    @Serializable
    @SerialName("add_element")
    data class AddElement(
        override val opId: OpId,
        override val boardId: BoardId,
        override val pageId: PageId,
        override val author: Author,
        val element: Element,
        @Serializable(with = UtcInstantSerializer::class)
        override val createdAt: Instant,
        override val revertsOpId: OpId? = null,
        override val groupId: GroupId? = null,
        @Required @EncodeDefault override val schemaVersion: String = schemaVersionFor(groupId),
    ) : CanvasOp {
        init {
            requireSchemaVersion(schemaVersion, groupId)
        }
    }

    @Suppress("LongParameterList") // Flat top-level envelope matching canvas-ops.schema.json.
    @Serializable
    @SerialName("update_element")
    data class UpdateElement(
        override val opId: OpId,
        override val boardId: BoardId,
        override val pageId: PageId,
        override val author: Author,
        val elementId: ElementId,
        val changes: ElementChanges,
        @Serializable(with = UtcInstantSerializer::class)
        override val createdAt: Instant,
        override val revertsOpId: OpId? = null,
        override val groupId: GroupId? = null,
        @Required @EncodeDefault override val schemaVersion: String = schemaVersionFor(groupId),
    ) : CanvasOp {
        init {
            requireSchemaVersion(schemaVersion, groupId)
        }
    }

    @Suppress("LongParameterList") // Flat top-level envelope matching canvas-ops.schema.json.
    @Serializable
    @SerialName("remove_element")
    data class RemoveElement(
        override val opId: OpId,
        override val boardId: BoardId,
        override val pageId: PageId,
        override val author: Author,
        val elementId: ElementId,
        @Serializable(with = UtcInstantSerializer::class)
        override val createdAt: Instant,
        override val revertsOpId: OpId? = null,
        override val groupId: GroupId? = null,
        @Required @EncodeDefault override val schemaVersion: String = schemaVersionFor(groupId),
    ) : CanvasOp {
        init {
            requireSchemaVersion(schemaVersion, groupId)
        }
    }

    @Suppress("LongParameterList") // Flat top-level envelope matching canvas-ops.schema.json.
    @Serializable
    @SerialName("create_page")
    data class CreatePage(
        override val opId: OpId,
        override val boardId: BoardId,
        override val pageId: PageId,
        override val author: Author,
        val page: PageSpec,
        @Serializable(with = UtcInstantSerializer::class)
        override val createdAt: Instant,
        override val revertsOpId: OpId? = null,
        override val groupId: GroupId? = null,
        @Required @EncodeDefault override val schemaVersion: String = schemaVersionFor(groupId),
    ) : CanvasOp {
        init {
            requireSchemaVersion(schemaVersion, groupId)
        }
    }

    @Serializable
    @SerialName("remove_page")
    data class RemovePage(
        override val opId: OpId,
        override val boardId: BoardId,
        override val pageId: PageId,
        override val author: Author,
        @Serializable(with = UtcInstantSerializer::class)
        override val createdAt: Instant,
        override val revertsOpId: OpId? = null,
        override val groupId: GroupId? = null,
        @Required @EncodeDefault override val schemaVersion: String = schemaVersionFor(groupId),
    ) : CanvasOp {
        init {
            requireSchemaVersion(schemaVersion, groupId)
        }
    }

    companion object {
        const val SCHEMA_VERSION_1_0: String = "1.0"
        const val SCHEMA_VERSION_1_1: String = "1.1"
        const val SCHEMA_VERSION: String = SCHEMA_VERSION_1_0
        private val SUPPORTED_SCHEMA_VERSIONS: Set<String> = setOf(SCHEMA_VERSION_1_0, SCHEMA_VERSION_1_1)

        /** Lowest `canvas-ops` version that describes an op with the given [groupId] (ADR 0008). */
        fun schemaVersionFor(groupId: GroupId?): String =
            if (groupId != null) SCHEMA_VERSION_1_1 else SCHEMA_VERSION_1_0

        private fun requireSchemaVersion(version: String, groupId: GroupId?) {
            require(version in SUPPORTED_SCHEMA_VERSIONS) {
                "Unsupported schemaVersion '$version' (expected one of ${SUPPORTED_SCHEMA_VERSIONS.joinToString()})"
            }
            require(groupId == null || version == SCHEMA_VERSION_1_1) {
                "schemaVersion '$version' cannot carry groupId '${groupId?.value}' (expected '$SCHEMA_VERSION_1_1')"
            }
        }
    }
}

/** Enforces UTC RFC-3339 timestamps ending in `Z` as required by `contracts/canvas-ops.schema.json`. */
internal object UtcInstantSerializer : KSerializer<Instant> {
    private val REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(\\.[0-9]{1,9})?Z$")

    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.chalkmate.core.model.UtcInstant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): Instant {
        val raw = decoder.decodeString()
        if (!REGEX.matches(raw)) {
            throw SerializationException("Timestamp must be UTC RFC-3339 ending with 'Z': $raw")
        }
        return try {
            Instant.parse(raw)
        } catch (e: IllegalArgumentException) {
            throw SerializationException("Invalid UTC instant: $raw", e)
        }
    }
}
