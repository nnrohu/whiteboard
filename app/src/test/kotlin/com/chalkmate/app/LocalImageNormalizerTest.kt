package com.chalkmate.app

import androidx.exifinterface.media.ExifInterface
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalImageNormalizerTest {
    @Test
    fun `computeExifTransformSpec maps orientation tags accurately`() {
        assertEquals(ExifTransformSpec(), computeExifTransformSpec(ExifInterface.ORIENTATION_NORMAL))
        assertEquals(
            ExifTransformSpec(flipHorizontal = true),
            computeExifTransformSpec(ExifInterface.ORIENTATION_FLIP_HORIZONTAL),
        )
        assertEquals(
            ExifTransformSpec(rotationDegrees = 180f),
            computeExifTransformSpec(ExifInterface.ORIENTATION_ROTATE_180),
        )
        assertEquals(
            ExifTransformSpec(rotationDegrees = 90f),
            computeExifTransformSpec(ExifInterface.ORIENTATION_ROTATE_90),
        )
        assertEquals(
            ExifTransformSpec(rotationDegrees = 270f),
            computeExifTransformSpec(ExifInterface.ORIENTATION_ROTATE_270),
        )
        assertTrue(computeExifTransformSpec(ExifInterface.ORIENTATION_TRANSPOSE).swapsAxes)
        assertTrue(computeExifTransformSpec(ExifInterface.ORIENTATION_TRANSVERSE).flipHorizontal)
        assertFalse(computeExifTransformSpec(ExifInterface.ORIENTATION_NORMAL).swapsAxes)
    }

    @Test
    fun `computeInSampleSize downsamples oversized photos as powers of two`() {
        assertEquals(1, computeInSampleSize(1600, 900))
        assertEquals(1, computeInSampleSize(2400, 1600))
        assertEquals(2, computeInSampleSize(4000, 3000))
        assertEquals(4, computeInSampleSize(8000, 6000))
        assertEquals(1, computeInSampleSize(0, -10))
    }

    @Test
    fun `computeNormalizedTargetSize fits inside 1600x900 preserving aspect without upscaling`() {
        assertEquals(640 to 480, computeNormalizedTargetSize(640, 480))
        assertEquals(1600 to 900, computeNormalizedTargetSize(3200, 1800))
        assertEquals(1200 to 900, computeNormalizedTargetSize(2400, 1800))
        assertEquals(675 to 900, computeNormalizedTargetSize(1800, 2400))
    }
}
