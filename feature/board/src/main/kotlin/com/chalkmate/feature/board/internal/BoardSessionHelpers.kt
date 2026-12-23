package com.chalkmate.feature.board.internal

import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.yield

internal object BoardSessionHelpers {
    internal data class DeletePagePlan(
        val boardId: BoardId,
        val snapshot: UndoRedoHistory.Snapshot,
        val deletedIndex: Int,
        val deletedPageId: PageId,
        val targetAfterDeleteId: PageId,
    )

    fun resolveDeletePagePlan(
        boardId: BoardId?,
        snapshot: UndoRedoHistory.Snapshot?,
        selectedPageId: PageId?,
        isCorrupt: Boolean,
        isWritingGroup: Boolean,
    ): DeletePagePlan? {
        val pages = snapshot?.board?.pages.orEmpty()
        val deletedIndex = pages.indexOfFirst { it.id == selectedPageId }
        val eligible = !isCorrupt && !isWritingGroup &&
            boardId != null && snapshot != null && pages.size > 1 && deletedIndex >= 0
        return if (!eligible) {
            null
        } else {
            val deletedPageId = pages[deletedIndex].id
            pageBeforeRemovedPage(pages, deletedPageId)?.let { targetId ->
                DeletePagePlan(boardId, snapshot, deletedIndex, deletedPageId, targetId)
            }
        }
    }

    fun shouldFallbackFromStalePage(
        snapshot: UndoRedoHistory.Snapshot,
        selectedPageId: PageId?,
        pendingCreatedPageId: PageId?,
    ): Boolean {
        val pages = snapshot.board.pages
        return pendingCreatedPageId == null &&
            selectedPageId != null &&
            pages.isNotEmpty() &&
            pages.none { it.id == selectedPageId }
    }

    fun resolveSteppedPageId(snapshot: UndoRedoHistory.Snapshot?, selectedPageId: PageId?, delta: Int): PageId? {
        val pages = snapshot?.board?.pages.orEmpty()
        val currentIndex = pages.indexOfFirst { it.id == selectedPageId }.coerceAtLeast(0)
        return pages.getOrNull(currentIndex + delta)?.id?.takeIf { it != selectedPageId }
    }

    @Suppress("LongParameterList")
    suspend fun runHistoryStepTransition(
        boardId: BoardId,
        snapshot: UndoRedoHistory.Snapshot,
        targetGroup: UndoRedoHistory.PendingGroup,
        selectedPageId: PageId?,
        onSelectPage: (PageId) -> Unit,
        onPendingCreatedPage: (PageId) -> Unit,
        runWrite: suspend (suspend () -> Unit) -> Unit,
        mutate: suspend (BoardId) -> List<CanvasOp>,
        awaitPageVisible: suspend (PageId) -> Unit,
        awaitNext: suspend () -> Unit,
    ) {
        val transition = planHistoryPageTransition(targetGroup, snapshot.board.pages, selectedPageId)
        if (transition is HistoryPageTransition.SwitchBeforeMutation) {
            onSelectPage(transition.pageId)
            yield()
        }
        runWrite {
            if (mutate(boardId).isNotEmpty()) {
                if (transition is HistoryPageTransition.ShowAfterMutation) {
                    onPendingCreatedPage(transition.pageId)
                    onSelectPage(transition.pageId)
                    awaitPageVisible(transition.pageId)
                } else {
                    awaitNext()
                }
            }
        }
    }

    @Suppress("TooGenericExceptionCaught") // Non-cancellation storage failures must not tear down active session.
    suspend fun readSettingsSafely(repository: SessionSettingsRepository): SessionSettings? = try {
        repository.getSettings()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    @Suppress("TooGenericExceptionCaught") // Non-cancellation storage failures must not tear down active session.
    suspend fun persistBoardSettingsSafely(repository: SessionSettingsRepository, latest: SessionSettings) {
        try {
            repository.updateSettings { existing -> applyBoardOwnedSettingsOnto(existing, latest) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // SavedStateHandle retains latest UI state for the current session even if disk persistence fails.
        }
    }

    suspend fun openBoardOrNull(open: suspend () -> Board, onCorrupt: () -> Unit): Board? = try {
        open()
    } catch (e: CancellationException) {
        throw e
    } catch (_: CorruptOpLogException) {
        onCorrupt()
        null
    }

    suspend fun collectExternalSettings(
        repository: SessionSettingsRepository,
        getCurrent: () -> SessionSettings,
        onUpdated: (SessionSettings, Boolean) -> Unit,
    ) {
        var lastObservedStylusOnly: Boolean? = null
        repository.observeSettings()
            .catch { error ->
                if (error is CancellationException) throw error
            }
            .collect { emitted ->
                val current = getCurrent()
                val updated = mergeExternalSessionSettings(current, emitted, lastObservedStylusOnly)
                lastObservedStylusOnly = emitted.stylusOnly
                if (updated != current) {
                    onUpdated(updated, updated.stylusOnly != current.stylusOnly)
                }
            }
    }
}
