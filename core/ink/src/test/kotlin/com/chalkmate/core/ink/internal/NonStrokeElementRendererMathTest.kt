package com.chalkmate.core.ink.internal

import com.chalkmate.core.ink.api.InkPlaceholderColors
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NonStrokeElementRendererMathTest {
    @Test
    fun `computeArrowHeadWings produces symmetric wings pointing back along line and skips zero length`() {
        assertNull(computeArrowHeadWings(10f, 10f, 10f, 10f, 4f))

        val wings = assertNotNull(computeArrowHeadWings(0f, 0f, 100f, 0f, 4f))
        assertTrue(wings.leftX < 100f && wings.rightX < 100f)
        assertTrue(abs(wings.leftX - wings.rightX) < 1e-3f)
        assertTrue(abs(wings.leftY + wings.rightY) < 1e-3f)
        val leftLen = hypot((wings.leftX - 100f).toDouble(), wings.leftY.toDouble())
        val rightLen = hypot((wings.rightX - 100f).toDouble(), wings.rightY.toDouble())
        assertTrue(abs(leftLen - rightLen) < 1e-3)
        assertTrue(leftLen in 15.9..16.1)
    }

    @Test
    fun `filterNonStrokeElements selects shape, equation, text, and image in order`() {
        val stroke = Element.Stroke(
            ElementId("e_s"),
            Bounds(0.0, 0.0, 10.0, 10.0),
            Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
            listOf(StrokePoint(0.0, 0.0, 0.5, 0L)),
        )
        val shape = Element.Shape(
            ElementId("e_sh"),
            Bounds(10.0, 10.0, 40.0, 40.0),
            ShapeKind.RECTANGLE,
            ShapeStyle(ColorToken("ink.blue")),
        )
        val text = Element.Text(
            ElementId("e_t"),
            Bounds(20.0, 20.0, 80.0, 30.0),
            "Hi",
            TextStyle(TextFont.PRINT, ColorToken("ink.default")),
        )
        val image = Element.Image(ElementId("e_i"), Bounds(30.0, 30.0, 60.0, 60.0), AssetId("a_1"), "Alt")
        val eq = Element.Equation(
            ElementId("e_eq"),
            Bounds(40.0, 40.0, 80.0, 30.0),
            "x^2",
            TextStyle(TextFont.PRINT, ColorToken("ink.default")),
        )

        val filtered = filterNonStrokeElements(listOf(stroke, shape, eq, text, image))
        assertEquals(listOf(shape.id, eq.id, text.id, image.id), filtered.map(Element::id))
    }

    @Test
    fun `placeholder defaults differ between light and dark palettes`() {
        val light = InkPlaceholderColors.defaultFor(isDarkTheme = false)
        val dark = InkPlaceholderColors.defaultFor(isDarkTheme = true)
        assertNotEquals(light.surface, dark.surface)
        assertNotEquals(light.border, dark.border)
        assertNotEquals(light.icon, dark.icon)

        val palette = InkSurfacePalette(
            pageColor = androidx.compose.ui.graphics.Color.White,
            isDarkTheme = false,
            strokeColors = emptyMap(),
        )
        assertEquals(light, palette.placeholderColors)
    }
}
