package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.ExportedBackup
import com.chalkmate.core.domain.api.ImportedBoardResult
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PowerToolsFixturesTest {
    @Test
    fun `all PowerToolsFixtures scenarios replay cleanly under UndoRedoHistory`() {
        PowerToolsFixtures.allNamed().forEach { (name, ops) ->
            val snapshot = UndoRedoHistory.rebuild(PowerToolsFixtures.BOARD_ID, ops)
            assertTrue(snapshot.board.pages.isNotEmpty(), "Expected live pages for $name")
        }
        val zOrderOps = PowerToolsFixtures.allNamed().getValue("zOrderUndoRedo")
        val reorderedPage = UndoRedoHistory.rebuild(PowerToolsFixtures.BOARD_ID, zOrderOps).board.pages.single()
        assertIs<Element.Stroke>(reorderedPage.elements.last())
        assertTrue(PowerToolsFixtures.corruptZipBytes().isNotEmpty())
    }

    @Test
    fun `backup fakes record calls, inject failures, and reset cleanly`() = runTest {
        val exporter = FakeBoardBackupExporter()
        val importer = FakeBoardBackupImporter()
        val boardId = BoardId("b_1")

        assertTrue(exporter.exportBackup(boardId).isSuccess)
        assertEquals(listOf(boardId), exporter.calls)
        exporter.failNextWith(IllegalStateException("disk full"))
        assertTrue(exporter.exportBackup(boardId).isFailure)
        val custom = ExportedBackup("fake://b.chalkmate", "b.chalkmate", sizeBytes = 12L)
        exporter.succeedNextWith(custom)
        assertEquals(custom, exporter.exportBackup(boardId).getOrThrow())
        exporter.reset()
        assertTrue(exporter.calls.isEmpty())

        assertTrue(importer.importBackup("content://doc/1").isSuccess)
        assertEquals(listOf("content://doc/1"), importer.calls)
        importer.failNextWith(IllegalArgumentException("bad zip"))
        assertTrue(importer.importBackup("content://doc/2").isFailure)
        val customImport = ImportedBoardResult(BoardId("b_2"), "Bio", pageCount = 2, opCount = 4, assetCount = 1)
        importer.succeedNextWith(customImport)
        assertEquals(customImport, importer.importBackup("content://doc/3").getOrThrow())
        importer.reset()
        assertTrue(importer.calls.isEmpty())
    }
}
