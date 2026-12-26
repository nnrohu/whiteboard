package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Validates the board and prompt, builds a sanitized [AiBoardSnapshot], and streams an Autopilot
 * draft from [aiProvider] without writing to the board (ADR 0003, ADR 0017).
 */
class GenerateLessonPlanUseCase(private val boardReader: BoardReader, private val aiProvider: AiProvider) {
    /** Whether the backing [AiProvider] has a configured gateway endpoint. */
    fun isConfigured(): Boolean = aiProvider.isConfigured

    /** Streams [AiStreamEvent]s for [rawPrompt] against [boardId] / [activePageId]. */
    operator fun invoke(
        boardId: BoardId,
        activePageId: PageId,
        rawPrompt: String,
        maxToolCalls: Int = DEFAULT_MAX_TOOL_CALLS,
    ): Flow<AiStreamEvent> = flow {
        val prompt = rawPrompt.trim()
        val requestOrError = buildRequest(boardId, activePageId, prompt, maxToolCalls)
        if (requestOrError.isFailure) {
            val error = requestOrError.exceptionOrNull()
            val kind = if (error is AiRunException) error.kind else AiErrorKind.INVALID_RESPONSE
            emit(AiStreamEvent.Error(kind, error?.message ?: "Unable to start Autopilot"))
        } else {
            aiProvider.streamRun(requestOrError.getOrThrow()).collect { event -> emit(event) }
        }
    }

    private suspend fun buildRequest(
        boardId: BoardId,
        activePageId: PageId,
        prompt: String,
        maxToolCalls: Int,
    ): Result<AiRunRequest> = when {
        !aiProvider.isConfigured -> Result.failure(
            AiRunException(AiErrorKind.UNCONFIGURED, "Autopilot gateway is not configured."),
        )

        prompt.isEmpty() || prompt.length > MAX_AI_PROMPT_LENGTH -> Result.failure(
            AiRunException(
                AiErrorKind.INVALID_RESPONSE,
                "Prompt must be between 1 and $MAX_AI_PROMPT_LENGTH characters.",
            ),
        )

        else -> runCatching {
            val board = requireNotNull(boardReader.getBoard(boardId)) {
                "Board ${boardId.value} does not exist"
            }
            AiRunRequest(
                boardId = boardId,
                activePageId = activePageId,
                prompt = prompt,
                snapshot = board.toAiSnapshot(activePageId),
                maxToolCalls = maxToolCalls,
            )
        }
    }
}

/**
 * Commits a teacher-accepted [AiDraft] as `Author.Ai(runId)` [CanvasOp]s via [OpLogWriter.appendAll]
 * inside one atomic transaction (ADR 0002, ADR 0017).
 *
 * Unknown page references are rejected before writing anything. No-op `set_page_background` and
 * `set_page_title` calls are omitted.
 */
class AcceptAiDraftUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /**
     * Converts [draft] (optionally filtered to [selectedToolCallIds], preserving draft order) into
     * validated `Author.Ai(draft.runId)` ops and commits them atomically. Resolves `agent-tools`
     * `1.1` [TempPageId] values sequentially to freshly generated [PageId]s (ADR 0019).
     * Returns an empty list when no ops remain to apply.
     */
    suspend operator fun invoke(draft: AiDraft, selectedToolCallIds: Set<String>? = null): List<CanvasOp> {
        val activeCalls = if (selectedToolCallIds == null) {
            draft.toolCalls
        } else {
            draft.toolCalls.filter { it.toolCallId in selectedToolCallIds }
        }
        if (activeCalls.isEmpty()) return emptyList()
        val board = requireNotNull(boardReader.getBoard(draft.boardId)) {
            "Board ${draft.boardId.value} does not exist"
        }
        val state = DraftApplyState(
            boardId = draft.boardId,
            author = Author.Ai(draft.runId),
            createdAt = clock.now(),
            nextPageIndex = board.pages.size,
            knownPageIds = board.pages.map(Page::id).toMutableSet(),
            backgrounds = board.pages.associate { it.id to it.background }.toMutableMap(),
            titles = board.pages.associate { it.id to it.title }.toMutableMap(),
        )
        val rawOps = activeCalls.mapNotNull { call -> state.toOpOrNull(call, idGenerator) }
        val ops = groupContiguousAiElementAdds(rawOps, idGenerator)
        if (ops.isNotEmpty()) {
            opLogWriter.appendAll(ops)
        }
        return ops
    }
}

private class DraftApplyState(
    val boardId: BoardId,
    val author: Author.Ai,
    val createdAt: Instant,
    var nextPageIndex: Int,
    val knownPageIds: MutableSet<PageId>,
    val backgrounds: MutableMap<PageId, PageBackground>,
    val titles: MutableMap<PageId, String?>,
    val resolvedTempPages: MutableMap<TempPageId, PageId> = mutableMapOf(),
) {
    fun toOpOrNull(call: AiToolCall, idGenerator: IdGenerator): CanvasOp? = when (call) {
        is AiToolCall.CreatePage -> createPageOp(call, idGenerator)

        is AiToolCall.SetPageBackground -> setBackgroundOp(call, idGenerator)

        is AiToolCall.SetPageTitle -> setTitleOp(call, idGenerator)

        is AiToolCall.AddText -> addElementOp(
            pageId = resolveTarget(call.target),
            element = Element.Text(idGenerator.nextElementId(), call.bounds, call.text, call.style),
            idGenerator = idGenerator,
        )

        is AiToolCall.AddShape -> addElementOp(
            pageId = resolveTarget(call.target),
            element = Element.Shape(idGenerator.nextElementId(), call.bounds, call.shape, call.style),
            idGenerator = idGenerator,
        )

        is AiToolCall.AddEquation -> addElementOp(
            pageId = resolveTarget(call.target),
            element = Element.Equation(idGenerator.nextElementId(), call.bounds, call.latex, call.style),
            idGenerator = idGenerator,
        )
    }

    private fun createPageOp(call: AiToolCall.CreatePage, idGenerator: IdGenerator): CanvasOp.CreatePage {
        val tempId = call.tempPageId
        if (tempId != null) {
            require(tempId !in resolvedTempPages) {
                "Duplicate tempPageId '${tempId.value}' in AI draft"
            }
        }
        val pageId = idGenerator.nextPageId()
        if (tempId != null) {
            resolvedTempPages[tempId] = pageId
        }
        knownPageIds.add(pageId)
        backgrounds[pageId] = call.background
        titles[pageId] = call.title
        return CanvasOp.CreatePage(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = author,
            page = PageSpec(index = nextPageIndex++, background = call.background, title = call.title),
            createdAt = createdAt,
        )
    }

    private fun setBackgroundOp(
        call: AiToolCall.SetPageBackground,
        idGenerator: IdGenerator,
    ): CanvasOp.SetPageBackground? {
        val pageId = resolveTarget(call.target)
        return if (backgrounds[pageId] == call.background) {
            null
        } else {
            backgrounds[pageId] = call.background
            CanvasOp.SetPageBackground(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = author,
                background = call.background,
                createdAt = createdAt,
            )
        }
    }

    private fun setTitleOp(call: AiToolCall.SetPageTitle, idGenerator: IdGenerator): CanvasOp.SetPageTitle? {
        val pageId = resolveTarget(call.target)
        return if (titles[pageId] == call.title) {
            null
        } else {
            titles[pageId] = call.title
            CanvasOp.SetPageTitle(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = author,
                title = call.title,
                createdAt = createdAt,
            )
        }
    }

    private fun addElementOp(pageId: PageId, element: Element, idGenerator: IdGenerator): CanvasOp.AddElement =
        CanvasOp.AddElement(
            opId = idGenerator.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = author,
            element = element,
            createdAt = createdAt,
        )

    private fun resolveTarget(target: AiPageTarget): PageId = when (target) {
        is AiPageTarget.Existing -> {
            require(target.pageId in knownPageIds) {
                "Page ${target.pageId.value} does not exist on board ${boardId.value}"
            }
            target.pageId
        }

        is AiPageTarget.Temp -> {
            requireNotNull(resolvedTempPages[target.tempPageId]) {
                "Unknown or forward tempPageId '${target.tempPageId.value}' in AI draft"
            }
        }
    }
}

/**
 * Assigns a shared `groupId` (`canvas-ops` 1.1) to each contiguous run of two or more
 * `AddElement` ops targeting the same page so a teacher can undo an accepted AI draft batch in
 * one tap while strictly honoring ADR 0008 G8 (one page per group) and `1.3`/`1.4` op schemas.
 */
private fun groupContiguousAiElementAdds(ops: List<CanvasOp>, idGenerator: IdGenerator): List<CanvasOp> {
    if (ops.size < 2) return ops
    val result = ArrayList<CanvasOp>(ops.size)
    var index = 0
    while (index < ops.size) {
        val current = ops[index]
        if (current !is CanvasOp.AddElement) {
            result.add(current)
            index += 1
            continue
        }
        var end = index + 1
        while (end < ops.size) {
            val next = ops[end]
            if (next is CanvasOp.AddElement && next.pageId == current.pageId) {
                end += 1
            } else {
                break
            }
        }
        if (end - index >= 2) {
            val groupId = idGenerator.nextGroupId()
            for (cursor in index until end) {
                val add = ops[cursor] as CanvasOp.AddElement
                result.add(
                    CanvasOp.AddElement(
                        opId = add.opId,
                        boardId = add.boardId,
                        pageId = add.pageId,
                        author = add.author,
                        element = add.element,
                        createdAt = add.createdAt,
                        groupId = groupId,
                    ),
                )
            }
        } else {
            result.add(current)
        }
        index = end
    }
    return result
}
