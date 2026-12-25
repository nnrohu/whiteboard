package com.chalkmate.core.ink

import android.graphics.Matrix
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.ink.api.InkPdfExporter
import com.chalkmate.core.ink.internal.resolveElementMatrix
import com.chalkmate.core.model.Bounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ElementRotationMatrixInstrumentedTest {
    @Test
    fun returnsSameMatrixWhenUnrotatedAndRotatesAroundBoundsCenter() {
        val identity = Matrix()
        val bounds = Bounds(100.0, 200.0, 200.0, 100.0)
        assertSame(identity, resolveElementMatrix(identity, bounds, null))
        assertSame(identity, resolveElementMatrix(identity, bounds, 0.0))

        val rotated = resolveElementMatrix(identity, bounds, 90.0)
        val point = floatArrayOf(300f, 250f)
        rotated.mapPoints(point)
        assertEquals(200f, point[0], 0.01f)
        assertEquals(350f, point[1], 0.01f)
    }

    @Test
    fun pdfPageRectReservesHeaderAndFooterSpaceWithoutClipping() {
        val plainRect = InkPdfExporter.computePdfPageRect(hasHeader = false, hasFooter = false)
        val metaRect = InkPdfExporter.computePdfPageRect(hasHeader = true, hasFooter = true)
        assertTrue(metaRect.top >= InkPdfExporter.MARGIN_PT + HEADER_RESERVE_PT)
        assertTrue(
            metaRect.bottom <= InkPdfExporter.A4_LANDSCAPE_HEIGHT_PT - InkPdfExporter.MARGIN_PT - FOOTER_RESERVE_PT,
        )
        assertEquals(plainRect.width() / plainRect.height(), metaRect.width() / metaRect.height(), FLOAT_TOLERANCE)
        assertEquals(EXPECTED_ASPECT, metaRect.width() / metaRect.height(), FLOAT_TOLERANCE)
    }

    private companion object {
        const val HEADER_RESERVE_PT = 20f
        const val FOOTER_RESERVE_PT = 18f
        const val FLOAT_TOLERANCE = 0.01f
        const val EXPECTED_ASPECT = 16f / 9f
    }
}
