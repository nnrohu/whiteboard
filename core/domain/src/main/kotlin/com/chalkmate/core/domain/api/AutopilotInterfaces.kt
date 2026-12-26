package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.TextStyle
import kotlinx.coroutines.flow.Flow

/** Schema version `1.0` for `contracts/agent-tools.schema.json`. */
const val AGENT_TOOLS_SCHEMA_VERSION: String = "1.0"

/** Additive schema version `1.1` supporting `tempPageId` multi-page draft linking (ADR 0019). */
const val AGENT_TOOLS_SCHEMA_VERSION_1_1: String = "1.1"

/** Supported `contracts/agent-tools.schema.json` versions. */
val SUPPORTED_AGENT_TOOLS_SCHEMA_VERSIONS: Set<String> = setOf(
    AGENT_TOOLS_SCHEMA_VERSION,
    AGENT_TOOLS_SCHEMA_VERSION_1_1,
)

/** Default maximum number of tool calls requested per Autopilot run. */
const val DEFAULT_MAX_TOOL_CALLS: Int = 12

/** Upper bound on accepted tool calls per Autopilot run. */
const val MAX_AI_TOOL_CALLS: Int = 30

/** Maximum trimmed prompt length accepted by Autopilot. */
const val MAX_AI_PROMPT_LENGTH: Int = 2_000

/** Maximum sanitized elements summarized per page inside an [AiBoardSnapshot]. */
const val DEFAULT_MAX_SNAPSHOT_ELEMENTS_PER_PAGE: Int = 50

/** Maximum label length kept per summarized element inside an [AiBoardSnapshot]. */
const val DEFAULT_MAX_SNAPSHOT_LABEL_LENGTH: Int = 200

/** Maximum length for `add_text` and `add_equation` tool arguments (`agent-tools` 1.0). */
const val MAX_AI_CONTENT_LENGTH: Int = 5_000

/** Maximum length for `create_page` and `set_page_title` titles (`agent-tools` 1.0). */
const val MAX_AI_TITLE_LENGTH: Int = 80

private val TOOL_CALL_ID_REGEX = Regex("^tc_[A-Za-z0-9]{1,40}$")
private val TEMP_PAGE_ID_REGEX = Regex("^tmp_[A-Za-z0-9]{1,36}$")
private val BOARD_TITLE_REGEX = Regex(
    """^[^\s\u0000-\u001F\u007F](?:[^\u0000-\u001F\u007F\u2028\u2029]*[^\s\u0000-\u001F\u007F])?$""",
)

/** Transient draft page identifier (`tmp_<id>`) used inside `agent-tools` `1.1` runs (ADR 0019). */
@JvmInline
value class TempPageId(val value: String) {
    init {
        require(isValid(value)) { "Invalid tempPageId: $value" }
    }

    companion object {
        const val PREFIX: String = "tmp_"

        fun isValid(value: String): Boolean = TEMP_PAGE_ID_REGEX.matches(value)
    }
}

/** Target page referenced by an [AiToolCall]: either an existing [PageId] or a draft [TempPageId]. */
sealed interface AiPageTarget {
    val rawId: String

    data class Existing(val pageId: PageId) : AiPageTarget {
        override val rawId: String get() = pageId.value
    }

    data class Temp(val tempPageId: TempPageId) : AiPageTarget {
        override val rawId: String get() = tempPageId.value
    }
}

/** Typed failure categories emitted by [AiProvider] implementations (ADR 0003, ADR 0017). */
enum class AiErrorKind {
    OFFLINE,
    UNCONFIGURED,
    UNAUTHORIZED,
    RATE_LIMITED,
    QUOTA_EXCEEDED,
    INVALID_RESPONSE,
    TIMEOUT,
    SERVER_ERROR,
    CANCELLED,
}

/** Raised or surfaced when an Autopilot request fails before completing. */
class AiRunException(val kind: AiErrorKind, message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)

/**
 * Payload-bounded, sanitized summary of a board element sent to the gateway.
 * Never includes raw image bytes, file paths, or EXIF metadata (ADR 0003, ADR 0017).
 */
data class AiElementSummary(val elementId: ElementId, val kind: String, val bounds: Bounds, val label: String? = null)

/** Sanitized summary of one board page inside an [AiBoardSnapshot]. */
data class AiPageSnapshot(
    val pageId: PageId,
    val index: Int,
    val title: String?,
    val background: PageBackground,
    val elements: List<AiElementSummary>,
) {
    init {
        require(index >= 0) { "Page index must be >= 0, got $index" }
    }
}

/** Sanitized snapshot of the active board sent to `backend/agent-gateway`. */
data class AiBoardSnapshot(
    val boardId: BoardId,
    val title: String?,
    val activePageId: PageId,
    val pages: List<AiPageSnapshot>,
)

/** Builds a payload-bounded [AiBoardSnapshot] from [this] board with zero raw image bytes. */
fun Board.toAiSnapshot(
    activePageId: PageId,
    maxElementsPerPage: Int = DEFAULT_MAX_SNAPSHOT_ELEMENTS_PER_PAGE,
    maxLabelChars: Int = DEFAULT_MAX_SNAPSHOT_LABEL_LENGTH,
): AiBoardSnapshot {
    require(pages.any { it.id == activePageId }) {
        "Active page ${activePageId.value} does not exist on board ${id.value}"
    }
    require(maxElementsPerPage > 0) { "maxElementsPerPage must be > 0, got $maxElementsPerPage" }
    require(maxLabelChars > 0) { "maxLabelChars must be > 0, got $maxLabelChars" }
    return AiBoardSnapshot(
        boardId = id,
        title = title,
        activePageId = activePageId,
        pages = pages.mapIndexed { index, page ->
            AiPageSnapshot(
                pageId = page.id,
                index = index,
                title = page.title,
                background = page.background,
                elements = page.elements.take(maxElementsPerPage).map { it.toAiSummary(maxLabelChars) },
            )
        },
    )
}

private fun Element.toAiSummary(maxLabelChars: Int): AiElementSummary {
    val (kind, rawLabel) = when (this) {
        is Element.Stroke -> "stroke" to null
        is Element.Text -> "text" to text
        is Element.Shape -> "shape" to shape.name.lowercase()
        is Element.Equation -> "equation" to latex
        is Element.Image -> "image" to alt
    }
    return AiElementSummary(
        elementId = id,
        kind = kind,
        bounds = bounds,
        label = rawLabel?.take(maxLabelChars),
    )
}

/** Input request passed from `core:domain` to an [AiProvider]. */
data class AiRunRequest(
    val boardId: BoardId,
    val activePageId: PageId,
    val prompt: String,
    val snapshot: AiBoardSnapshot,
    val maxToolCalls: Int = DEFAULT_MAX_TOOL_CALLS,
) {
    init {
        require(prompt.isNotBlank() && prompt.length <= MAX_AI_PROMPT_LENGTH) {
            "Prompt length must be in 1..$MAX_AI_PROMPT_LENGTH, got ${prompt.length}"
        }
        require(maxToolCalls in 1..MAX_AI_TOOL_CALLS) {
            "maxToolCalls must be in 1..$MAX_AI_TOOL_CALLS, got $maxToolCalls"
        }
        require(snapshot.boardId == boardId) {
            "Snapshot boardId ${snapshot.boardId.value} does not match ${boardId.value}"
        }
        require(snapshot.activePageId == activePageId) {
            "Snapshot activePageId ${snapshot.activePageId.value} does not match ${activePageId.value}"
        }
    }
}

/**
 * Validated untrusted tool call matching `contracts/agent-tools.schema.json` `1.0` / `1.1`
 * (ADR 0017, ADR 0019). Destructive operations and raw image bytes are excluded.
 */
sealed interface AiToolCall {
    val toolCallId: String
    val schemaVersion: String

    data class CreatePage(
        override val toolCallId: String,
        val background: PageBackground,
        val title: String? = null,
        val tempPageId: TempPageId? = null,
        override val schemaVersion: String = if (tempPageId != null) {
            AGENT_TOOLS_SCHEMA_VERSION_1_1
        } else {
            AGENT_TOOLS_SCHEMA_VERSION
        },
    ) : AiToolCall {
        init {
            requireValidToolEnvelope(toolCallId, schemaVersion)
            require(tempPageId == null || schemaVersion == AGENT_TOOLS_SCHEMA_VERSION_1_1) {
                "tempPageId requires agent-tools schemaVersion '$AGENT_TOOLS_SCHEMA_VERSION_1_1'"
            }
            if (title != null) requireValidAiTitle(title)
        }
    }

    data class SetPageBackground(
        override val toolCallId: String,
        val target: AiPageTarget,
        val background: PageBackground,
        override val schemaVersion: String = defaultVersionFor(target),
    ) : AiToolCall {
        init {
            requireValidToolEnvelope(toolCallId, schemaVersion)
            requireValidTargetVersion(target, schemaVersion)
        }
    }

    data class SetPageTitle(
        override val toolCallId: String,
        val target: AiPageTarget,
        val title: String?,
        override val schemaVersion: String = defaultVersionFor(target),
    ) : AiToolCall {
        init {
            requireValidToolEnvelope(toolCallId, schemaVersion)
            requireValidTargetVersion(target, schemaVersion)
            if (title != null) requireValidAiTitle(title)
        }
    }

    data class AddText(
        override val toolCallId: String,
        val target: AiPageTarget,
        val bounds: Bounds,
        val text: String,
        val style: TextStyle,
        override val schemaVersion: String = defaultVersionFor(target),
    ) : AiToolCall {
        init {
            requireValidToolEnvelope(toolCallId, schemaVersion)
            requireValidTargetVersion(target, schemaVersion)
            requireValidAiBounds(bounds)
            require(text.length in 1..MAX_AI_CONTENT_LENGTH) {
                "Text length must be in 1..$MAX_AI_CONTENT_LENGTH, got ${text.length}"
            }
        }
    }

    data class AddShape(
        override val toolCallId: String,
        val target: AiPageTarget,
        val bounds: Bounds,
        val shape: ShapeKind,
        val style: ShapeStyle,
        override val schemaVersion: String = defaultVersionFor(target),
    ) : AiToolCall {
        init {
            requireValidToolEnvelope(toolCallId, schemaVersion)
            requireValidTargetVersion(target, schemaVersion)
            requireValidAiBounds(bounds)
        }
    }

    data class AddEquation(
        override val toolCallId: String,
        val target: AiPageTarget,
        val bounds: Bounds,
        val latex: String,
        val style: TextStyle,
        override val schemaVersion: String = defaultVersionFor(target),
    ) : AiToolCall {
        init {
            requireValidToolEnvelope(toolCallId, schemaVersion)
            requireValidTargetVersion(target, schemaVersion)
            requireValidAiBounds(bounds)
            require(latex.length in 1..MAX_AI_CONTENT_LENGTH) {
                "Equation latex length must be in 1..$MAX_AI_CONTENT_LENGTH, got ${latex.length}"
            }
        }
    }
}

/** Returns the target page for page-scoped calls, or `null` for [AiToolCall.CreatePage]. */
val AiToolCall.pageTargetOrNull: AiPageTarget?
    get() = when (this) {
        is AiToolCall.CreatePage -> null
        is AiToolCall.SetPageBackground -> target
        is AiToolCall.SetPageTitle -> target
        is AiToolCall.AddText -> target
        is AiToolCall.AddShape -> target
        is AiToolCall.AddEquation -> target
    }

/** Streamed events produced by an [AiProvider] during one Autopilot run. */
sealed interface AiStreamEvent {
    data class RunStarted(val runId: RunId) : AiStreamEvent
    data class Status(val message: String) : AiStreamEvent
    data class ToolCall(val call: AiToolCall) : AiStreamEvent
    data class Completed(val runId: RunId, val summary: String? = null) : AiStreamEvent
    data class Error(val kind: AiErrorKind, val message: String) : AiStreamEvent
}

/**
 * Uncommitted draft returned by Autopilot for explicit teacher review before writing any ops.
 * No board mutation occurs until [AcceptAiDraftUseCase] runs (ADR 0002, ADR 0017).
 */
data class AiDraft(
    val runId: RunId,
    val boardId: BoardId,
    val prompt: String,
    val toolCalls: List<AiToolCall>,
    val summary: String? = null,
)

/**
 * Pure-Kotlin port implemented by `core:ai` to reach `backend/agent-gateway` (ADR 0003, ADR 0017).
 */
interface AiProvider {
    /** Whether a gateway endpoint is configured in this build/runtime. */
    val isConfigured: Boolean

    /** Streams progress, validated [AiToolCall]s, completion, or typed errors for [request]. */
    fun streamRun(request: AiRunRequest): Flow<AiStreamEvent>
}

private fun defaultVersionFor(target: AiPageTarget): String = when (target) {
    is AiPageTarget.Existing -> AGENT_TOOLS_SCHEMA_VERSION
    is AiPageTarget.Temp -> AGENT_TOOLS_SCHEMA_VERSION_1_1
}

private fun requireValidTargetVersion(target: AiPageTarget, schemaVersion: String) {
    require(target !is AiPageTarget.Temp || schemaVersion == AGENT_TOOLS_SCHEMA_VERSION_1_1) {
        "tempPageId target '${target.rawId}' requires agent-tools schemaVersion '$AGENT_TOOLS_SCHEMA_VERSION_1_1'"
    }
}

private fun requireValidToolEnvelope(toolCallId: String, schemaVersion: String) {
    require(schemaVersion in SUPPORTED_AGENT_TOOLS_SCHEMA_VERSIONS) {
        "Unsupported agent-tools schemaVersion '$schemaVersion'"
    }
    require(TOOL_CALL_ID_REGEX.matches(toolCallId)) { "Invalid toolCallId: $toolCallId" }
}

private fun requireValidAiBounds(bounds: Bounds) {
    require(bounds.x in 0.0..Page.WIDTH) { "Bounds x out of 0..${Page.WIDTH}: ${bounds.x}" }
    require(bounds.y in 0.0..Page.HEIGHT) { "Bounds y out of 0..${Page.HEIGHT}: ${bounds.y}" }
    require(bounds.w in 0.0..Page.WIDTH) { "Bounds w out of 0..${Page.WIDTH}: ${bounds.w}" }
    require(bounds.h in 0.0..Page.HEIGHT) { "Bounds h out of 0..${Page.HEIGHT}: ${bounds.h}" }
}

private fun requireValidAiTitle(title: String) {
    require(title.length in 1..MAX_AI_TITLE_LENGTH && BOARD_TITLE_REGEX.matches(title)) {
        "Invalid agent tool title: length=${title.length}"
    }
}
