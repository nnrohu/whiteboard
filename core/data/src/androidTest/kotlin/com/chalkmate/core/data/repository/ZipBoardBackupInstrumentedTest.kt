package com.chalkmate.core.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.data.room.ChalkmateDatabase
import com.chalkmate.core.data.settings.DataStoreSessionSettingsRepository
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.tagsFor
import com.chalkmate.core.domain.api.withBoardTags
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.testing.api.FakeIdGenerator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Verifies real Room + DataStore `.chalkmate` v2 tagged backup round-trip on Android (`TB1`, `S13-05`).
 */
@RunWith(AndroidJUnit4::class)
class ZipBoardBackupInstrumentedTest {
    private lateinit var context: Context
    private lateinit var database: ChalkmateDatabase
    private lateinit var dataStoreFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder<ChalkmateDatabase>(context).build()
        dataStoreFile = context.preferencesDataStoreFile("test_backup_tags_${System.nanoTime()}")
    }

    @After
    fun tearDown() {
        database.close()
        dataStoreFile.delete()
    }

    @Test
    fun taggedBoardRoundTripsThroughRoomAndDataStore() = runTest {
        val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = storeScope, produceFile = { dataStoreFile })
        val settings = DataStoreSessionSettingsRepository(dataStore, InstrumentedDispatchers)
        val repo = RoomBoardRepository(
            dao = database.canvasOpDao(),
            summaryDao = database.boardSummaryDao(),
            transactions = OpLogTransactionRunner { block -> database.withTransaction(block) },
            dispatchers = InstrumentedDispatchers,
        )
        val assets = FileLocalImageAssetStore(File(context.cacheDir, "backup_test_assets"), InstrumentedDispatchers)
        val ids = FakeIdGenerator()
        val service = ZipBoardBackupService(
            opLogReader = repo,
            opLogWriter = repo,
            assetStore = assets,
            idGenerator = ids,
            dispatchers = InstrumentedDispatchers,
            sessionSettingsRepository = settings,
        )
        val boardId = ids.nextBoardId()
        val pageId = ids.nextPageId()
        val now = Instant.parse("2026-12-25T09:00:00Z")
        repo.append(
            CanvasOp.CreatePage(
                ids.nextOpId(),
                boardId,
                pageId,
                Author.System(SystemReason.TEMPLATE),
                PageSpec(0, PageBackground.PLAIN),
                now,
            ),
        )
        settings.updateSettings { it.withBoardTags(boardId, setOf("Geometry", "Term 2")) }

        val outFile = File(context.cacheDir, "tagged_test.chalkmate")
        try {
            assertTrue(service.exportToFile(boardId, outFile).getOrThrow() > 0L)
            val imported = service.importFromStream(outFile.inputStream()).getOrThrow()
            assertNotEquals(boardId, imported.boardId)
            assertEquals(setOf("Geometry", "Term 2"), settings.getSettings().tagsFor(imported.boardId))
        } finally {
            outFile.delete()
            File(context.cacheDir, "backup_test_assets").deleteRecursively()
            storeScope.coroutineContext[Job]!!.cancelAndJoin()
        }
    }

    private object InstrumentedDispatchers : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Main.immediate
        override val io: CoroutineDispatcher = Dispatchers.IO
        override val default: CoroutineDispatcher = Dispatchers.Default
    }
}
