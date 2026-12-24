package com.chalkmate.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.domain.api.tagsFor
import com.chalkmate.core.domain.api.withBoardTags
import com.chalkmate.core.domain.api.withHandwritingLanguage
import com.chalkmate.core.domain.api.withHighlighterWidthPreset
import com.chalkmate.core.domain.api.withPenWidthPreset
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.UserId
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SettingsStoresTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun `teacher id matches schema pattern and stays stable across new provider over same storage`() = runTest {
        val file = File(tempDir, "teacher_id.preferences_pb")
        val dispatchers = FakeDispatcherProvider(testScheduler)
        val genCalls = AtomicInteger(0)
        val baseIds = FakeIdGenerator()
        val countingIds = object : IdGenerator by baseIds {
            override fun nextUserId(): UserId {
                genCalls.incrementAndGet()
                return baseIds.nextUserId()
            }
        }

        val scope1 = newStoreScope()
        val store1 = createStore(file, scope1)
        val provider1 = DataStoreTeacherIdProvider(store1, countingIds, dispatchers)

        val first = provider1.getOrCreateTeacherId()
        val concurrent = coroutineScope { List(4) { async { provider1.getOrCreateTeacherId() } }.awaitAll() }
        assertTrue(ULID_TEACHER_REGEX.matches(first.value))
        assertTrue(SCHEMA_USER_REGEX.matches(first.value))
        concurrent.forEach { assertEquals(first, it) }
        assertEquals(1, genCalls.get())
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val store2 = createStore(file, scope2)
        val noRegenIds = object : IdGenerator by baseIds {
            override fun nextUserId(): UserId = error("must reuse persisted teacher id")
        }
        val provider2 = DataStoreTeacherIdProvider(store2, noRegenIds, dispatchers)
        assertEquals(first, provider2.getOrCreateTeacherId())
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun `teacher id recovers from invalid stored id and file corruption`() = runTest {
        val file = File(tempDir, "corrupt_teacher.preferences_pb")
        val dispatchers = FakeDispatcherProvider(testScheduler)
        val ids = FakeIdGenerator()

        val scope1 = newStoreScope()
        val store1 = createStore(file, scope1)
        store1.edit { it[stringPreferencesKey("teacher_user_id")] = "u_legacyInvalid" }
        val repaired = DataStoreTeacherIdProvider(store1, ids, dispatchers).getOrCreateTeacherId()
        assertNotEquals("u_legacyInvalid", repaired.value)
        assertTrue(ULID_TEACHER_REGEX.matches(repaired.value))
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        file.writeBytes(byteArrayOf(0x7F, 0x00, -1, 0x13))
        val scope2 = newStoreScope()
        val store2 = createStore(file, scope2)
        val recovered = DataStoreTeacherIdProvider(store2, ids, dispatchers).getOrCreateTeacherId()
        assertTrue(ULID_TEACHER_REGEX.matches(recovered.value))
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun `session settings round-trip distinct pen and highlighter colours across instances`() = runTest {
        val file = File(tempDir, "session_settings.preferences_pb")
        val dispatchers = FakeDispatcherProvider(testScheduler)
        val ids = FakeIdGenerator()
        val boardId = ids.nextBoardId()
        val pageId = ids.nextPageId()

        val scope1 = newStoreScope()
        val repo1 = DataStoreSessionSettingsRepository(createStore(file, scope1), dispatchers)
        assertEquals(SessionSettings(), repo1.getSettings())
        assertEquals(SessionSettings(), repo1.observeSettings().first())

        repo1.updateSettings { current ->
            current
                .withLastLocation(boardId, pageId)
                .selectInkingToolAndColor(DrawingTool.HIGHLIGHTER, ColorToken("highlight.pink"))
                .selectInkingToolAndColor(DrawingTool.PEN, ColorToken("ink.blue"))
                .withSelectedTool(DrawingTool.ERASER)
        }
        val expected = SessionSettings(
            lastBoardId = boardId,
            lastPageId = pageId,
            selectedTool = DrawingTool.ERASER,
            lastInkingTool = DrawingTool.PEN,
            penColor = ColorToken("ink.blue"),
            highlighterColor = ColorToken("highlight.pink"),
            lastPageByBoard = mapOf(boardId to pageId),
        )
        assertEquals(expected, repo1.getSettings())
        assertEquals(expected, repo1.observeSettings().first())
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val repo2 = DataStoreSessionSettingsRepository(createStore(file, scope2), dispatchers)
        assertEquals(expected, repo2.getSettings())

        repo2.updateSettings { it.copy(lastBoardId = null, lastPageId = null) }
        assertEquals(expected.copy(lastBoardId = null, lastPageId = null), repo2.getSettings())
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun `stylusOnly defaults false and round-trips across instances`() = runTest {
        val file = File(tempDir, "stylus_only.preferences_pb")
        val dispatchers = FakeDispatcherProvider(testScheduler)

        val scope1 = newStoreScope()
        val repo1 = DataStoreSessionSettingsRepository(createStore(file, scope1), dispatchers)
        assertFalse(repo1.getSettings().stylusOnly)
        assertFalse(repo1.observeSettings().first().stylusOnly)

        repo1.updateSettings { it.withStylusOnly(true) }
        assertTrue(repo1.getSettings().stylusOnly)
        assertTrue(repo1.observeSettings().first().stylusOnly)
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val repo2 = DataStoreSessionSettingsRepository(createStore(file, scope2), dispatchers)
        assertTrue(repo2.getSettings().stylusOnly)
        assertTrue(repo2.observeSettings().first().stylusOnly)

        repo2.updateSettings { it.withStylusOnly(false) }
        assertFalse(repo2.getSettings().stylusOnly)
        assertFalse(repo2.observeSettings().first().stylusOnly)
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun `lastPageByBoard and startOnHome round-trip and skip malformed entries`() = runTest {
        val file = File(tempDir, "multi_board_session.preferences_pb")
        val dispatchers = FakeDispatcherProvider(testScheduler)
        val ids = FakeIdGenerator()
        val boardA = ids.nextBoardId()
        val pageA = ids.nextPageId()
        val boardB = ids.nextBoardId()
        val pageB = ids.nextPageId()

        val scope1 = newStoreScope()
        val store1 = createStore(file, scope1)
        val repo1 = DataStoreSessionSettingsRepository(store1, dispatchers)
        repo1.updateSettings { current ->
            current
                .withLastLocation(boardA, pageA)
                .withLastLocation(boardB, pageB)
                .withStartOnHome(true)
        }
        val expected = SessionSettings(
            lastBoardId = boardB,
            lastPageId = pageB,
            lastPageByBoard = mapOf(boardA to pageA, boardB to pageB),
            startOnHome = true,
        )
        assertEquals(expected, repo1.getSettings())
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val store2 = createStore(file, scope2)
        val repo2 = DataStoreSessionSettingsRepository(store2, dispatchers)
        assertEquals(expected, repo2.getSettings())
        assertEquals(expected, repo2.observeSettings().first())

        store2.edit { prefs ->
            prefs[stringSetPreferencesKey("last_page_by_board")] = setOf(
                "${boardA.value}=${pageA.value}",
                "no_separator",
                "invalid_board=${pageB.value}",
                "${boardB.value}=invalid_page",
                "${boardB.value}=${pageB.value}=extra",
                "=missing_board",
                "${boardA.value}=",
            )
        }
        assertEquals(mapOf(boardA to pageA), repo2.getSettings().lastPageByBoard)
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun `themeMode and defaultPageBackground round-trip and recover from invalid values without clearing others`() =
        runTest {
            val file = File(tempDir, "appearance_settings.preferences_pb")
            val dispatchers = FakeDispatcherProvider(testScheduler)
            val ids = FakeIdGenerator()
            val boardId = ids.nextBoardId()
            val pageId = ids.nextPageId()

            // Seed pre-Sprint-5 keys without theme_mode or default_page_background.
            val scope1 = newStoreScope()
            val store1 = createStore(file, scope1)
            store1.edit { prefs ->
                prefs[stringPreferencesKey("last_board_id")] = boardId.value
                prefs[stringPreferencesKey("last_page_id")] = pageId.value
                prefs[stringPreferencesKey("pen_color")] = "ink.red"
            }
            val repo1 = DataStoreSessionSettingsRepository(store1, dispatchers)
            val migrated = repo1.getSettings()
            assertEquals(boardId, migrated.lastBoardId)
            assertEquals(pageId, migrated.lastPageId)
            assertEquals(ColorToken("ink.red"), migrated.penColor)
            assertEquals(ThemeMode.SYSTEM, migrated.themeMode)
            assertEquals(PageBackground.PLAIN, migrated.defaultPageBackground)

            repo1.updateSettings {
                it.withThemeMode(ThemeMode.DARK).withDefaultPageBackground(PageBackground.GRID)
            }
            scope1.coroutineContext[Job]!!.cancelAndJoin()

            val scope2 = newStoreScope()
            val store2 = createStore(file, scope2)
            val repo2 = DataStoreSessionSettingsRepository(store2, dispatchers)
            assertEquals(ThemeMode.DARK, repo2.getSettings().themeMode)
            assertEquals(PageBackground.GRID, repo2.getSettings().defaultPageBackground)
            assertEquals(ColorToken("ink.red"), repo2.getSettings().penColor)

            store2.edit { prefs ->
                prefs[stringPreferencesKey("theme_mode")] = "NEON"
                prefs[stringPreferencesKey("default_page_background")] = "HEX"
                prefs[stringPreferencesKey("pen_width_preset")] = "HUGE"
                prefs[stringPreferencesKey("highlighter_width_preset")] = "TINY"
            }
            val recovered = repo2.getSettings()
            assertEquals(ThemeMode.SYSTEM, recovered.themeMode)
            assertEquals(PageBackground.PLAIN, recovered.defaultPageBackground)
            assertEquals(PenWidthPreset.MEDIUM, recovered.penWidthPreset)
            assertEquals(HighlighterWidthPreset.MEDIUM, recovered.highlighterWidthPreset)
            assertEquals(ColorToken("ink.red"), recovered.penColor)
            assertEquals(boardId, recovered.lastBoardId)
            scope2.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `penWidthPreset and highlighterWidthPreset round-trip independently across instances`() = runTest {
        val file = File(tempDir, "width_presets.preferences_pb")
        val dispatchers = FakeDispatcherProvider(testScheduler)

        val scope1 = newStoreScope()
        val repo1 = DataStoreSessionSettingsRepository(createStore(file, scope1), dispatchers)
        assertEquals(PenWidthPreset.MEDIUM, repo1.getSettings().penWidthPreset)
        assertEquals(HighlighterWidthPreset.MEDIUM, repo1.getSettings().highlighterWidthPreset)

        repo1.updateSettings {
            it.withPenWidthPreset(PenWidthPreset.BOLD).withHighlighterWidthPreset(HighlighterWidthPreset.NARROW)
        }
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val repo2 = DataStoreSessionSettingsRepository(createStore(file, scope2), dispatchers)
        assertEquals(PenWidthPreset.BOLD, repo2.getSettings().penWidthPreset)
        assertEquals(HighlighterWidthPreset.NARROW, repo2.getSettings().highlighterWidthPreset)
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun `boardTags round-trip Unicode entries, prune cleanly, and ignore malformed JSON or entries`() = runTest {
        val file = File(tempDir, "board_tags.preferences_pb")
        val dispatchers = FakeDispatcherProvider(testScheduler)
        val ids = FakeIdGenerator()
        val boardA = ids.nextBoardId()
        val boardB = ids.nextBoardId()
        val expectedA = linkedSetOf("Math", "Grade=8", "Revision", "Term 1")
        val expectedB = linkedSetOf("Science", "गणित")

        val scope1 = newStoreScope()
        val store1 = createStore(file, scope1)
        val repo1 = DataStoreSessionSettingsRepository(store1, dispatchers)
        assertEquals(emptyMap(), repo1.getSettings().boardTags)

        repo1.updateSettings {
            it.withBoardTags(boardA, expectedA).withBoardTags(boardB, expectedB)
        }
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val store2 = createStore(file, scope2)
        val repo2 = DataStoreSessionSettingsRepository(store2, dispatchers)
        assertEquals(expectedA, repo2.getSettings().tagsFor(boardA))
        assertEquals(expectedB, repo2.getSettings().tagsFor(boardB))

        // Clearing tags removes entry cleanly.
        repo2.updateSettings { it.withoutBoard(boardA) }
        assertTrue(repo2.getSettings().tagsFor(boardA).isEmpty())
        assertEquals(expectedB, repo2.getSettings().tagsFor(boardB))

        // Malformed payload falls back to emptyMap without wiping other settings.
        repo2.updateSettings { it.withStylusOnly(true) }
        store2.edit { prefs -> prefs[stringPreferencesKey("board_tags_v1")] = "malformed_no_equals\nbad=%ZZ" }
        val afterCorrupt = repo2.getSettings()
        assertEquals(emptyMap(), afterCorrupt.boardTags)
        assertTrue(afterCorrupt.stylusOnly)

        // Malformed board IDs, bad % escapes, blank/overlong/multiline tags, dupes, and >5 overflow are sanitized.
        val overlong = "x".repeat(25)
        val rawEncoded = listOf(
            "bad id=Math",
            "${boardB.value}=++Alpha+,alpha,%ZZ,Beta,,$overlong,a%0Ab,Gamma,Delta,Epsilon,Zeta",
        ).joinToString("\n")
        store2.edit { prefs -> prefs[stringPreferencesKey("board_tags_v1")] = rawEncoded }
        assertEquals(
            listOf("Alpha", "Beta", "Gamma", "Delta", "Epsilon"),
            repo2.getSettings().tagsFor(boardB).toList(),
        )
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun `handwritingLanguage defaults to English, round-trips Hindi, and sanitizes unknown codes`() = runTest {
        val file = File(tempDir, "handwriting_lang.preferences_pb")
        val dispatchers = FakeDispatcherProvider(testScheduler)

        val scope1 = newStoreScope()
        val store1 = createStore(file, scope1)
        val repo1 = DataStoreSessionSettingsRepository(store1, dispatchers)
        assertEquals(HandwritingLanguage.ENGLISH, repo1.getSettings().handwritingLanguage)
        repo1.updateSettings { it.withHandwritingLanguage(HandwritingLanguage.HINDI) }
        assertEquals(HandwritingLanguage.HINDI, repo1.getSettings().handwritingLanguage)
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val store2 = createStore(file, scope2)
        val repo2 = DataStoreSessionSettingsRepository(store2, dispatchers)
        assertEquals(HandwritingLanguage.HINDI, repo2.getSettings().handwritingLanguage)

        store2.edit { prefs -> prefs[stringPreferencesKey("handwriting_language_v1")] = "fr" }
        assertEquals(HandwritingLanguage.ENGLISH, repo2.getSettings().handwritingLanguage)
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun `session settings emit defaults on DataStore IOException and rethrow other errors`() = runTest {
        val dispatchers = FakeDispatcherProvider(testScheduler)

        val ioFailingRepo = DataStoreSessionSettingsRepository(
            failingDataStore(IOException("disk read error")),
            dispatchers,
        )
        assertEquals(SessionSettings(), ioFailingRepo.observeSettings().first())
        assertEquals(SessionSettings(), ioFailingRepo.getSettings())

        val stateFailingRepo = DataStoreSessionSettingsRepository(
            failingDataStore(IllegalStateException("unexpected failure")),
            dispatchers,
        )
        assertEquals(
            "unexpected failure",
            assertFailsWith<IllegalStateException> { stateFailingRepo.observeSettings().first() }.message,
        )
        assertEquals(
            "unexpected failure",
            assertFailsWith<IllegalStateException> { stateFailingRepo.getSettings() }.message,
        )

        val cancelledRepo = DataStoreSessionSettingsRepository(
            failingDataStore(CancellationException("cancelled")),
            dispatchers,
        )
        assertEquals(
            "cancelled",
            assertFailsWith<CancellationException> { cancelledRepo.observeSettings().first() }.message,
        )
        assertEquals(
            "cancelled",
            assertFailsWith<CancellationException> { cancelledRepo.getSettings() }.message,
        )
    }

    private fun failingDataStore(error: Throwable): DataStore<Preferences> = object : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw error }

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            error("updateData should not be called")
    }

    private fun newStoreScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun createStore(file: File, scope: CoroutineScope): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { file },
        )

    private companion object {
        val ULID_TEACHER_REGEX = Regex("^u_[0-7][0-9A-HJKMNP-TV-Z]{25}$")
        val SCHEMA_USER_REGEX = Regex("^u_[A-Za-z0-9]{1,40}$")
    }
}
