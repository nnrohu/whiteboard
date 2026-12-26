package com.chalkmate.feature.autopilot.api

import com.chalkmate.core.domain.api.AiDraft
import com.chalkmate.core.domain.api.AiErrorKind
import com.chalkmate.core.domain.api.AiPageTarget
import com.chalkmate.core.domain.api.AiToolCall
import com.chalkmate.core.domain.api.pageTargetOrNull
import com.chalkmate.core.model.PageId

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
data class AutopilotDraftItem(
    val toolCallId: String,
    val kind: AutopilotDraftKind,
    val detail: String,
    val pageKey: String = DEFAULT_PAGE_KEY,
    val pageLabel: String? = null,
    val isNewPage: Boolean = false,
    val createsTempPageId: String? = null,
    val dependsOnTempPageId: String? = null,
)

/** Proposed changes grouped by their target page (`S19-05`, ADR 0019). */
data class AutopilotPreviewGroup(
    val key: String,
    val label: String?,
    val isNewPage: Boolean,
    val items: List<AutopilotDraftItem>,
)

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
    val selectedToolCallIds: Set<String> = previewItems.mapTo(linkedSetOf()) { it.toolCallId },
    val appliedFirstCreatedPageId: PageId? = null,
) {
    /** Whether the teacher can start a new draft request. */
    val canGenerate: Boolean
        get() = isConfigured &&
            prompt.isNotBlank() &&
            phase != AutopilotPhase.STREAMING &&
            phase != AutopilotPhase.APPLYING

    /** Number of currently checked preview rows. */
    val selectedCount: Int
        get() = previewItems.count { it.toolCallId in selectedToolCallIds }

    /** Whether **Accept & apply** can commit at least one selected change. */
    val canAccept: Boolean
        get() = phase == AutopilotPhase.PREVIEW && selectedCount > 0
}

internal fun formatExistingPageLabel(pageIndex: Int, title: String?): String {
    val base = "Page ${pageIndex + 1}"
    val cleanTitle = title?.trim()?.takeIf(String::isNotEmpty)
    return if (cleanTitle != null) "$base: $cleanTitle" else base
}

internal fun buildDraftItems(
    calls: List<AiToolCall>,
    activePageId: PageId?,
    existingPageLabels: Map<PageId, String> = emptyMap(),
): List<AutopilotDraftItem> {
    val newPageLabels = mutableMapOf<String, String>()
    return calls.map { call ->
        if (call is AiToolCall.CreatePage) {
            val label = call.title ?: call.background.name.lowercase()
            val tempKey = call.tempPageId?.value
            if (tempKey != null) {
                newPageLabels[tempKey] = label
            }
            call.toDraftItem(
                pageKey = tempKey ?: "new_${call.toolCallId}",
                pageLabel = label,
                isNewPage = true,
                createsTempPageId = tempKey,
                dependsOnTempPageId = null,
            )
        } else {
            val target = call.pageTargetOrNull
            when (target) {
                is AiPageTarget.Temp -> call.toDraftItem(
                    pageKey = target.tempPageId.value,
                    pageLabel = newPageLabels[target.tempPageId.value],
                    isNewPage = true,
                    createsTempPageId = null,
                    dependsOnTempPageId = target.tempPageId.value,
                )

                is AiPageTarget.Existing -> call.toDraftItem(
                    pageKey = target.pageId.value,
                    pageLabel = if (target.pageId == activePageId) {
                        null
                    } else {
                        existingPageLabels[target.pageId] ?: target.pageId.value
                    },
                    isNewPage = false,
                    createsTempPageId = null,
                    dependsOnTempPageId = null,
                )

                null -> call.toDraftItem(
                    pageKey = DEFAULT_PAGE_KEY,
                    pageLabel = null,
                    isNewPage = false,
                    createsTempPageId = null,
                    dependsOnTempPageId = null,
                )
            }
        }
    }
}

internal fun groupDraftItems(items: List<AutopilotDraftItem>): List<AutopilotPreviewGroup> {
    val ordered = LinkedHashMap<String, MutableList<AutopilotDraftItem>>()
    items.forEach { item ->
        ordered.getOrPut(item.pageKey) { mutableListOf() }.add(item)
    }
    return ordered.map { (key, groupItems) ->
        val headerItem = groupItems.firstOrNull { it.isNewPage && it.pageLabel != null } ?: groupItems.first()
        AutopilotPreviewGroup(
            key = key,
            label = headerItem.pageLabel,
            isNewPage = groupItems.any { it.isNewPage },
            items = groupItems,
        )
    }
}

internal fun AiToolCall.toDraftItem(
    pageKey: String = DEFAULT_PAGE_KEY,
    pageLabel: String? = null,
    isNewPage: Boolean = false,
    createsTempPageId: String? = null,
    dependsOnTempPageId: String? = null,
): AutopilotDraftItem {
    val (kind, detail) = when (this) {
        is AiToolCall.CreatePage ->
            AutopilotDraftKind.CREATE_PAGE to
                listOfNotNull(background.name.lowercase(), title).joinToString(" · ")

        is AiToolCall.SetPageBackground -> AutopilotDraftKind.SET_BACKGROUND to background.name.lowercase()

        is AiToolCall.SetPageTitle -> AutopilotDraftKind.SET_TITLE to (title ?: "Untitled")

        is AiToolCall.AddText ->
            AutopilotDraftKind.ADD_TEXT to
                text.lineSequence().firstOrNull()?.take(PREVIEW_DETAIL_MAX_CHARS).orEmpty()

        is AiToolCall.AddShape -> AutopilotDraftKind.ADD_SHAPE to shape.name.lowercase()

        is AiToolCall.AddEquation -> AutopilotDraftKind.ADD_EQUATION to latex.take(PREVIEW_DETAIL_MAX_CHARS)
    }
    return AutopilotDraftItem(
        toolCallId = toolCallId,
        kind = kind,
        detail = detail,
        pageKey = pageKey,
        pageLabel = pageLabel,
        isNewPage = isNewPage,
        createsTempPageId = createsTempPageId,
        dependsOnTempPageId = dependsOnTempPageId,
    )
}

internal const val DEFAULT_PAGE_KEY = "current_page"
private const val PREVIEW_DETAIL_MAX_CHARS = 80
