package com.chalkmate.core.ink.api

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ElementRenderersTest {
    private val lightPalette = InkSurfacePalette(
        pageColor = Color.White,
        isDarkTheme = false,
        strokeColors = mapOf(
            "ink.default" to Color(0xFF111827),
            "ink.blue" to Color(0xFF1D4ED8),
            "ink.red" to Color(0xFFB91C1C),
        ),
    )

    @Test
    fun pngAndPdfRenderShapesDevanagariTextImageAndMissingPlaceholder() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(context.cacheDir, "element_renderer_test").apply { mkdirs() }
        val pngFile = File(dir, "elements.png")
        val pdfFile = File(dir, "elements.pdf")
        val assetBitmap = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(34, 139, 34))
        }
        val elements = listOf(
            Element.Shape(
                ElementId("e_line"),
                Bounds(60.0, 60.0, 120.0, 80.0),
                ShapeKind.LINE,
                ShapeStyle(ColorToken("ink.default"), strokeWidth = 4.0),
            ),
            Element.Shape(
                ElementId("e_arrow"),
                Bounds(220.0, 60.0, 140.0, 80.0),
                ShapeKind.ARROW,
                ShapeStyle(ColorToken("ink.red"), strokeWidth = 4.0),
            ),
            Element.Shape(
                ElementId("e_rect"),
                Bounds(400.0, 60.0, 140.0, 90.0),
                ShapeKind.RECTANGLE,
                ShapeStyle(ColorToken("ink.blue"), fill = ColorToken("ink.blue"), strokeWidth = 4.0),
            ),
            Element.Shape(
                ElementId("e_ellipse"),
                Bounds(580.0, 60.0, 140.0, 90.0),
                ShapeKind.ELLIPSE,
                ShapeStyle(ColorToken("ink.blue"), strokeWidth = 4.0),
            ),
            Element.Shape(
                ElementId("e_tri"),
                Bounds(760.0, 60.0, 140.0, 90.0),
                ShapeKind.TRIANGLE,
                ShapeStyle(ColorToken("ink.red"), fill = ColorToken("ink.red"), strokeWidth = 4.0),
            ),
            Element.Text(
                ElementId("e_txt"),
                Bounds(60.0, 220.0, 600.0, 100.0),
                "नमस्ते कक्षा",
                TextStyle(TextFont.PRINT, ColorToken("ink.default"), size = 48.0),
            ),
            Element.Equation(
                ElementId("e_eq"),
                Bounds(60.0, 620.0, 900.0, 120.0),
                """x = \frac{-b \pm \sqrt{b^2 - 4ac}}{2a}""",
                TextStyle(TextFont.PRINT, ColorToken("ink.blue"), size = 48.0),
            ),
            Element.Image(
                ElementId("e_imgOk"),
                Bounds(80.0, 400.0, 200.0, 150.0),
                AssetId("a_present1"),
                "Green diagram",
            ),
            Element.Image(
                ElementId("e_imgMissing"),
                Bounds(360.0, 400.0, 200.0, 150.0),
                AssetId("a_missing1"),
                "Missing diagram",
            ),
        )
        val page = Page(PageId("p_1"), PageBackground.PLAIN, elements = elements)
        val provider = InkImageProvider { id -> if (id.value == "a_present1") assetBitmap else null }

        try {
            val pngResult = InkPngExporter.exportPageToPng(page, pngFile, lightPalette, imageProvider = provider)
            assertTrue(pngResult.sizeBytes > 0L)
            val decoded = BitmapFactory.decodeFile(pngFile.absolutePath)
            assertNotEquals(android.graphics.Color.WHITE, decoded.getPixel(180, 475))
            assertNotEquals(android.graphics.Color.WHITE, decoded.getPixel(460, 475))
            assertNotEquals(android.graphics.Color.WHITE, decoded.getPixel(470, 105))
            var hasEquationInk = false
            for (y in 620 until 720) {
                for (x in 60 until 700) {
                    if (decoded.getPixel(x, y) != android.graphics.Color.WHITE) {
                        hasEquationInk = true
                        break
                    }
                }
                if (hasEquationInk) break
            }
            assertTrue("Expected rendered equation pixels inside (60..700, 620..720)", hasEquationInk)
            decoded.recycle()

            val pdfResult = InkPdfExporter.exportBoardToPdf(
                Board(BoardId("b_1"), listOf(page)),
                pdfFile,
                lightPalette,
                imageProvider = provider,
            )
            assertTrue(pdfResult.sizeBytes > 0L)
        } finally {
            assetBitmap.recycle()
            dir.deleteRecursively()
        }
    }
}
