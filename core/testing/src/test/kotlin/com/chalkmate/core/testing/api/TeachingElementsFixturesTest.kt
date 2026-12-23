package com.chalkmate.core.testing.api

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TeachingElementsFixturesTest {
    @Test
    fun `fakeLocalImageAssetStore supports put, get, delete, orphan cleanup, failure injection, and reset`() = runTest {
        val store = FakeLocalImageAssetStore()
        val keep = AssetId("a_keep1")
        val drop = AssetId("a_drop2")
        val png = FakeLocalImageAssetStore.MINIMAL_PNG_BYTES

        assertTrue(store.putPng(keep, png).isSuccess)
        assertContentEquals(png, store.getPngBytes(keep))
        store.seed(drop, png)
        assertEquals(setOf(keep, drop), store.listAssetIds())

        val err = IllegalStateException("Injected disk error")
        store.failNextPutWith(err)
        assertEquals(err, store.putPng(AssetId("a_fail3"), png).exceptionOrNull())
        assertNull(store.getPngBytes(AssetId("a_fail3")))

        assertEquals(1, store.deleteUnreferenced(setOf(keep)))
        assertEquals(setOf(keep), store.listAssetIds())
        store.deleteAsset(keep)
        assertTrue(store.listAssetIds().isEmpty())

        store.seed(keep)
        store.reset()
        assertTrue(store.listAssetIds().isEmpty())
        assertEquals(0, store.putCount)
        assertEquals(0, store.deleteCount)
    }

    @Test
    fun `teachingElementsFixtures replay cleanly, cover all 5 shapes, Devanagari, image alt, resize and reorder`() {
        TeachingElementsFixtures.allNamed().forEach { (name, ops) ->
            val snapshot = UndoRedoHistory.rebuild(TeachingElementsFixtures.BOARD_ID, ops)
            assertTrue(snapshot.board.pages.size == 2, "Expected 2 pages for $name")
            ops.forEach { op ->
                assertEquals(op, CanvasOpJson.decodeOp(CanvasOpJson.encodeOp(op)), "JSON round-trip failed for $name")
            }
        }

        val full = TeachingElementsFixtures.fullTeachingElementsOps()
        val snapshot = UndoRedoHistory.rebuild(TeachingElementsFixtures.BOARD_ID, full)
        assertEquals(
            listOf(TeachingElementsFixtures.PAGE_2, TeachingElementsFixtures.PAGE_1),
            snapshot.board.pages.map(Page::id),
        )
        val elements = snapshot.board.pages.first { it.id == TeachingElementsFixtures.PAGE_1 }.elements
        val shapes = elements.filterIsInstance<Element.Shape>().map { it.shape }.toSet()
        assertEquals(ShapeKind.entries.toSet(), shapes)
        val text = elements.filterIsInstance<Element.Text>().single()
        assertEquals(TeachingElementsFixtures.HINDI_TEXT, text.text)
        val image = elements.filterIsInstance<Element.Image>().single()
        assertEquals(TeachingElementsFixtures.IMAGE_ALT, image.alt)
        assertTrue(full.any { it is CanvasOp.UpdateElement && it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
        assertIs<CanvasOp.ReorderPages>(full.last())
    }
}
