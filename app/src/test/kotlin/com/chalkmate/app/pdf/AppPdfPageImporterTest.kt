package com.chalkmate.app.pdf

import com.chalkmate.app.MAX_BOARD_IMAGE_HEIGHT_PX
import com.chalkmate.app.MAX_BOARD_IMAGE_WIDTH_PX
import com.chalkmate.app.di.AppModule
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AppPdfPageImporterTest {
    @Test
    fun `isAllowedPdfImportUri allows only content URIs with non-blank authority`() {
        assertTrue(isAllowedPdfImportUri("content", "com.android.providers.downloads.documents"))
        assertFalse(isAllowedPdfImportUri("content", null))
        assertFalse(isAllowedPdfImportUri("content", ""))
        assertFalse(isAllowedPdfImportUri("content", "   "))
        assertFalse(isAllowedPdfImportUri("file", "localhost"))
        assertFalse(isAllowedPdfImportUri("http", "example.com"))
        assertFalse(isAllowedPdfImportUri("https", "example.com"))
        assertFalse(isAllowedPdfImportUri(null, "com.example.provider"))
    }

    @Test
    fun `computePdfRenderSize preserves aspect ratio and fits within 1600x900`() {
        assertEquals(
            MAX_BOARD_IMAGE_WIDTH_PX to MAX_BOARD_IMAGE_HEIGHT_PX,
            computePdfRenderSize(pageWidthPt = 720, pageHeightPt = 405),
        )
        assertEquals(
            695 to MAX_BOARD_IMAGE_HEIGHT_PX,
            computePdfRenderSize(pageWidthPt = 612, pageHeightPt = 792),
        )
        assertEquals(
            MAX_BOARD_IMAGE_WIDTH_PX to MAX_BOARD_IMAGE_HEIGHT_PX,
            computePdfRenderSize(pageWidthPt = 3_200, pageHeightPt = 1_800),
        )
        val coerced = computePdfRenderSize(pageWidthPt = 0, pageHeightPt = -10)
        assertTrue(coerced.first in 1..MAX_BOARD_IMAGE_WIDTH_PX)
        assertTrue(coerced.second in 1..MAX_BOARD_IMAGE_HEIGHT_PX)
    }

    @Test
    fun `provideElementClipboard returns working independent in-memory instance`() {
        val clipboard = AppModule.provideElementClipboard()
        assertNotNull(clipboard)
        assertEquals(null, clipboard.get())
    }
}
