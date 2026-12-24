package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardTemplate
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BetaPolishFixturesAndFakesTest {
    @Test
    fun `template and duplicate fixtures replay cleanly and share asset id`() = runTest {
        val (templateBoardId, templateOps) = BetaPolishFixtures.templateBoardOps(BoardTemplate.RULED_LESSON)
        val templateSnapshot = UndoRedoHistory.rebuild(templateBoardId, templateOps)
        assertEquals("Ruled lesson", templateSnapshot.board.title)
        assertEquals(3, templateSnapshot.board.pages.size)

        val (copyBoardId, copyOps) = BetaPolishFixtures.duplicateBoardWithSharedAssetOps()
        assertNotEquals(BetaPolishFixtures.SOURCE_BOARD_ID, copyBoardId)
        val copySnapshot = UndoRedoHistory.rebuild(copyBoardId, copyOps)
        assertEquals("Physics Unit 2 copy", copySnapshot.board.title)
        assertEquals(2, copySnapshot.board.pages.size)
        val copyAssetIds = copySnapshot.board.pages
            .flatMap { it.elements }
            .filterIsInstance<Element.Image>()
            .map { it.assetId }
            .toSet()
        assertEquals(BetaPolishFixtures.sourceBoardAssetIds(), copyAssetIds)
        assertEquals(setOf(BetaPolishFixtures.SHARED_ASSET_ID), copyAssetIds)
    }

    @Test
    fun `sample thumbnail png bytes start with png signature and are copied defensively`() {
        val first = BetaPolishFixtures.sampleThumbnailPngBytes()
        assertEquals(0x89.toByte(), first[0])
        assertEquals('P'.code.toByte(), first[1])
        assertEquals('N'.code.toByte(), first[2])
        assertEquals('G'.code.toByte(), first[3])
        first[0] = 0x00
        assertEquals(0x89.toByte(), BetaPolishFixtures.sampleThumbnailPngBytes()[0])
    }

    @Test
    fun `FakeBoardThumbnailProvider tracks calls, copies bytes, injects failures, holds, and resets`() = runTest {
        val fake = FakeBoardThumbnailProvider()
        val boardId = BoardId("b_thumb01")
        val bytes = BetaPolishFixtures.sampleThumbnailPngBytes()

        assertNull(fake.loadThumbnailPng(boardId))
        fake.setThumbnail(boardId, bytes)
        bytes[0] = 0x00
        val loaded = requireNotNull(fake.loadThumbnailPng(boardId))
        assertContentEquals(BetaPolishFixtures.sampleThumbnailPngBytes(), loaded)
        loaded[0] = 0x00
        assertContentEquals(BetaPolishFixtures.sampleThumbnailPngBytes(), fake.loadThumbnailPng(boardId))

        fake.failNextWith(IllegalStateException("cache unreadable"))
        assertFailsWith<IllegalStateException> { fake.loadThumbnailPng(boardId) }
        assertContentEquals(BetaPolishFixtures.sampleThumbnailPngBytes(), fake.loadThumbnailPng(boardId))

        val gate = fake.hold()
        val pending = async { fake.loadThumbnailPng(boardId) }
        testScheduler.runCurrent()
        assertTrue(pending.isActive)
        gate.complete(Unit)
        fake.release()
        assertContentEquals(BetaPolishFixtures.sampleThumbnailPngBytes(), pending.await())
        assertEquals(6, fake.calls.size)

        fake.reset()
        assertTrue(fake.calls.isEmpty())
        assertNull(fake.loadThumbnailPng(boardId))
    }
}
