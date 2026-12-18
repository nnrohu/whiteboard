package com.chalkmate.core.domain.api

import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.PageId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SessionSettingsTest {
    @Test
    fun `defaults start with pen, ink default, highlight yellow, and no saved location`() {
        val settings = SessionSettings()
        assertNull(settings.lastBoardId)
        assertNull(settings.lastPageId)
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
}
