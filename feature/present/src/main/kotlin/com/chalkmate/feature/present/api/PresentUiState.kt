package com.chalkmate.feature.present.api

import androidx.compose.runtime.Immutable
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import java.util.Locale

private const val SECONDS_PER_MINUTE: Int = 60
private const val PRESET_5_MINUTES: Int = 5
private const val PRESET_10_MINUTES: Int = 10
private const val PRESET_15_MINUTES: Int = 15
private const val PRESET_30_MINUTES: Int = 30

/** Navigation / [androidx.lifecycle.SavedStateHandle] key specifying the board ID to present (`S6-08`). */
const val PRESENT_BOARD_ID_ARG: String = "boardId"

/** Optional navigation / [androidx.lifecycle.SavedStateHandle] key specifying the starting page ID (`S6-08`). */
const val PRESENT_INITIAL_PAGE_ID_ARG: String = "initialPageId"

/** Read-only snapshot passed into the `PresentScreen` canvas slot (`PR1`, `S6-08`, `S6-10`). */
@Immutable
data class PresentPageSlotState(
    val boardId: BoardId,
    val page: Page,
    val pageRevision: Long?,
    val laserEnabled: Boolean,
    val onCanvasTap: () -> Unit,
    val spotlightEnabled: Boolean = false,
    val curtainEnabled: Boolean = false,
    val quickMarkupEnabled: Boolean = false,
    val quickMarkupClearToken: Int = 0,
)

/** Ephemeral focus and quick markup tool state held inside [PresentViewModel] (`PT2`, zero `OpLogWriter`). */
@Immutable
data class PresentFocusToolsState(
    val isPanelOpen: Boolean = false,
    val spotlightEnabled: Boolean = false,
    val curtainEnabled: Boolean = false,
    val quickMarkupEnabled: Boolean = false,
    val quickMarkupClearToken: Int = 0,
) {
    /** Whether any focus overlay or quick-markup mode is currently active. */
    val hasActiveTool: Boolean
        get() = spotlightEnabled || curtainEnabled || quickMarkupEnabled
}

/** Error classification rendered by [PresentScreen] (`PR1`, `PR2`, `S6-08`). */
@Immutable
enum class PresentErrorKind {
    /** The board's op log could not be decoded; never renders an empty canvas and is not retryable. */
    CORRUPT_BOARD,

    /** The requested board ID is absent, invalid, or has no presentable pages. */
    MISSING_BOARD,

    /** A transient failure interrupted reading the board and may be retried. */
    LOAD_FAILED,
}

/** Lesson timer modes available inside Present mode (`PT1`, `S10-05`). */
@Immutable
enum class PresentTimerMode(val durationSeconds: Int) {
    STOPWATCH(0),
    MIN_5(PRESET_5_MINUTES * SECONDS_PER_MINUTE),
    MIN_10(PRESET_10_MINUTES * SECONDS_PER_MINUTE),
    MIN_15(PRESET_15_MINUTES * SECONDS_PER_MINUTE),
    MIN_30(PRESET_30_MINUTES * SECONDS_PER_MINUTE),
}

/** Ephemeral lesson timer state held inside [PresentViewModel] (`PT1`, zero `OpLogWriter` usage). */
@Immutable
data class PresentTimerState(
    val mode: PresentTimerMode = PresentTimerMode.STOPWATCH,
    val isPanelOpen: Boolean = false,
    val elapsedSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val isRunning: Boolean = false,
    val isExpired: Boolean = false,
) {
    /** Seconds shown on the timer readout (`elapsedSeconds` for stopwatch, `remainingSeconds` for countdown). */
    val displaySeconds: Int
        get() = if (mode == PresentTimerMode.STOPWATCH) elapsedSeconds else remainingSeconds

    /** Formatted `MM:SS` readout string. */
    val formattedTime: String
        get() = formatPresentTimerSeconds(displaySeconds)

    /** Whether the HUD chip should display the `MM:SS` readout beside the timer icon. */
    val hasProgress: Boolean
        get() = isRunning || isExpired ||
            (mode == PresentTimerMode.STOPWATCH && elapsedSeconds > 0) ||
            (mode != PresentTimerMode.STOPWATCH && remainingSeconds != mode.durationSeconds)
}

internal fun formatPresentTimerSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val minutes = safe / SECONDS_PER_MINUTE
    val seconds = safe % SECONDS_PER_MINUTE
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

/** Immutable UI state exposed by [PresentViewModel] (`S6-08`). */
@Immutable
data class PresentUiState(
    val isLoading: Boolean = true,
    val boardId: BoardId? = null,
    val boardTitle: String? = null,
    val pages: List<Page> = emptyList(),
    val activePageIndex: Int = 0,
    val pageRevision: Long? = null,
    val isChromeVisible: Boolean = true,
    val isLaserEnabled: Boolean = false,
    val isPageListOpen: Boolean = false,
    val errorKind: PresentErrorKind? = null,
    val timer: PresentTimerState = PresentTimerState(),
    val focusTools: PresentFocusToolsState = PresentFocusToolsState(),
) {
    /** Currently displayed [Page], or `null` while loading, empty, or in an error state. */
    val activePage: Page?
        get() = if (errorKind == null) pages.getOrNull(activePageIndex) else null

    /** 1-based page number for `"Page n of m"`, or `0` when no page is displayed. */
    val pageNumber: Int
        get() = if (activePage != null) activePageIndex + 1 else 0

    /** Total number of pages on the active board. */
    val pageCount: Int
        get() = pages.size

    /** Whether stepping to the previous page is currently enabled. */
    val canGoPrevious: Boolean
        get() = !isLoading && errorKind == null && activePageIndex > 0

    /** Whether stepping to the next page is currently enabled. */
    val canGoNext: Boolean
        get() = !isLoading && errorKind == null && activePageIndex in 0 until pages.lastIndex
}
