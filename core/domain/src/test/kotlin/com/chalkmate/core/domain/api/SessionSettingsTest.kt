package com.chalkmate.core.domain.api

import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.Ulid
import com.chalkmate.core.model.UserId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionSettingsTest {
    @Test
    fun `defaults start with pen, ink default, highlight yellow, and no saved location`() {
        val settings = SessionSettings()
        assertNull(settings.lastBoardId)
        assertNull(settings.lastPageId)
        assertEquals(emptyMap(), settings.lastPageByBoard)
        assertFalse(settings.startOnHome)
        assertEquals(DrawingTool.PEN, settings.selectedTool)
        assertEquals(DrawingTool.PEN, settings.lastInkingTool)
        assertEquals(DrawingTool.PEN, settings.activePaletteTool)
        assertEquals(ColorToken("ink.default"), settings.penColor)
        assertEquals(ColorToken("highlight.yellow"), settings.highlighterColor)
        assertEquals(ColorToken("ink.default"), settings.activeColor)
    }

    @Test
    fun `each tool remembers its own colour and eraser preserves the last inking palette`() {
        val inkBlue = ColorToken("ink.blue")
        val highlightPink = ColorToken("highlight.pink")

        val updated = SessionSettings()
            .withToolColor(DrawingTool.PEN, inkBlue)
            .withSelectedTool(DrawingTool.HIGHLIGHTER)
            .withToolColor(DrawingTool.HIGHLIGHTER, highlightPink)
            .withSelectedTool(DrawingTool.ERASER)

        assertEquals(DrawingTool.ERASER, updated.selectedTool)
        assertEquals(DrawingTool.HIGHLIGHTER, updated.lastInkingTool)
        assertEquals(DrawingTool.HIGHLIGHTER, updated.activePaletteTool)
        assertEquals(highlightPink, updated.activeColor)
        assertEquals(highlightPink, updated.colorFor(DrawingTool.ERASER))

        val backToPen = updated.withSelectedTool(DrawingTool.PEN)
        assertEquals(DrawingTool.PEN, backToPen.activePaletteTool)
        assertEquals(inkBlue, backToPen.activeColor)
        assertEquals(highlightPink, backToPen.colorFor(DrawingTool.HIGHLIGHTER))

        val swatchFromEraser = updated.selectInkingToolAndColor(DrawingTool.PEN, ColorToken("ink.red"))
        assertEquals(DrawingTool.PEN, swatchFromEraser.selectedTool)
        assertEquals(DrawingTool.PEN, swatchFromEraser.lastInkingTool)
        assertEquals(ColorToken("ink.red"), swatchFromEraser.penColor)
        assertEquals(highlightPink, swatchFromEraser.highlighterColor)
    }

    @Test
    fun `last location updates board and page while invalid eraser transitions throw`() {
        val boardId = BoardId("b_1")
        val pageId = PageId("p_2")
        val located = SessionSettings().withLastLocation(boardId, pageId)
        assertEquals(boardId, located.lastBoardId)
        assertEquals(pageId, located.lastPageId)

        assertFailsWith<IllegalArgumentException> {
            SessionSettings(lastInkingTool = DrawingTool.ERASER)
        }
        assertFailsWith<IllegalArgumentException> {
            SessionSettings().withToolColor(DrawingTool.ERASER, ColorToken("ink.default"))
        }
        assertFailsWith<IllegalArgumentException> {
            SessionSettings().selectInkingToolAndColor(DrawingTool.ERASER, ColorToken("ink.default"))
        }

        val root = IllegalStateException("root")
        val caught = assertFailsWith<IllegalArgumentException> {
            throw InvalidCanvasOpException("bad revertsOpId", root)
        }
        assertEquals("bad revertsOpId", caught.message)
        assertEquals(root, caught.cause)
    }

    @Test
    fun `stylusOnly defaults false, updates cleanly, and corrupt error carries boardId`() {
        val initial = SessionSettings()
        assertFalse(initial.stylusOnly)
        val enabled = initial
            .withToolColor(DrawingTool.PEN, ColorToken("ink.blue"))
            .withStylusOnly(true)
        assertTrue(enabled.stylusOnly)
        assertEquals(ColorToken("ink.blue"), enabled.penColor)
        assertFalse(enabled.withStylusOnly(false).stylusOnly)

        val boardId = BoardId("b_99")
        val cause = IllegalArgumentException("bad json")
        val corrupt = assertFailsWith<CorruptOpLogException> {
            throw CorruptOpLogException(boardId, "Row 42 undecodable", cause)
        }
        assertEquals(boardId, corrupt.boardId)
        assertEquals("Row 42 undecodable", corrupt.message)
        assertEquals(cause, corrupt.cause)

        val stubGenerator = object : IdGenerator {
            override fun nextOpId(): OpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T9W")
            override fun nextBoardId(): BoardId = BoardId("b_1")
            override fun nextPageId(): PageId = PageId("p_1")
            override fun nextElementId(): ElementId = ElementId("e_1")
            override fun nextUserId(): UserId = UserId("u_1")
            override fun nextRunId(): RunId = RunId("run_1")
        }
        assertTrue(Ulid.isValid(stubGenerator.nextGroupId().value))

        val writerMethods = OpLogWriter::class.java.declaredMethods.map { it.name }.toSet()
        assertEquals(setOf("append", "appendAll"), writerMethods)
    }

    @Test
    fun `lastPageFor reads per-board map and falls back to legacy lastPageId`() {
        val boardA = BoardId("b_1")
        val boardB = BoardId("b_2")
        val pageA1 = PageId("p_1")
        val pageB2 = PageId("p_2")

        val legacy = SessionSettings(lastBoardId = boardA, lastPageId = pageA1)
        assertEquals(pageA1, legacy.lastPageFor(boardA))
        assertNull(legacy.lastPageFor(boardB))

        val explicit = SessionSettings(
            lastBoardId = boardA,
            lastPageId = pageA1,
            lastPageByBoard = mapOf(boardA to pageB2, boardB to pageB2),
        )
        assertEquals(pageB2, explicit.lastPageFor(boardA))
        assertEquals(pageB2, explicit.lastPageFor(boardB))
        assertNull(explicit.lastPageFor(BoardId("b_3")))
    }

    @Test
    fun `withLastLocation records per-board page and clears startOnHome`() {
        val boardA = BoardId("b_1")
        val boardB = BoardId("b_2")
        val pageA = PageId("p_1")
        val pageB = PageId("p_2")

        val onHome = SessionSettings().withStartOnHome(true)
        assertTrue(onHome.startOnHome)

        val openedA = onHome.withLastLocation(boardA, pageA)
        assertEquals(boardA, openedA.lastBoardId)
        assertEquals(pageA, openedA.lastPageId)
        assertEquals(mapOf(boardA to pageA), openedA.lastPageByBoard)
        assertFalse(openedA.startOnHome)

        val openedB = openedA.withLastLocation(boardB, pageB)
        assertEquals(boardB, openedB.lastBoardId)
        assertEquals(pageB, openedB.lastPageId)
        assertEquals(mapOf(boardA to pageA, boardB to pageB), openedB.lastPageByBoard)
        assertFalse(openedB.startOnHome)
    }

    @Test
    fun `withoutBoard clears active board and sets startOnHome while preserving other boards`() {
        val boardA = BoardId("b_1")
        val boardB = BoardId("b_2")
        val pageA = PageId("p_1")
        val pageB = PageId("p_2")

        val state = SessionSettings()
            .withLastLocation(boardA, pageA)
            .withLastLocation(boardB, pageB)

        val removedOther = state.withoutBoard(boardA)
        assertEquals(boardB, removedOther.lastBoardId)
        assertEquals(pageB, removedOther.lastPageId)
        assertEquals(mapOf(boardB to pageB), removedOther.lastPageByBoard)
        assertFalse(removedOther.startOnHome)

        val removedActive = state.withoutBoard(boardB)
        assertNull(removedActive.lastBoardId)
        assertNull(removedActive.lastPageId)
        assertEquals(mapOf(boardA to pageA), removedActive.lastPageByBoard)
        assertTrue(removedActive.startOnHome)
        assertEquals(pageA, removedActive.lastPageFor(boardA))
        assertNull(removedActive.lastPageFor(boardB))
    }
}
