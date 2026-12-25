package com.chalkmate.feature.autopilot.api

import com.chalkmate.core.domain.api.AiDraft
import com.chalkmate.core.domain.api.AiErrorKind
import com.chalkmate.core.domain.api.AiToolCall

/** Lifecycle phase for the Autopilot draft-and-review flow (ADR 0017). */
enum class AutopilotPhase {
    IDLE,
    STREAMING,
    PREVIEW,
    APPLYING,
    APPLIED,
    ERROR,
}

/** Human-readable preview row representing one proposed [AiToolCall] before board commit. */
data class AutopilotDraftItem(val toolCallId: String, val kind: AutopilotDraftKind, val detail: String)

/** Categorized preview icon/label kind for [AutopilotDraftItem]. */
enum class AutopilotDraftKind {
    CREATE_PAGE,
    SET_BACKGROUND,
    SET_TITLE,
    ADD_TEXT,
    ADD_SHAPE,
    ADD_EQUATION,
}

/** Immutable UI state emitted by [AutopilotViewModel] to the stateless [AutopilotScreen]. */
data class AutopilotUiState(
    val isConfigured: Boolean = false,
    val prompt: String = "",
    val phase: AutopilotPhase = AutopilotPhase.IDLE,
    val statusMessage: String? = null,
    val errorKind: AiErrorKind? = null,
    val errorMessage: String? = null,
    val draft: AiDraft? = null,
    val previewItems: List<AutopilotDraftItem> = emptyList(),
) {
    /** Whether the teacher can start a new draft request. */
    val canGenerate: Boolean
        get() = isConfigured &&
            prompt.isNotBlank() &&
            phase != AutopilotPhase.STREAMING &&
            phase != AutopilotPhase.APPLYING
}

internal fun AiToolCall.toDraftItem(): AutopilotDraftItem = when (this) {
    is AiToolCall.CreatePage -> AutopilotDraftItem(
        toolCallId = toolCallId,
        kind = AutopilotDraftKind.CREATE_PAGE,
        detail = listOfNotNull(background.name.lowercase(), title).joinToString(" · "),
    )

    is AiToolCall.SetPageBackground -> AutopilotDraftItem(
        toolCallId = toolCallId,
        kind = AutopilotDraftKind.SET_BACKGROUND,
        detail = background.name.lowercase(),
    )

    is AiToolCall.SetPageTitle -> AutopilotDraftItem(
        toolCallId = toolCallId,
        kind = AutopilotDraftKind.SET_TITLE,
        detail = title ?: "Untitled",
    )

    is AiToolCall.AddText -> AutopilotDraftItem(
        toolCallId = toolCallId,
        kind = AutopilotDraftKind.ADD_TEXT,
        detail = text.lineSequence().firstOrNull()?.take(PREVIEW_DETAIL_MAX_CHARS).orEmpty(),
    )

    is AiToolCall.AddShape -> AutopilotDraftItem(
        toolCallId = toolCallId,
        kind = AutopilotDraftKind.ADD_SHAPE,
        detail = shape.name.lowercase(),
    )

    is AiToolCall.AddEquation -> AutopilotDraftItem(
        toolCallId = toolCallId,
        kind = AutopilotDraftKind.ADD_EQUATION,
        detail = latex.take(PREVIEW_DETAIL_MAX_CHARS),
    )
}

private const val PREVIEW_DETAIL_MAX_CHARS = 80
