package com.chalkmate.core.testing.api

import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FakeBoardReaderTest {
    @Test
    fun `emits initial boards and reacts to set, remove, and clear`() = runTest {
        val board1 = Board(BoardId("b_1"), listOf(Page(PageId("p_1"))))
        val board2 = Board(BoardId("b_2"), listOf(Page(PageId("p_2"))))
        val reader = FakeBoardReader(listOf(board1))

        assertEquals(listOf(board1.id), reader.observeBoardIds().first())
        assertEquals(board1, reader.getBoard(board1.id))
        assertEquals(board1, reader.observeBoard(board1.id).first())
        assertNull(reader.getBoard(board2.id))

        reader.setBoard(board2)
        assertEquals(listOf(board1.id, board2.id), reader.observeBoardIds().first())
        assertEquals(board2, reader.observeBoard(board2.id).first())

        val updatedBoard1 = board1.copy(pages = board1.pages + Page(PageId("p_3")))
        reader.setBoard(updatedBoard1)
        assertEquals(updatedBoard1, reader.getBoard(board1.id))

        reader.removeBoard(board1.id)
        assertNull(reader.observeBoard(board1.id).first())
        assertEquals(listOf(board2.id), reader.observeBoardIds().first())

        reader.clear()
        assertEquals(emptyList(), reader.observeBoardIds().first())
        assertNull(reader.getBoard(board2.id))
    }
}
