package com.chalkmate.app

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class AppBoardThumbnailProviderTest {
    @Test
    fun `thumbnail target size fits within 320x180 preserving aspect without upscaling`() {
        assertEquals(320 to 180, computeThumbnailTargetSize(1600, 900))
        assertEquals(320 to 180, computeThumbnailTargetSize(640, 360))
        assertEquals(240 to 180, computeThumbnailTargetSize(1200, 900))
        assertEquals(160 to 120, computeThumbnailTargetSize(160, 120))
        assertEquals(135 to 180, computeThumbnailTargetSize(600, 800))
    }

    @Test
    fun `thumbnail sample size downsamples large cached pages as powers of two`() {
        assertEquals(1, computeThumbnailSampleSize(320, 180))
        assertEquals(4, computeThumbnailSampleSize(1280, 720))
        assertEquals(4, computeThumbnailSampleSize(1600, 900))
        assertEquals(8, computeThumbnailSampleSize(3200, 1800))
        assertEquals(1, computeThumbnailSampleSize(0, -1))
    }
}
