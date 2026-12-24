package com.chalkmate.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.tagsFor
import com.chalkmate.core.domain.api.withBoardTags
import com.chalkmate.core.domain.api.withHandwritingLanguage
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.UlidGenerator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.SecureRandom
import kotlin.random.asKotlinRandom
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock

@RunWith(AndroidJUnit4::class)
class SettingsDataStoreInstrumentedTest {
    private lateinit var context: Context
    private val testFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        cleanupFiles()
    }

    @After
    fun tearDown() {
        cleanupFiles()
    }

    @Test
    fun teacherIdPersistsAcrossRepositoryInstancesAndMatchesSchemaPattern() = runTest {
        val file = testFile("test_teacher_id")
        val ids = secureIdGenerator()

        val scope1 = newStoreScope()
        val first = DataStoreTeacherIdProvider(createStore(file, scope1), ids, InstrumentedDispatchers)
            .getOrCreateTeacherId()
        assertTrue(ULID_TEACHER_REGEX.matches(first.value))
        assertTrue(SCHEMA_USER_REGEX.matches(first.value))
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val failingIds = object : IdGenerator by ids {
            override fun nextUserId() = error("must load persisted teacher id")
        }
        val second = DataStoreTeacherIdProvider(createStore(file, scope2), failingIds, InstrumentedDispatchers)
            .getOrCreateTeacherId()
        assertEquals(first, second)
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun sessionSettingsRoundTripIncludingDistinctToolColours() = runTest {
        val file = testFile("test_session_settings")
        val ids = secureIdGenerator()
        val boardId = ids.nextBoardId()
        val pageId = ids.nextPageId()

        val scope1 = newStoreScope()
        val repo1 = DataStoreSessionSettingsRepository(createStore(file, scope1), InstrumentedDispatchers)
        assertEquals(SessionSettings(), repo1.getSettings())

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
        assertEquals(expected, repo1.observeSettings().first())
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val repo2 = DataStoreSessionSettingsRepository(createStore(file, scope2), InstrumentedDispatchers)
        assertEquals(expected, repo2.getSettings())
        assertEquals(expected, repo2.observeSettings().first())
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun lastPageByBoardAndStartOnHomeRoundTripAcrossInstances() = runTest {
        val file = testFile("test_multi_board_session")
        val ids = secureIdGenerator()
        val boardA = ids.nextBoardId()
        val pageA = ids.nextPageId()
        val boardB = ids.nextBoardId()
        val pageB = ids.nextPageId()

        val scope1 = newStoreScope()
        val repo1 = DataStoreSessionSettingsRepository(createStore(file, scope1), InstrumentedDispatchers)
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
        val repo2 = DataStoreSessionSettingsRepository(createStore(file, scope2), InstrumentedDispatchers)
        assertEquals(expected, repo2.getSettings())
        assertEquals(expected, repo2.observeSettings().first())
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun boardTagsRoundTripAndPruneOnWithoutBoard() = runTest {
        val file = testFile("test_board_tags")
        val ids = secureIdGenerator()
        val boardA = ids.nextBoardId()
        val boardB = ids.nextBoardId()
        val expectedA = linkedSetOf("Math", "Grade 8", "Revision", "Term 1")
        val expectedB = linkedSetOf("Science", "गणित")

        val scope1 = newStoreScope()
        val repo1 = DataStoreSessionSettingsRepository(createStore(file, scope1), InstrumentedDispatchers)
        repo1.updateSettings {
            it.withBoardTags(boardA, expectedA).withBoardTags(boardB, expectedB)
        }
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val repo2 = DataStoreSessionSettingsRepository(createStore(file, scope2), InstrumentedDispatchers)
        assertEquals(expectedA, repo2.getSettings().tagsFor(boardA))
        assertEquals(expectedB, repo2.getSettings().tagsFor(boardB))

        repo2.updateSettings { it.withoutBoard(boardA) }
        assertTrue(repo2.getSettings().tagsFor(boardA).isEmpty())
        assertEquals(expectedB, repo2.getSettings().tagsFor(boardB))
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun handwritingLanguageRoundTripsAcrossStoreInstances() = runTest {
        val file = testFile("test_handwriting_language")
        val scope1 = newStoreScope()
        val repo1 = DataStoreSessionSettingsRepository(createStore(file, scope1), InstrumentedDispatchers)
        assertEquals(HandwritingLanguage.ENGLISH, repo1.getSettings().handwritingLanguage)
        repo1.updateSettings { it.withHandwritingLanguage(HandwritingLanguage.HINDI) }
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = newStoreScope()
        val repo2 = DataStoreSessionSettingsRepository(createStore(file, scope2), InstrumentedDispatchers)
        assertEquals(HandwritingLanguage.HINDI, repo2.getSettings().handwritingLanguage)
        scope2.coroutineContext[Job]!!.cancelAndJoin()
    }

    private fun testFile(name: String): File = context.preferencesDataStoreFile(name).also { file ->
        file.delete()
        testFiles += file
    }

    private fun cleanupFiles() {
        listOf(
            "test_teacher_id",
            "test_session_settings",
            "test_multi_board_session",
            "test_board_tags",
            "test_handwriting_language",
        ).forEach { name ->
            context.preferencesDataStoreFile(name).delete()
        }
        testFiles.forEach { it.delete() }
        testFiles.clear()
    }

    private fun newStoreScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun createStore(file: File, scope: CoroutineScope): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { file },
        )

    private fun secureIdGenerator(): IdGenerator {
        val ulid = UlidGenerator(Clock.System, SecureRandom().asKotlinRandom())
        return object : IdGenerator {
            override fun nextOpId() = ulid.nextOpId()
            override fun nextBoardId() = ulid.nextBoardId()
            override fun nextPageId() = ulid.nextPageId()
            override fun nextElementId() = ulid.nextElementId()
            override fun nextUserId() = ulid.nextUserId()
            override fun nextRunId() = ulid.nextRunId()
        }
    }

    private companion object {
        val ULID_TEACHER_REGEX = Regex("^u_[0-7][0-9A-HJKMNP-TV-Z]{25}$")
        val SCHEMA_USER_REGEX = Regex("^u_[A-Za-z0-9]{1,40}$")
    }
}

private object InstrumentedDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
