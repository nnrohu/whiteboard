package com.chalkmate.core.ink.api

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.StrokePoint
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class PowerToolsInkTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val palette = InkSurfacePalette(
        pageColor = Color.White,
        isDarkTheme = false,
        strokeColors = mapOf(
            "ink.red" to Color(0xFFFF0000),
            "ink.blue" to Color(0xFF0000FF),
        ),
    )

    @Test
    fun configuredPenAndHighlighterWidthsRoundTripThroughWetBrushMapping() {
        PenWidthPreset.entries.forEach { preset ->
            val brush = InkBrushes.createWetInkBrush(
                family = BrushFamily.PEN,
                opaqueColorArgb = 0xFF111827.toInt(),
                sizePageUnits = preset.widthPageUnits.toFloat(),
            )
            assertEquals(preset.widthPageUnits.toFloat(), brush.size)
            assertEquals(preset.widthPageUnits, InkBrushes.toModelBrush(brush, ColorToken("ink.default")).size)
        }
        HighlighterWidthPreset.entries.forEach { preset ->
            val brush = InkBrushes.createWetInkBrush(
                family = BrushFamily.HIGHLIGHTER,
                opaqueColorArgb = 0xFFFEF08A.toInt(),
                sizePageUnits = preset.widthPageUnits.toFloat(),
            )
            assertEquals(preset.widthPageUnits.toFloat(), brush.size)
            assertEquals(preset.widthPageUnits, InkBrushes.toModelBrush(brush, ColorToken("highlight.yellow")).size)
        }
    }

    @Test
    fun pngExporterHonorsInterleavedStrokeOverShapeZOrder() {
        val redStroke = Element.Stroke(
            id = ElementId("e_red"),
            bounds = Bounds(100.0, 100.0, 400.0, 40.0),
            brush = Brush(BrushFamily.PEN, size = 30.0, color = ColorToken("ink.red")),
            points = listOf(
                StrokePoint(100.0, 120.0, p = 0.8, t = 0L),
                StrokePoint(500.0, 120.0, p = 0.8, t = 32L),
            ),
        )
        val blueRect = Element.Shape(
            id = ElementId("e_rect"),
            bounds = Bounds(200.0, 60.0, 200.0, 120.0),
            shape = ShapeKind.RECTANGLE,
            style = ShapeStyle(stroke = ColorToken("ink.blue"), fill = ColorToken("ink.blue"), strokeWidth = 8.0),
        )

        val frontFile = File(context.cacheDir, "zorder_front.png")
        val backFile = File(context.cacheDir, "zorder_back.png")
        try {
            InkPngExporter.exportPageToPng(
                page = Page(PageId("p_1"), PageBackground.PLAIN, elements = listOf(blueRect, redStroke)),
                outputFile = frontFile,
                palette = palette,
            )
            val frontBmp = BitmapFactory.decodeFile(frontFile.absolutePath)
            val frontBorder = frontBmp.getPixel(200, 120)
            val frontFill = frontBmp.getPixel(300, 120)
            frontBmp.recycle()

            InkPngExporter.exportPageToPng(
                page = Page(PageId("p_1"), PageBackground.PLAIN, elements = listOf(redStroke, blueRect)),
                outputFile = backFile,
                palette = palette,
            )
            val backBmp = BitmapFactory.decodeFile(backFile.absolutePath)
            val backBorder = backBmp.getPixel(200, 120)
            val backFill = backBmp.getPixel(300, 120)
            backBmp.recycle()

            // Opaque stroke over opaque rectangle border vs opaque rectangle border over stroke.
            assertTrue(android.graphics.Color.red(frontBorder) > android.graphics.Color.blue(frontBorder))
            assertTrue(android.graphics.Color.blue(backBorder) > android.graphics.Color.red(backBorder))
            // Translucent (~22%) rectangle fill over stroke still shifts blue up and red down.
            assertTrue(android.graphics.Color.blue(backFill) > android.graphics.Color.blue(frontFill))
            assertTrue(android.graphics.Color.red(backFill) < android.graphics.Color.red(frontFill))
        } finally {
            frontFile.delete()
            backFile.delete()
        }
    }
}
