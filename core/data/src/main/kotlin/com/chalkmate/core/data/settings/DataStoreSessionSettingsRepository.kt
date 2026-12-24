package com.chalkmate.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.MAX_TAGS_PER_BOARD
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.domain.api.requireValidBoardTag
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PenWidthPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Preferences DataStore-backed implementation of [SessionSettingsRepository] persisting the last
 * viewed board/page, per-board last page (`BH3`), home-or-board flag (`N1`), selected tool, last
 * inking tool, remembered colour per tool, and `stylusOnly` mode (spec S2, C4, SO1). Read
 * `IOException`s recover by emitting default settings (R1).
 */
internal class DataStoreSessionSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val dispatchers: DispatcherProvider,
) : SessionSettingsRepository {
    override fun observeSettings(): Flow<SessionSettings> =
        readPreferences().map(::decodeSettings).distinctUntilChanged().flowOn(dispatchers.io)

    override suspend fun getSettings(): SessionSettings = withContext(dispatchers.io) {
        decodeSettings(readPreferences().first())
    }

    override suspend fun updateSettings(transform: (SessionSettings) -> SessionSettings) {
        withContext(dispatchers.io) {
            dataStore.edit { prefs ->
                encodeSettings(prefs, transform(decodeSettings(prefs)))
            }
        }
    }

    private fun readPreferences(): Flow<Preferences> = dataStore.data.catch { error ->
        if (error is IOException) {
            emit(emptyPreferences())
        } else {
            throw error
        }
    }

    private fun decodeSettings(prefs: Preferences): SessionSettings {
        val lastBoardId = prefs[KEY_LAST_BOARD_ID]?.takeIf(BoardId::isValid)?.let(::BoardId)
        val lastPageId = prefs[KEY_LAST_PAGE_ID]?.takeIf(PageId::isValid)?.let(::PageId)
        val selectedTool = prefs[KEY_SELECTED_TOOL]?.let(::parseToolOrNull) ?: DrawingTool.PEN
        val lastInkingTool = prefs[KEY_LAST_INKING_TOOL]
            ?.let(::parseToolOrNull)
            ?.takeIf { it != DrawingTool.ERASER }
            ?: DrawingTool.PEN
        val penColor = prefs[KEY_PEN_COLOR]?.takeIf(ColorToken::isValid)?.let(::ColorToken)
            ?: SessionSettings.DEFAULT_PEN_COLOR
        val highlighterColor = prefs[KEY_HIGHLIGHTER_COLOR]?.takeIf(ColorToken::isValid)?.let(::ColorToken)
            ?: SessionSettings.DEFAULT_HIGHLIGHTER_COLOR
        val stylusOnly = prefs[KEY_STYLUS_ONLY] ?: false
        val lastPageByBoard = decodeLastPageByBoard(prefs[KEY_LAST_PAGE_BY_BOARD])
        val startOnHome = prefs[KEY_START_ON_HOME] ?: false
        val themeMode = prefs[KEY_THEME_MODE]?.let(::parseThemeModeOrNull) ?: ThemeMode.SYSTEM
        val defaultPageBackground = prefs[KEY_DEFAULT_PAGE_BACKGROUND]?.let(::parseBackgroundOrNull)
            ?: PageBackground.PLAIN
        val penWidthPreset = prefs[KEY_PEN_WIDTH_PRESET]?.let(::parsePenWidthOrNull)
            ?: PenWidthPreset.MEDIUM
        val highlighterWidthPreset = prefs[KEY_HIGHLIGHTER_WIDTH_PRESET]?.let(::parseHighlighterWidthOrNull)
            ?: HighlighterWidthPreset.MEDIUM
        val boardTags = BoardTagsCodec.decode(prefs[KEY_BOARD_TAGS])
        val handwritingLanguage = HandwritingLanguage.fromCodeOrNull(prefs[KEY_HANDWRITING_LANGUAGE])
            ?: HandwritingLanguage.ENGLISH
        return SessionSettings(
            lastBoardId = lastBoardId,
            lastPageId = lastPageId,
            selectedTool = selectedTool,
            lastInkingTool = lastInkingTool,
            penColor = penColor,
            highlighterColor = highlighterColor,
            stylusOnly = stylusOnly,
            lastPageByBoard = lastPageByBoard,
            startOnHome = startOnHome,
            themeMode = themeMode,
            defaultPageBackground = defaultPageBackground,
            penWidthPreset = penWidthPreset,
            highlighterWidthPreset = highlighterWidthPreset,
            boardTags = boardTags,
            handwritingLanguage = handwritingLanguage,
        )
    }

    private fun encodeSettings(prefs: MutablePreferences, settings: SessionSettings) {
        val boardId = settings.lastBoardId
        if (boardId == null) {
            prefs.remove(KEY_LAST_BOARD_ID)
        } else {
            prefs[KEY_LAST_BOARD_ID] = boardId.value
        }
        val pageId = settings.lastPageId
        if (pageId == null) {
            prefs.remove(KEY_LAST_PAGE_ID)
        } else {
            prefs[KEY_LAST_PAGE_ID] = pageId.value
        }
        prefs[KEY_SELECTED_TOOL] = settings.selectedTool.name
        prefs[KEY_LAST_INKING_TOOL] = settings.lastInkingTool.name
        prefs[KEY_PEN_COLOR] = settings.penColor.value
        prefs[KEY_HIGHLIGHTER_COLOR] = settings.highlighterColor.value
        prefs[KEY_STYLUS_ONLY] = settings.stylusOnly
        if (settings.lastPageByBoard.isEmpty()) {
            prefs.remove(KEY_LAST_PAGE_BY_BOARD)
        } else {
            prefs[KEY_LAST_PAGE_BY_BOARD] = settings.lastPageByBoard.entries
                .mapTo(LinkedHashSet(settings.lastPageByBoard.size)) { (id, page) ->
                    "${id.value}$ENTRY_SEPARATOR${page.value}"
                }
        }
        prefs[KEY_START_ON_HOME] = settings.startOnHome
        prefs[KEY_THEME_MODE] = settings.themeMode.name
        prefs[KEY_DEFAULT_PAGE_BACKGROUND] = settings.defaultPageBackground.name
        prefs[KEY_PEN_WIDTH_PRESET] = settings.penWidthPreset.name
        prefs[KEY_HIGHLIGHTER_WIDTH_PRESET] = settings.highlighterWidthPreset.name
        if (settings.boardTags.isEmpty()) {
            prefs.remove(KEY_BOARD_TAGS)
        } else {
            prefs[KEY_BOARD_TAGS] = BoardTagsCodec.encode(settings.boardTags)
        }
        prefs[KEY_HANDWRITING_LANGUAGE] = settings.handwritingLanguage.code
    }

    private fun decodeLastPageByBoard(raw: Set<String>?): Map<BoardId, PageId> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val decoded = LinkedHashMap<BoardId, PageId>(raw.size)
        raw.sorted().forEach { entry ->
            val sep = entry.indexOf(ENTRY_SEPARATOR)
            if (sep <= 0 || sep != entry.lastIndexOf(ENTRY_SEPARATOR)) return@forEach
            val boardRaw = entry.substring(0, sep)
            val pageRaw = entry.substring(sep + 1)
            if (BoardId.isValid(boardRaw) && PageId.isValid(pageRaw)) {
                decoded[BoardId(boardRaw)] = PageId(pageRaw)
            }
        }
        return decoded
    }

    private companion object {
        const val ENTRY_SEPARATOR = '='
        val KEY_LAST_BOARD_ID = stringPreferencesKey("last_board_id")
        val KEY_LAST_PAGE_ID = stringPreferencesKey("last_page_id")
        val KEY_SELECTED_TOOL = stringPreferencesKey("selected_tool")
        val KEY_LAST_INKING_TOOL = stringPreferencesKey("last_inking_tool")
        val KEY_PEN_COLOR = stringPreferencesKey("pen_color")
        val KEY_HIGHLIGHTER_COLOR = stringPreferencesKey("highlighter_color")
        val KEY_STYLUS_ONLY = booleanPreferencesKey("stylus_only")
        val KEY_LAST_PAGE_BY_BOARD = stringSetPreferencesKey("last_page_by_board")
        val KEY_START_ON_HOME = booleanPreferencesKey("start_on_home")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_DEFAULT_PAGE_BACKGROUND = stringPreferencesKey("default_page_background")
        val KEY_PEN_WIDTH_PRESET = stringPreferencesKey("pen_width_preset")
        val KEY_HIGHLIGHTER_WIDTH_PRESET = stringPreferencesKey("highlighter_width_preset")
        val KEY_BOARD_TAGS = stringPreferencesKey("board_tags_v1")
        val KEY_HANDWRITING_LANGUAGE = stringPreferencesKey("handwriting_language_v1")
    }
}

private fun parseToolOrNull(raw: String): DrawingTool? = DrawingTool.entries.firstOrNull { it.name == raw }

private fun parseThemeModeOrNull(raw: String): ThemeMode? = ThemeMode.entries.firstOrNull { it.name == raw }

private fun parseBackgroundOrNull(raw: String): PageBackground? = PageBackground.entries.firstOrNull { it.name == raw }

private fun parsePenWidthOrNull(raw: String): PenWidthPreset? = PenWidthPreset.entries.firstOrNull { it.name == raw }

private fun parseHighlighterWidthOrNull(raw: String): HighlighterWidthPreset? =
    HighlighterWidthPreset.entries.firstOrNull { it.name == raw }

private object BoardTagsCodec {
    private const val ENTRY_DELIM = '\n'
    private const val KEY_VALUE_DELIM = '='
    private const val TAG_DELIM = ','
    private val UTF8: String = StandardCharsets.UTF_8.name()

    fun encode(tags: Map<BoardId, Set<String>>): String = tags.entries
        .filter { it.value.isNotEmpty() }
        .sortedBy { it.key.value }
        .joinToString(ENTRY_DELIM.toString()) { (id, list) ->
            val encodedTags = list.joinToString(TAG_DELIM.toString()) { tag -> URLEncoder.encode(tag, UTF8) }
            "${id.value}$KEY_VALUE_DELIM$encodedTags"
        }

    fun decode(raw: String?): Map<BoardId, Set<String>> {
        if (raw.isNullOrBlank()) return emptyMap()
        val decoded = LinkedHashMap<BoardId, Set<String>>()
        raw.split(ENTRY_DELIM).forEach { line ->
            val sep = line.indexOf(KEY_VALUE_DELIM)
            if (sep > 0 && sep == line.lastIndexOf(KEY_VALUE_DELIM)) {
                val rawId = line.substring(0, sep)
                val rawPayload = line.substring(sep + 1)
                if (BoardId.isValid(rawId) && rawPayload.isNotEmpty()) {
                    val cleaned = sanitizeTags(rawPayload.split(TAG_DELIM))
                    if (cleaned.isNotEmpty()) decoded[BoardId(rawId)] = cleaned
                }
            }
        }
        return decoded
    }

    private fun sanitizeTags(rawTags: List<String>): Set<String> {
        val seenLower = LinkedHashSet<String>()
        val result = LinkedHashSet<String>()
        rawTags.forEach { encodedTag ->
            if (result.size < MAX_TAGS_PER_BOARD && encodedTag.isNotEmpty()) {
                val valid = runCatching { requireValidBoardTag(URLDecoder.decode(encodedTag, UTF8)) }.getOrNull()
                if (valid != null && seenLower.add(valid.lowercase())) result += valid
            }
        }
        return result
    }
}
