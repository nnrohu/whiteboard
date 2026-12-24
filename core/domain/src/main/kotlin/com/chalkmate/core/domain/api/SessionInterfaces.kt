package com.chalkmate.core.domain.api

import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.flow.Flow

/** User-selectable app appearance mode (`classroom-essentials`, Q6). */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/**
 * Supplies the local teacher identifier (`u_<ulid>`) attached as `author.userId` on teacher ops.
 * Created once on first access and persisted on-device without requiring an account.
 */
interface TeacherIdProvider {
    /** Returns the persisted teacher [UserId], generating and storing one on first call. */
    suspend fun getOrCreateTeacherId(): UserId
}

/**
 * Interactive tools available on the Sprint 1 board toolbar.
 */
enum class DrawingTool {
    PEN,
    HIGHLIGHTER,
    ERASER,
}

/**
 * Persisted UI session state: active board/page, selected tool, last active inking tool,
 * remembered [ColorToken] per inking tool, and whether input is restricted to stylus/mouse (`SO1`).
 */
data class SessionSettings(
    val lastBoardId: BoardId? = null,
    val lastPageId: PageId? = null,
    val selectedTool: DrawingTool = DrawingTool.PEN,
    val lastInkingTool: DrawingTool = DrawingTool.PEN,
    val penColor: ColorToken = DEFAULT_PEN_COLOR,
    val highlighterColor: ColorToken = DEFAULT_HIGHLIGHTER_COLOR,
    /** When `true`, finger and unknown-tool touches on the page are ignored (`SO1`, `SO2`). */
    val stylusOnly: Boolean = false,
    /** Last page shown on each board (`B2`, `BH3`). */
    val lastPageByBoard: Map<BoardId, PageId> = emptyMap(),
    /**
     * Whether the app was explicitly left on the home screen (or after deleting the active board)
     * rather than inside a board (`B2`, `N1`, `N4`, `BH5`).
     */
    val startOnHome: Boolean = false,
    /** Preferred app theme mode (`classroom-essentials`, Q6). */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Default paper background applied when creating a new page or board (`Q3`). */
    val defaultPageBackground: PageBackground = PageBackground.PLAIN,
    /** Selected pen width preset (`PP3`). */
    val penWidthPreset: PenWidthPreset = PenWidthPreset.MEDIUM,
    /** Selected highlighter width preset (`PP3`). */
    val highlighterWidthPreset: HighlighterWidthPreset = HighlighterWidthPreset.MEDIUM,
    /** User-assigned lesson tags keyed by board ID (`HT2`, Sprint 11). */
    val boardTags: Map<BoardId, Set<String>> = emptyMap(),
    /** Selected on-device handwriting recognition language (`HR1`, Sprint 12). */
    val handwritingLanguage: HandwritingLanguage = HandwritingLanguage.ENGLISH,
) {
    init {
        require(lastInkingTool != DrawingTool.ERASER) {
            "lastInkingTool must be PEN or HIGHLIGHTER, got $lastInkingTool"
        }
    }

    /** Inking tool whose palette is shown (keeps [lastInkingTool] while [DrawingTool.ERASER] is selected). */
    val activePaletteTool: DrawingTool
        get() = if (selectedTool == DrawingTool.ERASER) lastInkingTool else selectedTool

    /** Remembered colour for [activePaletteTool]. */
    val activeColor: ColorToken
        get() = colorFor(activePaletteTool)

    /** Returns the remembered [ColorToken] for [tool] (or [lastInkingTool] when [tool] is [DrawingTool.ERASER]). */
    fun colorFor(tool: DrawingTool): ColorToken = when (tool) {
        DrawingTool.PEN -> penColor
        DrawingTool.HIGHLIGHTER -> highlighterColor
        DrawingTool.ERASER -> if (lastInkingTool == DrawingTool.HIGHLIGHTER) highlighterColor else penColor
    }

    /** Selects [tool], updating [lastInkingTool] when [tool] is an inking tool. */
    fun withSelectedTool(tool: DrawingTool): SessionSettings = when (tool) {
        DrawingTool.PEN, DrawingTool.HIGHLIGHTER -> copy(selectedTool = tool, lastInkingTool = tool)
        DrawingTool.ERASER -> copy(selectedTool = tool)
    }

    /** Updates the remembered [color] for an inking [tool] (`PEN` or `HIGHLIGHTER`). */
    fun withToolColor(tool: DrawingTool, color: ColorToken): SessionSettings = when (tool) {
        DrawingTool.PEN -> copy(penColor = color)
        DrawingTool.HIGHLIGHTER -> copy(highlighterColor = color)
        DrawingTool.ERASER -> throw IllegalArgumentException("ERASER does not have a stroke colour")
    }

    /** Selects an inking [tool] and updates its remembered [color] in one transition. */
    fun selectInkingToolAndColor(tool: DrawingTool, color: ColorToken): SessionSettings =
        withSelectedTool(tool).withToolColor(tool, color)

    /**
     * Returns the last page shown on [boardId], falling back to Sprint 1/2's [lastPageId] when
     * [lastBoardId] matches (`BH3`).
     */
    fun lastPageFor(boardId: BoardId): PageId? =
        lastPageByBoard[boardId] ?: if (lastBoardId == boardId) lastPageId else null

    /**
     * Records the most recently viewed [boardId] and [pageId], updates [lastPageByBoard], and
     * clears [startOnHome] (`BH3`, `N1`, `N4`).
     */
    fun withLastLocation(boardId: BoardId, pageId: PageId): SessionSettings = copy(
        lastBoardId = boardId,
        lastPageId = pageId,
        lastPageByBoard = lastPageByBoard + (boardId to pageId),
        startOnHome = false,
    )

    /** Records whether the app should start on the home screen (`N1`, `N4`). */
    fun withStartOnHome(onHome: Boolean): SessionSettings = copy(startOnHome = onHome)

    /**
     * Removes saved session state for [boardId]; if it was the active board, clears [lastBoardId]
     * and [lastPageId] and sets [startOnHome] to `true` (`BH5`, `N1`).
     */
    fun withoutBoard(boardId: BoardId): SessionSettings {
        val remainingPages = lastPageByBoard - boardId
        val remainingTags = boardTags - boardId
        return if (lastBoardId == boardId) {
            copy(
                lastBoardId = null,
                lastPageId = null,
                lastPageByBoard = remainingPages,
                startOnHome = true,
                boardTags = remainingTags,
            )
        } else {
            copy(lastPageByBoard = remainingPages, boardTags = remainingTags)
        }
    }

    /** Enables or disables stylus-and-mouse-only input on the drawing page (`SO1`). */
    fun withStylusOnly(enabled: Boolean): SessionSettings = copy(stylusOnly = enabled)

    /** Updates the preferred [ThemeMode] (`classroom-essentials`, Q6). */
    fun withThemeMode(mode: ThemeMode): SessionSettings = copy(themeMode = mode)

    /** Updates the default [PageBackground] for newly created pages and boards (`Q3`). */
    fun withDefaultPageBackground(background: PageBackground): SessionSettings =
        copy(defaultPageBackground = background)

    companion object {
        val DEFAULT_PEN_COLOR: ColorToken = ColorToken("ink.default")
        val DEFAULT_HIGHLIGHTER_COLOR: ColorToken = ColorToken("highlight.yellow")
    }
}

/**
 * Persistence contract for reading, observing, and atomically updating [SessionSettings].
 */
interface SessionSettingsRepository {
    /** Observes persisted [SessionSettings], emitting defaults before any update has been written. */
    fun observeSettings(): Flow<SessionSettings>

    /** Returns the current persisted [SessionSettings] snapshot. */
    suspend fun getSettings(): SessionSettings

    /** Atomically transforms and persists [SessionSettings]. */
    suspend fun updateSettings(transform: (SessionSettings) -> SessionSettings)
}

/** Updates the persisted [PenWidthPreset] without altering existing strokes (`PP3`). */
fun SessionSettings.withPenWidthPreset(preset: PenWidthPreset): SessionSettings = copy(penWidthPreset = preset)

/** Updates the persisted [HighlighterWidthPreset] without altering existing strokes (`PP3`). */
fun SessionSettings.withHighlighterWidthPreset(preset: HighlighterWidthPreset): SessionSettings =
    copy(highlighterWidthPreset = preset)

/** Returns persisted display tags for [boardId] (`HT2`). */
fun SessionSettings.tagsFor(boardId: BoardId): Set<String> = boardTags[boardId].orEmpty()

/** Replaces tags for [boardId], removing the map entry when [tags] is empty (`HT2`). */
fun SessionSettings.withBoardTags(boardId: BoardId, tags: Set<String>): SessionSettings =
    copy(boardTags = if (tags.isEmpty()) boardTags - boardId else boardTags + (boardId to tags))

/** Copies tags from [sourceBoardId] to [targetBoardId] when the source has any tags (`HT2`). */
fun SessionSettings.withCopiedTags(sourceBoardId: BoardId, targetBoardId: BoardId): SessionSettings {
    val source = boardTags[sourceBoardId]
    return if (source.isNullOrEmpty()) this else copy(boardTags = boardTags + (targetBoardId to source.toSet()))
}

/** Updates the preferred on-device [HandwritingLanguage] (`HR1`). */
fun SessionSettings.withHandwritingLanguage(language: HandwritingLanguage): SessionSettings =
    copy(handwritingLanguage = language)
