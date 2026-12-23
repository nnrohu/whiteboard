package com.chalkmate.core.ink.api

import android.graphics.Bitmap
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
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor

@RunWith(AndroidJUnit4::class)
class InkPngExporterTest {
    private val lightPalette = InkSurfacePalette(
        pageColor = Color.White,
        isDarkTheme = false,
        strokeColors = mapOf(
            "ink.default" to Color(0xFF111827),
            "ink.blue" to Color(0xFF1D4ED8),
            "highlight.yellow" to Color(0xFFFEF08A),
        ),
        patternLineColor = Color(0xFFD5DCE6),
        patternDotColor = Color(0xFFBAC4D4),
    )

    @Test
    fun exportsExact1600x900LightPaperPngsForEveryBackgroundAtomically() {
        val dir = testDir("backgrounds")
        val digests = PageBackground.entries.associateWith { background ->
            val outputFile = File(dir, "${background.name.lowercase()}.png")
            val page = Page(id = PageId("p_${background.name.lowercase()}"), background = background)
            val result = InkPngExporter.exportPageToPng(page, outputFile, lightPalette)
            assertEquals(InkPngExporter.PAGE_WIDTH_PX, result.widthPx)
            assertEquals(InkPngExporter.PAGE_HEIGHT_PX, result.heightPx)
            assertEquals(outputFile.length(), result.sizeBytes)
            assertTrue(result.sizeBytes > 0L)
            assertFalse(File(dir, "${outputFile.name}.tmp").exists())

            val decoded = BitmapFactory.decodeFile(outputFile.absolutePath)
            try {
                assertEquals(1600, decoded.width)
                assertEquals(900, decoded.height)
                assertEquals(AndroidColor.WHITE, decoded.getPixel(10, 10))
                pixelDigest(decoded)
            } finally {
                decoded.recycle()
            }
        }

        val plainDigest = digests.getValue(PageBackground.PLAIN)
        assertNotEquals(plainDigest, digests.getValue(PageBackground.RULED))
        assertNotEquals(plainDigest, digests.getValue(PageBackground.GRID))
        assertNotEquals(plainDigest, digests.getValue(PageBackground.DOTS))
        assertNotEquals(digests.getValue(PageBackground.RULED), digests.getValue(PageBackground.GRID))

        val overrideFile = File(dir, "override.png")
        InkPngExporter.exportPageToPng(
            page = Page(id = PageId("p_override"), background = PageBackground.PLAIN),
            outputFile = overrideFile,
            palette = lightPalette,
            background = PageBackground.RULED,
        )
        val overrideBitmap = BitmapFactory.decodeFile(overrideFile.absolutePath)
        try {
            assertEquals(digests.getValue(PageBackground.RULED), pixelDigest(overrideBitmap))
        } finally {
            overrideBitmap.recycle()
        }
        dir.deleteRecursively()
    }

    @Test
    fun compositesHighlighterWithModulateOverPenWithoutOpaqueBoxAndOverwritesExistingFile() {
        val dir = testDir("highlighter").apply { mkdirs() }
        val outputFile = File(dir, "page.png")
        outputFile.writeBytes(byteArrayOf(1, 2, 3))

        val pen = sampleStroke("e_pen", BrushFamily.PEN, "ink.blue", 4.0, 200.0, 1400.0, 450.0)
        val highlighter = sampleStroke("e_hl", BrushFamily.HIGHLIGHTER, "highlight.yellow", 24.0, 250.0, 1350.0, 450.0)
        val page = Page(
            id = PageId("p_hl"),
            background = PageBackground.PLAIN,
            elements = listOf(pen, highlighter),
        )

        InkPngExporter.exportPageToPng(page, outputFile, lightPalette)
        assertFalse(File(dir, "${outputFile.name}.tmp").exists())
        val bitmap = BitmapFactory.decodeFile(outputFile.absolutePath)
        try {
            assertEquals(1600, bitmap.width)
            assertEquals(900, bitmap.height)
            assertColorNear(AndroidColor.WHITE, bitmap.getPixel(500, 150), tolerance = 8)
            val hlOnly = bitmap.getPixel(600, 458)
            assertNotEquals(AndroidColor.WHITE, hlOnly)
            val penMinLuma = minRowLuminance(bitmap, 580, 620, 450, halfHeight = 4)
            assertTrue(
                "Expected blue pen ($penMinLuma) darker than highlighter (${luminanceByte(hlOnly)})",
                penMinLuma < luminanceByte(hlOnly),
            )
        } finally {
            bitmap.recycle()
        }
        dir.deleteRecursively()
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDarkPalette() {
        val outputFile = File(testDir("dark"), "dark.png")
        InkPngExporter.exportPageToPng(Page(PageId("p_dark")), outputFile, lightPalette.copy(isDarkTheme = true))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDirectoryAsOutputFile() {
        val dir = testDir("dir_target")
        dir.mkdirs()
        InkPngExporter.exportPageToPng(Page(PageId("p_dir")), dir, lightPalette)
    }

    private fun testDir(name: String): File {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(context.cacheDir, "png_exporter_test/$name")
        dir.deleteRecursively()
        return dir
    }

    private fun sampleStroke(
        id: String,
        family: BrushFamily,
        token: String,
        size: Double,
        startX: Double,
        endX: Double,
        y: Double,
    ): Element.Stroke = Element.Stroke(
        id = ElementId(id),
        bounds = Bounds(x = startX, y = y - size, w = endX - startX, h = size * 2.0),
        brush = Brush(family = family, size = size, color = ColorToken(token)),
        points = (0..20).map { step ->
            val x = startX + (endX - startX) * (step / 20.0)
            StrokePoint(x = x, y = y, p = if (family == BrushFamily.PEN) 0.5 else null, t = step * 8L)
        },
    )

    private fun pixelDigest(bitmap: Bitmap): Long {
        var hash = 1125899906842597L
        for (y in 0 until bitmap.height step 4) {
            for (x in 0 until bitmap.width step 4) {
                hash = 31L * hash + bitmap.getPixel(x, y).toLong()
            }
        }
        return hash
    }

    private fun minRowLuminance(bitmap: Bitmap, startX: Int, endX: Int, y: Int, halfHeight: Int): Int {
        var min = 255
        for (px in startX..endX step 2) {
            for (py in (y - halfHeight)..(y + halfHeight)) {
                min = minOf(min, luminanceByte(bitmap.getPixel(px, py)))
            }
        }
        return min
    }

    private fun luminanceByte(argb: Int): Int = (
        0.2126 * AndroidColor.red(argb) +
            0.7152 * AndroidColor.green(argb) +
            0.0722 * AndroidColor.blue(argb)
        ).roundToInt()

    private fun assertColorNear(expected: Int, actual: Int, tolerance: Int) {
        assertTrue(
            "expected=#${Integer.toHexString(expected)} actual=#${Integer.toHexString(actual)}",
            abs(AndroidColor.red(expected) - AndroidColor.red(actual)) <= tolerance &&
                abs(AndroidColor.green(expected) - AndroidColor.green(actual)) <= tolerance &&
                abs(AndroidColor.blue(expected) - AndroidColor.blue(actual)) <= tolerance,
        )
    }
}
