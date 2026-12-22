package com.chalkmate.core.ink.internal

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.Viewport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InkPageBackgroundTest {
    private val lightPalette = InkSurfacePalette(
        pageColor = Color.White,
        isDarkTheme = false,
        strokeColors = mapOf("ink.default" to Color.Black),
        patternLineColor = Color(0xFFD5DCE6),
        patternDotColor = Color(0xFFBAC4D4),
    )

    private val darkPalette = InkSurfacePalette(
        pageColor = Color(0xFF1B2230),
        isDarkTheme = true,
        strokeColors = mapOf("ink.default" to Color(0xFFF1F5F9)),
        patternLineColor = Color(0xFF2D3748),
        patternDotColor = Color(0xFF3E4B61),
    )

    @Test
    fun eachBackgroundRendersDistinctPatternPixelsAtFitAndZoomedInBothThemes() {
        listOf(lightPalette, darkPalette).forEach { palette ->
            val fitBitmaps = PageBackground.entries.associateWith { bg ->
                render(bg, palette, Viewport.FIT)
            }
            val plainHash = pixelDigest(fitBitmaps.getValue(PageBackground.PLAIN))
            assertEquals(palette.pageColor.toArgb(), fitBitmaps.getValue(PageBackground.PLAIN).getPixel(10, 10))
            assertNotEquals(plainHash, pixelDigest(fitBitmaps.getValue(PageBackground.RULED)))
            assertNotEquals(plainHash, pixelDigest(fitBitmaps.getValue(PageBackground.GRID)))
            assertNotEquals(plainHash, pixelDigest(fitBitmaps.getValue(PageBackground.DOTS)))
            assertNotEquals(
                pixelDigest(fitBitmaps.getValue(PageBackground.RULED)),
                pixelDigest(fitBitmaps.getValue(PageBackground.GRID)),
            )

            val zoomedRuled = render(PageBackground.RULED, palette, Viewport(zoom = 2.0, originX = 0.0, originY = 0.0))
            assertTrue(countNonBackgroundPixels(zoomedRuled, palette.pageColor.toArgb()) > 0)
            fitBitmaps.values.forEach(Bitmap::recycle)
            zoomedRuled.recycle()
        }
    }

    private fun render(background: PageBackground, palette: InkSurfacePalette, viewport: Viewport): Bitmap {
        val bitmap = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
        drawPageBackground(Canvas(bitmap), background, palette, bitmap.width, bitmap.height, viewport)
        return bitmap
    }

    private fun countNonBackgroundPixels(bitmap: Bitmap, backgroundArgb: Int): Int {
        var count = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (bitmap.getPixel(x, y) != backgroundArgb) count++
            }
        }
        return count
    }

    private fun pixelDigest(bitmap: Bitmap): Long {
        var hash = 1125899906842597L
        for (y in 0 until bitmap.height step 2) {
            for (x in 0 until bitmap.width step 2) {
                hash = 31L * hash + bitmap.getPixel(x, y).toLong()
            }
        }
        return hash
    }
}
