package com.chalkmate.core.testing.api

import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class FakePageThumbnailProviderTest {
    @Test
    fun `tracks calls copies bytes injects one-shot failures and resets`() = runTest {
        val fake = FakePageThumbnailProvider()
        val boardId = BoardId("b_thumb01")
        val page1 = PageId("p_thumb01")
        val page2 = PageId("p_thumb02")
        assertNull(fake.getThumbnailPng(boardId, page1))

        val original = byteArrayOf(1, 2, 3, 4)
        fake.setThumbnail(boardId, page1, original)
        original[0] = 99
        val loaded = fake.getThumbnailPng(boardId, page1)
        assertContentEquals(byteArrayOf(1, 2, 3, 4), loaded)
        loaded!![1] = 88
        assertContentEquals(byteArrayOf(1, 2, 3, 4), fake.getThumbnailPng(boardId, page1))
        assertNull(fake.getThumbnailPng(boardId, page2))

        fake.failNextWith(IOException("disk"))
        assertFailsWith<IOException> { fake.getThumbnailPng(boardId, page1) }
        assertContentEquals(byteArrayOf(1, 2, 3, 4), fake.getThumbnailPng(boardId, page1))
        assertEquals(6, fake.calls.size)

        fake.reset()
        assertEquals(emptyList(), fake.calls)
        assertNull(fake.getThumbnailPng(boardId, page1))
    }
}
