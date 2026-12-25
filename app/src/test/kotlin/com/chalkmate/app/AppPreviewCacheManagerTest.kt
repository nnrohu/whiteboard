package com.chalkmate.app

import com.chalkmate.core.testing.api.FakeDispatcherProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AppPreviewCacheManagerTest {
    @Test
    fun `measures and clears only dry_pages leaving exports intact and invoking memory clear`(@TempDir dir: Path) =
        runTest {
            val cacheDir = dir.toFile()
            var memoryCleared = 0
            val manager = AppPreviewCacheManager(
                cacheDir = cacheDir,
                dispatchers = FakeDispatcherProvider(testScheduler),
                onClearMemoryCaches = { memoryCleared++ },
            )

            assertEquals(0L, manager.getCacheSizeBytes())

            val boardFolder = File(File(cacheDir, "dry_pages"), "b_0123").apply { mkdirs() }
            File(boardFolder, "pg_aa_rev_1.png").writeBytes(ByteArray(120))
            File(boardFolder, "pg_bb_rev_2.png").writeBytes(ByteArray(80))
            val exportFile = File(File(cacheDir, "exports").apply { mkdirs() }, "notes.pdf").apply {
                writeBytes(ByteArray(500))
            }

            assertEquals(200L, manager.getCacheSizeBytes())
            val reclaimed = manager.clearCache()
            assertEquals(200L, reclaimed)
            assertEquals(0L, manager.getCacheSizeBytes())
            assertEquals(1, memoryCleared)
            assertFalse(boardFolder.exists())
            assertTrue(exportFile.exists(), "Sibling exports/ cache must not be deleted")
            assertEquals(500L, exportFile.length())
        }
}
