package com.chalkmate.core.ai.internal

import com.chalkmate.core.domain.api.AiBoardSnapshot
import com.chalkmate.core.domain.api.AiElementSummary
import com.chalkmate.core.domain.api.AiPageSnapshot
import com.chalkmate.core.domain.api.AiRunRequest
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.PageBackground
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class BoundsDto(val x: Double, val y: Double, val w: Double, val h: Double)

@Serializable
private data class ElementSummaryDto(
    val elementId: String,
    val kind: String,
    val bounds: BoundsDto,
    val label: String? = null,
)

@Serializable
private data class PageSnapshotDto(
    val pageId: String,
    val index: Int,
    val title: String? = null,
    val background: String,
    val elements: List<ElementSummaryDto>,
)

@Serializable
private data class BoardSnapshotDto(
    val boardId: String,
    val title: String? = null,
    val activePageId: String,
    val pages: List<PageSnapshotDto>,
)

@Serializable
private data class AgentRunRequestDto(
    val boardId: String,
    val activePageId: String,
    val prompt: String,
    val snapshot: BoardSnapshotDto,
    val maxToolCalls: Int,
)

/** Encodes a sanitized [AiRunRequest] into the JSON contract expected by `POST /v1/agent/run`. */
internal object AgentRequestSerializer {
    private val json = Json { encodeDefaults = true }

    fun encode(request: AiRunRequest): String = json.encodeToString(
        AgentRunRequestDto.serializer(),
        AgentRunRequestDto(
            boardId = request.boardId.value,
            activePageId = request.activePageId.value,
            prompt = request.prompt,
            snapshot = request.snapshot.toDto(),
            maxToolCalls = request.maxToolCalls,
        ),
    )

    private fun AiBoardSnapshot.toDto(): BoardSnapshotDto = BoardSnapshotDto(
        boardId = boardId.value,
        title = title,
        activePageId = activePageId.value,
        pages = pages.map { it.toDto() },
    )

    private fun AiPageSnapshot.toDto(): PageSnapshotDto = PageSnapshotDto(
        pageId = pageId.value,
        index = index,
        title = title,
        background = background.wireName(),
        elements = elements.map { it.toDto() },
    )

    private fun AiElementSummary.toDto(): ElementSummaryDto = ElementSummaryDto(
        elementId = elementId.value,
        kind = kind,
        bounds = bounds.toDto(),
        label = label,
    )

    private fun Bounds.toDto(): BoundsDto = BoundsDto(x = x, y = y, w = w, h = h)

    private fun PageBackground.wireName(): String = when (this) {
        PageBackground.PLAIN -> "plain"
        PageBackground.RULED -> "ruled"
        PageBackground.GRID -> "grid"
        PageBackground.DOTS -> "dots"
    }
}
