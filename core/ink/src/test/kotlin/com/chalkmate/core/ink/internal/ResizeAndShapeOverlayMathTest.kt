package com.chalkmate.core.ink.internal

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.ResizeCorner
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ResizeAndShapeOverlayMathTest {
    @Test
    fun `hitTestResizeCorner detects all four padded corners and rejects interior points`() {
        val box = Bounds(200.0, 200.0, 200.0, 120.0)
        val p = SELECTION_BOX_PADDING_PAGE_UNITS
        assertEquals(ResizeCorner.TOP_LEFT, hitTestResizeCorner(box, 200.0 - p, 200.0 - p))
        assertEquals(ResizeCorner.TOP_RIGHT, hitTestResizeCorner(box, 400.0 + p, 200.0 - p))
        assertEquals(ResizeCorner.BOTTOM_LEFT, hitTestResizeCorner(box, 200.0 - p, 320.0 + p))
        assertEquals(ResizeCorner.BOTTOM_RIGHT, hitTestResizeCorner(box, 400.0 + p, 320.0 + p))
        assertNull(hitTestResizeCorner(box, 300.0, 260.0))
    }

    @Test
    fun `resolveDraggedShapeBounds normalizes reverse drag, tap default, and clamps inside page`() {
        val reversed = resolveDraggedShapeBounds(startX = 300.0, startY = 250.0, endX = 100.0, endY = 120.0)
        assertEquals(Bounds(100.0, 120.0, 200.0, 130.0), reversed)

        val tapped = resolveDraggedShapeBounds(startX = 1550.0, startY = 850.0, endX = 1551.0, endY = 851.0)
        assertEquals(120.0, tapped.w)
        assertEquals(120.0, tapped.h)
        assertEquals(Page.WIDTH, tapped.x + tapped.w)
        assertEquals(Page.HEIGHT, tapped.y + tapped.h)

        val tinyDrag = resolveDraggedShapeBounds(startX = 100.0, startY = 100.0, endX = 110.0, endY = 102.0)
        assertEquals(24.0, tinyDrag.w)
        assertEquals(24.0, tinyDrag.h)
    }

    @Test
    fun `hitTestTopmostEditableTextOrImage returns topmost text or image within padded bounds`() {
        val img = Element.Image(ElementId("e_img"), Bounds(100.0, 100.0, 200.0, 150.0), AssetId("a_1"), "Alt")
        val txt = Element.Text(
            ElementId("e_txt"),
            Bounds(150.0, 120.0, 140.0, 60.0),
            "Label",
            TextStyle(TextFont.PRINT, ColorToken("ink.default")),
        )
        assertEquals(txt.id, hitTestTopmostEditableTextOrImage(listOf(img, txt), 200.0, 150.0))
        assertEquals(img.id, hitTestTopmostEditableTextOrImage(listOf(img, txt), 120.0, 230.0))
        assertNull(hitTestTopmostEditableTextOrImage(listOf(img, txt), 600.0, 500.0))
    }
}
