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

/** Single append-only whiteboard operation matching `contracts/canvas-ops.schema.json` (1.0–1.6). */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("type")
sealed interface CanvasOp {
    val schemaVersion: String
    val opId: OpId
    val boardId: BoardId
    val pageId: PageId?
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

    /** Board-level op setting the board's title (`canvas-ops` 1.2, ADR 0009). */
    @Serializable
    @SerialName("set_board_title")
    data class SetBoardTitle(
        override val opId: OpId,
        override val boardId: BoardId,
        override val author: Author,
        val title: String,
        @Serializable(with = UtcInstantSerializer::class)
        override val createdAt: Instant,
        @Required @EncodeDefault override val schemaVersion: String = SCHEMA_VERSION_1_2,
    ) : CanvasOp {
        override val pageId: PageId? get() = null
        override val revertsOpId: OpId? get() = null
        override val groupId: GroupId? get() = null

        init {
            require(schemaVersion == SCHEMA_VERSION_1_2) {
                "set_board_title requires schemaVersion '$SCHEMA_VERSION_1_2', got '$schemaVersion'"
            }
            requireValidBoardTitle(title)
        }
    }

    /** Page-level op setting an existing page's background (`canvas-ops` 1.3, ADR 0011). */
    @Serializable
    @SerialName("set_page_background")
    data class SetPageBackground(
        override val opId: OpId,
        override val boardId: BoardId,
        override val pageId: PageId,
        override val author: Author,
        val background: PageBackground,
        @Serializable(with = UtcInstantSerializer::class)
        override val createdAt: Instant,
        override val revertsOpId: OpId? = null,
        @Required @EncodeDefault override val schemaVersion: String = SCHEMA_VERSION_1_3,
    ) : CanvasOp {
        override val groupId: GroupId? get() = null

        init {
            require(schemaVersion == SCHEMA_VERSION_1_3) {
                "set_page_background requires schemaVersion '$SCHEMA_VERSION_1_3', got '$schemaVersion'"
            }
        }
    }

    /** Page-level op setting or clearing an existing page's title (`canvas-ops` 1.4, ADR 0012). */
    @Serializable(with = SetPageTitleSerializer::class)
    @SerialName("set_page_title")
    data class SetPageTitle(
        override val opId: OpId,
        override val boardId: BoardId,
        override val pageId: PageId,
        override val author: Author,
        val title: String?,
        @Serializable(with = UtcInstantSerializer::class)
        override val createdAt: Instant,
        override val revertsOpId: OpId? = null,
        override val schemaVersion: String = SCHEMA_VERSION_1_4,
    ) : CanvasOp {
        override val groupId: GroupId? get() = null

        init {
            require(schemaVersion == SCHEMA_VERSION_1_4) {
                "set_page_title requires schemaVersion '$SCHEMA_VERSION_1_4', got '$schemaVersion'"
            }
            if (title != null) {
                requireValidBoardTitle(title)
            }
        }
    }

    /** Board-level undoable op setting the exact order of live pages (`canvas-ops` 1.5, ADR 0013). */
    @Serializable
    @SerialName("reorder_pages")
    data class ReorderPages(
        override val opId: OpId,
        override val boardId: BoardId,
        override val author: Author,
        val pageIds: List<PageId>,
        @Serializable(with = UtcInstantSerializer::class)
        override val createdAt: Instant,
        override val revertsOpId: OpId? = null,
        @Required @EncodeDefault override val schemaVersion: String = SCHEMA_VERSION_1_5,
    ) : CanvasOp {
        override val pageId: PageId? get() = null
        override val groupId: GroupId? get() = null

        init {
            require(schemaVersion == SCHEMA_VERSION_1_5) {
                "reorder_pages requires schemaVersion '$SCHEMA_VERSION_1_5', got '$schemaVersion'"
            }
            require(pageIds.size >= MIN_REORDER_PAGES) {
                "reorder_pages requires at least $MIN_REORDER_PAGES pageIds, got ${pageIds.size}"
            }
            require(pageIds.toSet().size == pageIds.size) {
                "reorder_pages pageIds must be unique: ${pageIds.map(PageId::value)}"
            }
        }
    }

    /** Page-level undoable op setting the exact z-order of live elements (`canvas-ops` 1.6, ADR 0014). */
    @Serializable
    @SerialName("reorder_elements")
    data class ReorderElements(
        override val opId: OpId,
        override val boardId: BoardId,
        override val pageId: PageId,
        override val author: Author,
        val elementIds: List<ElementId>,
        @Serializable(with = UtcInstantSerializer::class)
        override val createdAt: Instant,
        override val revertsOpId: OpId? = null,
        @Required @EncodeDefault override val schemaVersion: String = SCHEMA_VERSION_1_6,
    ) : CanvasOp {
        override val groupId: GroupId? get() = null

        init {
            require(schemaVersion == SCHEMA_VERSION_1_6) {
                "reorder_elements requires schemaVersion '$SCHEMA_VERSION_1_6', got '$schemaVersion'"
            }
            require(elementIds.size >= MIN_REORDER_ELEMENTS) {
                "reorder_elements requires at least $MIN_REORDER_ELEMENTS elementIds, got ${elementIds.size}"
            }
            require(elementIds.toSet().size == elementIds.size) {
                "reorder_elements elementIds must be unique: ${elementIds.map(ElementId::value)}"
            }
        }
    }

    companion object {
        const val SCHEMA_VERSION_1_0: String = "1.0"
        const val SCHEMA_VERSION_1_1: String = "1.1"
        const val SCHEMA_VERSION_1_2: String = "1.2"
        const val SCHEMA_VERSION_1_3: String = "1.3"
        const val SCHEMA_VERSION_1_4: String = "1.4"
        const val SCHEMA_VERSION_1_5: String = "1.5"
        const val SCHEMA_VERSION_1_6: String = "1.6"
        const val SCHEMA_VERSION: String = SCHEMA_VERSION_1_0
        const val BOARD_TITLE_MAX_CODE_POINTS: Int = 80
        const val MIN_REORDER_PAGES: Int = 2
        const val MIN_REORDER_ELEMENTS: Int = 2
        private val PAGE_OP_SCHEMA_VERSIONS: Set<String> = setOf(SCHEMA_VERSION_1_0, SCHEMA_VERSION_1_1)
        private const val MAX_ASCII_CONTROL: Char = '\u001F'
        private const val DELETE_CONTROL: Char = '\u007F'
        private const val LINE_SEPARATOR: Char = '\u2028'
        private const val PARAGRAPH_SEPARATOR: Char = '\u2029'

        /** Lowest `canvas-ops` version that describes a page-level op with the given [groupId] (ADR 0008). */
        fun schemaVersionFor(groupId: GroupId?): String =
            if (groupId != null) SCHEMA_VERSION_1_1 else SCHEMA_VERSION_1_0

        /** Validates a board title according to `contracts/canvas-ops.schema.json` 1.2 (ADR 0009). */
        fun requireValidBoardTitle(title: String) {
            val codePoints = title.codePointCount(0, title.length)
            require(codePoints in 1..BOARD_TITLE_MAX_CODE_POINTS) {
                "Board title length must be 1..$BOARD_TITLE_MAX_CODE_POINTS code points, got $codePoints"
            }
            require(
                title.none {
                    it in '\u0000'..MAX_ASCII_CONTROL ||
                        it == DELETE_CONTROL ||
                        it == LINE_SEPARATOR ||
                        it == PARAGRAPH_SEPARATOR
                },
            ) {
                "Board title must be one line with no control characters or line/paragraph separators"
            }
            require(!title.first().isWhitespace() && !title.last().isWhitespace()) {
                "Board title must not have leading or trailing whitespace"
            }
        }

        private fun requireSchemaVersion(version: String, groupId: GroupId?) {
            require(version in PAGE_OP_SCHEMA_VERSIONS) {
                "Unsupported schemaVersion '$version' for page-level op " +
                    "(expected one of ${PAGE_OP_SCHEMA_VERSIONS.joinToString()})"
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
        return parseUtcInstantOrNull(raw) ?: throw SerializationException(
            "Timestamp must be UTC RFC-3339 ending with 'Z': $raw",
        )
    }

    fun parseUtcInstantOrNull(raw: String): Instant? = if (!REGEX.matches(raw)) {
        null
    } else {
        try {
            Instant.parse(raw)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
