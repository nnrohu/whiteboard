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
    fun `isAllowedExternalPdfUri allows only external content URIs and rejects self authority`() {
        val self = "com.advik.whiteboard.fileprovider"
        assertTrue(isAllowedExternalPdfUri("content", "com.android.providers.downloads.documents", self))
        assertFalse(isAllowedExternalPdfUri("content", self, self))
        assertFalse(isAllowedExternalPdfUri("content", self.uppercase(), self))
        assertFalse(isAllowedExternalPdfUri("content", null, self))
        assertFalse(isAllowedExternalPdfUri("content", "", self))
        assertFalse(isAllowedExternalPdfUri("content", "   ", self))
        assertFalse(isAllowedExternalPdfUri("file", "localhost", self))
        assertFalse(isAllowedExternalPdfUri("http", "example.com", self))
        assertFalse(isAllowedExternalPdfUri("https", "example.com", self))
        assertFalse(isAllowedExternalPdfUri(null, "com.example.provider", self))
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
