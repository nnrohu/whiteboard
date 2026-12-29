package com.chalkmate.feature.autopilot.api

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.AcceptAiDraftUseCase
import com.chalkmate.core.domain.api.AiDraft
import com.chalkmate.core.domain.api.AiErrorKind
import com.chalkmate.core.domain.api.AiStreamEvent
import com.chalkmate.core.domain.api.AiToolCall
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.GatewayEndpointRepository
import com.chalkmate.core.domain.api.GenerateLessonPlanUseCase
import com.chalkmate.core.domain.api.MAX_AI_PROMPT_LENGTH
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.feature.autopilot.internal.AutopilotViewModelDependencies
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Coordinates the Autopilot Draft -> Preview -> Accept/Discard lifecycle (ADR 0003, ADR 0017).
 * Never mutates the board while streaming or previewing; only [onAcceptAndApply] commits ops.
 */
@HiltViewModel
class AutopilotViewModel internal constructor(
    private val generateLessonPlan: GenerateLessonPlanUseCase,
    private val acceptAiDraft: AcceptAiDraftUseCase,
    private val dispatchers: DispatcherProvider,
    private val gatewayEndpointRepository: GatewayEndpointRepository? = null,
    private val boardReader: BoardReader? = null,
) : ViewModel() {
    @Inject
    internal constructor(dependencies: AutopilotViewModelDependencies) : this(
        generateLessonPlan = dependencies.generateLessonPlan,
        acceptAiDraft = dependencies.acceptAiDraft,
        dispatchers = dependencies.dispatchers,
        gatewayEndpointRepository = dependencies.gatewayEndpointRepository,
        boardReader = dependencies.boardReader,
    )

    private val _uiState = MutableStateFlow(AutopilotUiState(isConfigured = generateLessonPlan.isConfigured()))
    val uiState: StateFlow<AutopilotUiState> = _uiState.asStateFlow()

    init {
        gatewayEndpointRepository?.let { repository ->
            viewModelScope.launch {
                repository.observeBaseUrl().collect { url ->
                    val configured = !url.isNullOrBlank() || generateLessonPlan.isConfigured()
                    _uiState.update { it.copy(isConfigured = configured) }
                }
            }
        }
    }

    private var boardId: BoardId? = null
    private var activePageId: PageId? = null
    private var streamJob: Job? = null
    private var pageLabelsById: Map<PageId, String> = emptyMap()
    private var appliedInitialPrompt: String? = null

    fun bindBoard(boardId: BoardId, activePageId: PageId) {
        this.boardId = boardId
        this.activePageId = activePageId
        val reader = boardReader ?: return
        viewModelScope.launch {
            val labels = withContext(dispatchers.io) {
                reader.getBoard(boardId)?.pages?.mapIndexed { index, page ->
                    page.id to formatExistingPageLabel(index, page.title)
                }?.toMap().orEmpty()
            }
            pageLabelsById = labels
        }
    }

    /** Pre-fills [prompt] once when arriving from another screen (zero auto-send). */
    fun applyInitialPromptIfEmpty(prompt: String?) {
        val cleaned = prompt?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (appliedInitialPrompt != cleaned && _uiState.value.prompt.isBlank()) {
            appliedInitialPrompt = cleaned
            onPromptChanged(cleaned)
        }
    }

    /** Pre-fills [prompt] from a starter chip without auto-sending to the gateway. */
    fun onStarterPromptSelected(prompt: String) = onPromptChanged(prompt)

    /** Re-runs generation with the current prompt from preview or error state. */
    fun onRegenerate() = onGenerate()

    fun onPromptChanged(next: String) {
        val bounded = next.take(MAX_AI_PROMPT_LENGTH)
        _uiState.update { state ->
            state.copy(
                prompt = bounded,
                errorKind = if (state.phase == AutopilotPhase.ERROR) null else state.errorKind,
                errorMessage = if (state.phase == AutopilotPhase.ERROR) null else state.errorMessage,
                phase = if (state.phase == AutopilotPhase.ERROR) AutopilotPhase.IDLE else state.phase,
            )
        }
    }

    fun onGenerate() {
        val targetBoardId = boardId
        val targetPageId = activePageId
        val prompt = _uiState.value.prompt.trim()
        val hasTargets = targetBoardId != null && targetPageId != null
        if (hasTargets && _uiState.value.isConfigured && prompt.isNotEmpty()) {
            streamJob?.cancel()
            _uiState.update {
                it.copy(
                    phase = AutopilotPhase.STREAMING,
                    statusMessage = null,
                    errorKind = null,
                    errorMessage = null,
                    draft = null,
                    previewItems = emptyList(),
                    selectedToolCallIds = emptySet(),
                    appliedFirstCreatedPageId = null,
                )
            }
            streamJob = viewModelScope.launch {
                collectStream(targetBoardId, targetPageId, prompt)
            }
        }
    }

    fun onCancel() {
        streamJob?.cancel()
        streamJob = null
        _uiState.update {
            it.copy(
                phase = AutopilotPhase.IDLE,
                statusMessage = null,
                draft = null,
                previewItems = emptyList(),
                selectedToolCallIds = emptySet(),
                appliedFirstCreatedPageId = null,
            )
        }
    }

    fun onDiscard() {
        streamJob?.cancel()
        streamJob = null
        _uiState.update {
            it.copy(
                phase = AutopilotPhase.IDLE,
                statusMessage = null,
                errorKind = null,
                errorMessage = null,
                draft = null,
                previewItems = emptyList(),
                selectedToolCallIds = emptySet(),
                appliedFirstCreatedPageId = null,
            )
        }
    }

    fun onToggleItem(toolCallId: String) {
        _uiState.update { state ->
            val items = state.previewItems
            val target = items.firstOrNull { it.toolCallId == toolCallId } ?: return@update state
            val next = state.selectedToolCallIds.toMutableSet()
            if (toolCallId in next) {
                next.remove(toolCallId)
                val tempPage = target.createsTempPageId
                if (tempPage != null) {
                    items.filter { it.dependsOnTempPageId == tempPage }.forEach { next.remove(it.toolCallId) }
                }
            } else {
                val parentTemp = target.dependsOnTempPageId
                val parentSelected = parentTemp == null || items.any {
                    it.createsTempPageId == parentTemp && it.toolCallId in next
                }
                if (parentSelected) {
                    next.add(toolCallId)
                }
            }
            state.copy(selectedToolCallIds = next)
        }
    }

    fun onAcceptAndApply() {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (state.phase != AutopilotPhase.PREVIEW || state.selectedCount == 0) return
        val selectedIds = state.selectedToolCallIds
        _uiState.update { it.copy(phase = AutopilotPhase.APPLYING, errorKind = null, errorMessage = null) }
        viewModelScope.launch {
            try {
                val ops = withContext(dispatchers.io) { acceptAiDraft(draft, selectedToolCallIds = selectedIds) }
                val firstCreatedPageId = ops.firstOrNull { it is CanvasOp.CreatePage }
                    ?.let { (it as CanvasOp.CreatePage).pageId }
                _uiState.update {
                    it.copy(
                        phase = AutopilotPhase.APPLIED,
                        statusMessage = null,
                        appliedFirstCreatedPageId = firstCreatedPageId,
                    )
                }
            } catch (exc: CancellationException) {
                throw exc
            } catch (exc: IllegalArgumentException) {
                _uiState.update {
                    it.copy(
                        phase = AutopilotPhase.ERROR,
                        errorKind = AiErrorKind.INVALID_RESPONSE,
                        errorMessage = exc.message ?: "Unable to apply proposed changes.",
                    )
                }
            } catch (exc: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        phase = AutopilotPhase.ERROR,
                        errorKind = AiErrorKind.SERVER_ERROR,
                        errorMessage = exc.message ?: "Unable to apply proposed changes.",
                    )
                }
            }
        }
    }

    private suspend fun collectStream(targetBoardId: BoardId, targetPageId: PageId, prompt: String) {
        var activeRunId: RunId? = null
        val toolCalls = mutableListOf<AiToolCall>()
        generateLessonPlan(targetBoardId, targetPageId, prompt).collect { event ->
            when (event) {
                is AiStreamEvent.RunStarted -> activeRunId = event.runId

                is AiStreamEvent.Status -> _uiState.update { it.copy(statusMessage = event.message) }

                is AiStreamEvent.ToolCall -> {
                    toolCalls.add(event.call)
                    _uiState.update { state ->
                        state.copy(
                            previewItems = buildDraftItems(toolCalls, targetPageId, pageLabelsById),
                            selectedToolCallIds = state.selectedToolCallIds + event.call.toolCallId,
                        )
                    }
                }

                is AiStreamEvent.Completed -> {
                    val runId = activeRunId ?: event.runId
                    val draft = AiDraft(
                        runId = runId,
                        boardId = targetBoardId,
                        prompt = prompt,
                        toolCalls = toolCalls.toList(),
                        summary = event.summary,
                    )
                    _uiState.update { state ->
                        val items = buildDraftItems(toolCalls, targetPageId, pageLabelsById)
                        state.copy(
                            phase = AutopilotPhase.PREVIEW,
                            statusMessage = event.summary,
                            draft = draft,
                            previewItems = items,
                            selectedToolCallIds = state.selectedToolCallIds.ifEmpty {
                                items.mapTo(linkedSetOf()) { it.toolCallId }
                            },
                        )
                    }
                }

                is AiStreamEvent.Error -> _uiState.update {
                    it.copy(
                        phase = AutopilotPhase.ERROR,
                        statusMessage = null,
                        errorKind = event.kind,
                        errorMessage = event.message,
                        draft = null,
                        previewItems = emptyList(),
                        selectedToolCallIds = emptySet(),
                    )
                }
            }
        }
    }
}
