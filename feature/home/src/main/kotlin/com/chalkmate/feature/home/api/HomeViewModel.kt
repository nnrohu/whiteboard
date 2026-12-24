package com.chalkmate.feature.home.api

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.BoardSortOrder
import com.chalkmate.core.domain.api.BoardSummary
import com.chalkmate.core.domain.api.BoardTemplate
import com.chalkmate.core.domain.api.BoardThumbnailProvider
import com.chalkmate.core.domain.api.BoardTitleFormatter
import com.chalkmate.core.domain.api.CopyBoardTagsUseCase
import com.chalkmate.core.domain.api.CreateBoardFromTemplateUseCase
import com.chalkmate.core.domain.api.CreateBoardUseCase
import com.chalkmate.core.domain.api.DeleteBoardUseCase
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.DuplicateBoardUseCase
import com.chalkmate.core.domain.api.FilterBoardsByTag
import com.chalkmate.core.domain.api.ImportBoardBackupUseCase
import com.chalkmate.core.domain.api.MAX_TAGS_PER_BOARD
import com.chalkmate.core.domain.api.MAX_TAG_LENGTH
import com.chalkmate.core.domain.api.ObserveBoardSummariesUseCase
import com.chalkmate.core.domain.api.RenameBoardUseCase
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.SetBoardTagsUseCase
import com.chalkmate.core.domain.api.requireValidBoardTag
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.feature.home.internal.HomeEditedTimestampFormatter
import com.chalkmate.feature.home.internal.HomeViewModelDependencies
import com.chalkmate.feature.home.internal.truncateToCodePoints
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.time.Clock

/**
 * State holder for the boards home screen (`S3-11`, `H1`–`H5`, `BH1`–`BH5`, `F9`).
 *
 * Reads strictly from [ObserveBoardSummariesUseCase] — never decodes full board op logs.
 */
@HiltViewModel
@Suppress("TooManyFunctions", "LongParameterList")
class HomeViewModel(
    private val observeBoardSummaries: ObserveBoardSummariesUseCase,
    private val createBoard: CreateBoardUseCase,
    private val renameBoard: RenameBoardUseCase,
    private val deleteBoard: DeleteBoardUseCase,
    private val boardTitleFormatter: BoardTitleFormatter,
    private val clock: Clock,
    dispatchers: DispatcherProvider,
    private val timestampFormatter:
    (lastChangedAt: kotlin.time.Instant, now: kotlin.time.Instant) -> Pair<Boolean, String> =
        defaultEditedFormatter,
    private val sessionSettingsRepository: SessionSettingsRepository? = null,
    private val importBoardBackup: ImportBoardBackupUseCase? = null,
    private val createBoardFromTemplate: CreateBoardFromTemplateUseCase? = null,
    private val duplicateBoard: DuplicateBoardUseCase? = null,
    private val thumbnailProvider: BoardThumbnailProvider? = null,
    private val setBoardTags: SetBoardTagsUseCase? = null,
    private val copyBoardTags: CopyBoardTagsUseCase? = null,
) : ViewModel(CoroutineScope(SupervisorJob() + dispatchers.main)) {

    @Inject
    internal constructor(dependencies: HomeViewModelDependencies) : this(
        observeBoardSummaries = dependencies.observeBoardSummaries,
        createBoard = dependencies.createBoard,
        renameBoard = dependencies.renameBoard,
        deleteBoard = dependencies.deleteBoard,
        boardTitleFormatter = dependencies.boardTitleFormatter,
        clock = dependencies.clock,
        dispatchers = dependencies.dispatchers,
        sessionSettingsRepository = dependencies.sessionSettingsRepository,
        importBoardBackup = dependencies.importBoardBackup,
        createBoardFromTemplate = dependencies.createBoardFromTemplate,
        duplicateBoard = dependencies.duplicateBoard,
        thumbnailProvider = dependencies.thumbnailProvider,
        setBoardTags = dependencies.setBoardTags,
        copyBoardTags = dependencies.copyBoardTags,
    )

    private val ioDispatcher = dispatchers.io
    private val summaryStamps = mutableMapOf<BoardId, kotlin.time.Instant>()
    private val requestedThumbnailStamps = mutableMapOf<BoardId, kotlin.time.Instant>()
    private var boardTagsById: Map<BoardId, Set<String>> = emptyMap()
    private var lastSummaries: List<BoardSummary> = emptyList()

    private val _uiState = MutableStateFlow(HomeUiState())

    /** Observable state for [HomeScreen]. */
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeBoardSummaries().collect { summaries ->
                lastSummaries = summaries
                val now = clock.now()
                val liveIds = summaries.mapTo(HashSet()) { it.id }
                summaryStamps.keys.retainAll(liveIds)
                requestedThumbnailStamps.keys.retainAll(liveIds)
                summaries.forEach { summary -> summaryStamps[summary.id] = summary.lastChangedAt }
                publishItemsAndTags(summaries, now)
            }
        }
        sessionSettingsRepository?.let { repo ->
            viewModelScope.launch {
                repo.observeSettings().collect { settings ->
                    if (settings.boardTags != boardTagsById) {
                        boardTagsById = settings.boardTags
                        if (lastSummaries.isNotEmpty()) publishItemsAndTags(lastSummaries, clock.now())
                    }
                }
            }
        }
    }

    private fun publishItemsAndTags(summaries: List<BoardSummary>, now: kotlin.time.Instant) {
        val liveIds = summaries.mapTo(HashSet()) { it.id }
        val items = summaries.map { it.toHomeBoardItem(now) }
        val availableTags = FilterBoardsByTag.distinctTags(liveIds, boardTagsById)
        _uiState.update { state ->
            val prunedThumbnails = state.thumbnailsByBoardId.filterKeys { it in liveIds }
            val nextFilter = state.activeTagFilter?.takeIf { active ->
                availableTags.any { it.equals(active, ignoreCase = true) }
            }
            state.copy(
                items = items,
                isLoaded = true,
                thumbnailsByBoardId = prunedThumbnails,
                availableTags = availableTags,
                activeTagFilter = nextFilter,
            )
        }
    }

    /** Creates a new titled board and emits a navigation event to open its first page (`BH2`). */
    @Suppress("TooGenericExceptionCaught")
    fun onNewBoardClick() {
        if (_uiState.value.isCreatingBoard) return
        _uiState.update { it.copy(isCreatingBoard = true, lastActionFailed = false) }
        viewModelScope.launch {
            try {
                val background = sessionSettingsRepository?.getSettings()?.defaultPageBackground
                    ?: PageBackground.PLAIN
                val board = createBoard(background)
                val pageId = board.pages.firstOrNull()?.id
                _uiState.update {
                    it.copy(
                        isCreatingBoard = false,
                        openBoardEvent = HomeOpenBoardEvent(board.id, pageId),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isCreatingBoard = false, lastActionFailed = true) }
            }
        }
    }

    /** Requests opening [boardId] on its last viewed page (`H4`, `BH3`). */
    fun onBoardClick(boardId: BoardId) {
        _uiState.update { it.copy(openBoardEvent = HomeOpenBoardEvent(boardId)) }
    }

    /** Clears [HomeUiState.openBoardEvent] after the navigation host handles it. */
    fun onOpenBoardEventConsumed() {
        _uiState.update { it.copy(openBoardEvent = null) }
    }

    /** Opens the rename dialog pre-filled with the board's displayed title (`BH4`). */
    fun onOpenRename(boardId: BoardId) {
        val item = _uiState.value.items.firstOrNull { it.id == boardId } ?: return
        _uiState.update {
            it.copy(
                renameDialog = RenameBoardDialogState(
                    boardId = item.id,
                    originalTitle = item.title,
                    draftTitle = item.title,
                ),
                lastActionFailed = false,
                focusReturnBoardId = null,
            )
        }
    }

    /** Updates the rename draft, cutting input at 80 Unicode code points (`BH4`, ADR 0009). */
    fun onRenameInputChanged(raw: String) {
        val singleLine = raw.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ')
        val truncated = truncateToCodePoints(singleLine)
        _uiState.update { state ->
            val dialog = state.renameDialog ?: return@update state
            state.copy(renameDialog = dialog.copy(draftTitle = truncated))
        }
    }

    /** Commits the trimmed rename title through `RenameBoardUseCase` (`BH4`). */
    @Suppress("TooGenericExceptionCaught")
    fun onConfirmRename() {
        val dialog = _uiState.value.renameDialog ?: return
        if (!dialog.canSave) return
        _uiState.update { it.copy(renameDialog = dialog.copy(isSaving = true), lastActionFailed = false) }
        viewModelScope.launch {
            try {
                renameBoard(dialog.boardId, dialog.draftTitle)
                _uiState.update {
                    it.copy(renameDialog = null, focusReturnBoardId = dialog.boardId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        renameDialog = dialog.copy(isSaving = false),
                        lastActionFailed = true,
                    )
                }
            }
        }
    }

    /** Dismisses the rename dialog without writing any op (`BH4`). */
    fun onDismissRename() {
        val boardId = _uiState.value.renameDialog?.boardId
        _uiState.update { it.copy(renameDialog = null, focusReturnBoardId = boardId) }
    }

    /** Opens the delete confirmation dialog for [boardId] (`BH5`). */
    fun onOpenDelete(boardId: BoardId) {
        val item = _uiState.value.items.firstOrNull { it.id == boardId } ?: return
        _uiState.update {
            it.copy(
                deleteDialog = DeleteBoardDialogState(
                    boardId = item.id,
                    title = item.title,
                    pageCount = item.pageCount,
                ),
                lastActionFailed = false,
                focusReturnBoardId = null,
            )
        }
    }

    /** Permanently deletes the board confirmed in [HomeUiState.deleteDialog] (`BH5`, `SV2`). */
    @Suppress("TooGenericExceptionCaught")
    fun onConfirmDelete() {
        val dialog = _uiState.value.deleteDialog ?: return
        if (dialog.isDeleting) return
        _uiState.update { it.copy(deleteDialog = dialog.copy(isDeleting = true), lastActionFailed = false) }
        viewModelScope.launch {
            try {
                deleteBoard(dialog.boardId)
                _uiState.update { it.copy(deleteDialog = null, focusReturnBoardId = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(deleteDialog = null, lastActionFailed = true, focusReturnBoardId = dialog.boardId)
                }
            }
        }
    }

    /** Dismisses the delete confirmation dialog without deleting anything (`BH5`). */
    fun onDismissDelete() {
        val boardId = _uiState.value.deleteDialog?.boardId
        _uiState.update { it.copy(deleteDialog = null, focusReturnBoardId = boardId) }
    }

    /** Clears the one-shot focus-return marker after the UI restores focus to the board item. */
    fun onFocusReturnConsumed() {
        _uiState.update { it.copy(focusReturnBoardId = null) }
    }

    /** Dismisses the generic error message. */
    fun onErrorDismissed() {
        _uiState.update { it.copy(lastActionFailed = false) }
    }

    /** Updates the case-insensitive board title search query (`HS1`). */
    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query.replace('\n', ' ').replace('\r', ' ')) }
    }

    /** Clears the active board title search query and any active tag filter (`HS1`, `HT2`). */
    fun onClearSearch() {
        _uiState.update { it.copy(searchQuery = "", activeTagFilter = null) }
    }

    /** Selects or clears the active Home tag filter chip (`HT2`). */
    fun onTagFilterSelected(tag: String?) {
        _uiState.update { it.copy(activeTagFilter = tag?.trim()?.ifEmpty { null }) }
    }

    /** Opens the Manage tags modal dialog for [boardId] (`HT2`). */
    fun onOpenManageTags(boardId: BoardId) {
        val state = _uiState.value
        val item = state.items.firstOrNull { it.id == boardId } ?: return
        _uiState.update {
            it.copy(
                manageTagsDialog = ManageTagsDialogState(
                    boardId = item.id,
                    boardTitle = item.title,
                    selectedTags = LinkedHashSet(item.tags),
                    availableTags = state.availableTags,
                ),
                lastActionFailed = false,
                focusReturnBoardId = null,
            )
        }
    }

    /** Updates the draft tag field in the Manage tags dialog (`HT2`). */
    fun onManageTagsDraftChanged(raw: String) {
        val sanitized = raw.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ')
        val tooLong = sanitized.trim().length > MAX_TAG_LENGTH
        _uiState.update { state ->
            val dialog = state.manageTagsDialog ?: return@update state
            state.copy(
                manageTagsDialog = dialog.copy(
                    draftTag = sanitized.take(MAX_TAG_LENGTH),
                    errorKind = if (tooLong) ManageTagsErrorKind.TOO_LONG else null,
                ),
            )
        }
    }

    /** Toggles [tag] inside the Manage tags dialog, enforcing max 5 tags per board (`HT2`). */
    fun onToggleTagInDialog(tag: String) {
        val key = tag.lowercase()
        _uiState.update { state ->
            val dialog = state.manageTagsDialog ?: return@update state
            val match = dialog.selectedTags.firstOrNull { it.lowercase() == key }
            val next = when {
                match != null -> dialog.copy(selectedTags = dialog.selectedTags - match, errorKind = null)

                dialog.selectedTags.size >= MAX_TAGS_PER_BOARD -> dialog.copy(
                    errorKind = ManageTagsErrorKind.MAX_TAGS_REACHED,
                )

                else -> dialog.copy(selectedTags = dialog.selectedTags + tag, errorKind = null)
            }
            state.copy(manageTagsDialog = next)
        }
    }

    /** Validates and adds the draft tag inside the Manage tags dialog (`HT2`). */
    fun onAddDraftTagInDialog() {
        _uiState.update { state ->
            val dialog = state.manageTagsDialog ?: return@update state
            state.copy(manageTagsDialog = applyDraftTagToDialog(dialog))
        }
    }

    /** Persists tags edited in the Manage tags dialog via [SetBoardTagsUseCase] (`HT2`). */
    @Suppress("TooGenericExceptionCaught")
    fun onSaveManageTags() {
        val dialog = _uiState.value.manageTagsDialog
        val setter = setBoardTags
        if (dialog == null || setter == null || dialog.isSaving) return
        _uiState.update { it.copy(manageTagsDialog = dialog.copy(isSaving = true), lastActionFailed = false) }
        viewModelScope.launch {
            try {
                val result = setter(dialog.boardId, dialog.selectedTags)
                if (result.isSuccess) {
                    _uiState.update { it.copy(manageTagsDialog = null, focusReturnBoardId = dialog.boardId) }
                } else {
                    _uiState.update {
                        it.copy(manageTagsDialog = dialog.copy(isSaving = false), lastActionFailed = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(manageTagsDialog = dialog.copy(isSaving = false), lastActionFailed = true)
                }
            }
        }
    }

    /** Dismisses the Manage tags dialog without saving (`HT2`). */
    fun onDismissManageTags() {
        val boardId = _uiState.value.manageTagsDialog?.boardId
        _uiState.update { it.copy(manageTagsDialog = null, focusReturnBoardId = boardId) }
    }

    /** Selects the active Home screen board sort order (`HS1`). */
    fun onSortOrderSelected(sortOrder: BoardSortOrder) {
        _uiState.update { it.copy(sortOrder = sortOrder) }
    }

    /** Imports a `.chalkmate` backup archive selected through SAF `OpenDocument` (`BK2`). */
    @Suppress("TooGenericExceptionCaught")
    fun onBackupUriPicked(uri: String) {
        val importer = importBoardBackup ?: return
        if (_uiState.value.isImportingBackup) return
        _uiState.update { it.copy(isImportingBackup = true, importFeedback = null, lastActionFailed = false) }
        viewModelScope.launch {
            try {
                val result = withContext(ioDispatcher) { importer(uri) }
                result
                    .onSuccess { imported ->
                        _uiState.update {
                            it.copy(
                                isImportingBackup = false,
                                importFeedback = HomeImportFeedback.Succeeded(imported.title),
                            )
                        }
                    }
                    .onFailure { error ->
                        if (error is CancellationException) {
                            _uiState.update { it.copy(isImportingBackup = false) }
                            throw error
                        }
                        _uiState.update {
                            it.copy(isImportingBackup = false, importFeedback = HomeImportFeedback.Failed)
                        }
                    }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isImportingBackup = false) }
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isImportingBackup = false, importFeedback = HomeImportFeedback.Failed)
                }
            }
        }
    }

    /** Clears the transient backup import feedback snackbar. */
    fun onImportFeedbackDismissed() {
        _uiState.update { it.copy(importFeedback = null) }
    }

    /** Opens the starter templates modal sheet (`TP1`). */
    fun onOpenTemplatesSheet() {
        _uiState.update { it.copy(templatesSheetVisible = true, lastActionFailed = false) }
    }

    /** Dismisses the starter templates modal sheet (`TP1`). */
    fun onDismissTemplatesSheet() {
        _uiState.update { it.copy(templatesSheetVisible = false) }
    }

    /** Creates a board from [template] and emits a navigation event to page 1 (`TP1`). */
    @Suppress("TooGenericExceptionCaught")
    fun onTemplateSelected(template: BoardTemplate) {
        val creator = createBoardFromTemplate ?: return
        if (_uiState.value.isCreatingBoard) return
        _uiState.update {
            it.copy(templatesSheetVisible = false, isCreatingBoard = true, lastActionFailed = false)
        }
        viewModelScope.launch {
            try {
                val board = creator(template)
                _uiState.update {
                    it.copy(
                        isCreatingBoard = false,
                        openBoardEvent = HomeOpenBoardEvent(board.id, board.pages.firstOrNull()?.id),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isCreatingBoard = false, lastActionFailed = true) }
            }
        }
    }

    /** Clones [boardId] into `"<title> copy"` via [DuplicateBoardUseCase] (`BD1`). */
    @Suppress("TooGenericExceptionCaught")
    fun onDuplicateBoard(boardId: BoardId) {
        val duplicator = duplicateBoard ?: return
        _uiState.update { it.copy(duplicateFeedback = null, lastActionFailed = false) }
        viewModelScope.launch {
            try {
                val copy = withContext(ioDispatcher) { duplicator(boardId) }
                val feedback = if (copy != null) {
                    copyBoardTags?.invoke(boardId, copy.id)
                    HomeDuplicateFeedback.Succeeded(copy.title)
                } else {
                    HomeDuplicateFeedback.Failed
                }
                _uiState.update { it.copy(duplicateFeedback = feedback) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(duplicateFeedback = HomeDuplicateFeedback.Failed) }
            }
        }
    }

    /** Clears the transient duplicate-board feedback snackbar (`BD1`). */
    fun onDuplicateFeedbackDismissed() {
        _uiState.update { it.copy(duplicateFeedback = null) }
    }

    /** Lazily loads the cached dry-page thumbnail PNG for [boardId] on [ioDispatcher] (`HT1`). */
    @Suppress("TooGenericExceptionCaught")
    fun onThumbnailVisible(boardId: BoardId) {
        val provider = thumbnailProvider
        val currentStamp = summaryStamps[boardId]
        if (provider != null && currentStamp != null && requestedThumbnailStamps[boardId] != currentStamp) {
            requestedThumbnailStamps[boardId] = currentStamp
            viewModelScope.launch {
                val bytes = try {
                    withContext(ioDispatcher) { provider.loadThumbnailPng(boardId) }
                } catch (e: CancellationException) {
                    requestedThumbnailStamps.remove(boardId)
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (summaryStamps[boardId] == currentStamp) {
                    applyLoadedThumbnail(boardId, bytes)
                }
            }
        }
    }

    private fun applyLoadedThumbnail(boardId: BoardId, bytes: ByteArray?) {
        _uiState.update { state ->
            when {
                bytes != null -> state.copy(thumbnailsByBoardId = state.thumbnailsByBoardId + (boardId to bytes))

                boardId in state.thumbnailsByBoardId -> state.copy(
                    thumbnailsByBoardId = state.thumbnailsByBoardId - boardId,
                )

                else -> state
            }
        }
    }

    private fun BoardSummary.toHomeBoardItem(now: kotlin.time.Instant): HomeBoardItem {
        val (isToday, formattedWhen) = timestampFormatter(lastChangedAt, now)
        val displayTitle = title ?: boardTitleFormatter.formatDefaultTitle(createdAt)
        return HomeBoardItem(
            id = id,
            title = displayTitle,
            pageCount = pageCount,
            editedToday = isToday,
            editedWhen = formattedWhen,
            tags = boardTagsById[id]?.toList().orEmpty(),
        )
    }

    private fun applyDraftTagToDialog(dialog: ManageTagsDialogState): ManageTagsDialogState {
        val valid = runCatching { requireValidBoardTag(dialog.draftTag) }.getOrNull()
        val existingKey = valid?.lowercase()
        val alreadySelected = existingKey != null && dialog.selectedTags.any { it.lowercase() == existingKey }
        return when {
            valid == null -> dialog.copy(errorKind = ManageTagsErrorKind.BLANK_OR_INVALID)

            alreadySelected -> dialog.copy(draftTag = "", errorKind = null)

            dialog.selectedTags.size >= MAX_TAGS_PER_BOARD -> dialog.copy(
                errorKind = ManageTagsErrorKind.MAX_TAGS_REACHED,
            )

            else -> dialog.copy(
                selectedTags = LinkedHashSet(dialog.selectedTags + valid),
                availableTags = (dialog.availableTags + valid).distinctBy { it.lowercase() },
                draftTag = "",
                errorKind = null,
            )
        }
    }

    private companion object {
        val defaultFormatter = HomeEditedTimestampFormatter()
        val defaultEditedFormatter: (kotlin.time.Instant, kotlin.time.Instant) -> Pair<Boolean, String> =
            { changed, now ->
                val stamp = defaultFormatter.format(changed, now)
                stamp.isToday to stamp.formattedWhen
            }
    }
}
