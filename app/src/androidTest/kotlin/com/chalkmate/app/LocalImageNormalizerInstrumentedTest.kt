package com.chalkmate.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class LocalImageNormalizerInstrumentedTest {
    @Test
    fun normalizeImageBytesAppliesExifRotationCapsTo1600x900AndStripsMetadata() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val tempJpeg = File.createTempFile("exif_test_", ".jpg", context.cacheDir)
        try {
            val source = Bitmap.createBitmap(2400, 1800, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(20, 90, 200))
            }
            try {
                tempJpeg.outputStream().use { out ->
                    assertTrue(source.compress(Bitmap.CompressFormat.JPEG, 90, out))
                }
            } finally {
                source.recycle()
            }

            ExifInterface(tempJpeg.absolutePath).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                setAttribute(ExifInterface.TAG_GPS_LATITUDE, "28/1,36/1,50/1")
                setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
                saveAttributes()
            }

            val normalized = normalizeImageBytes(tempJpeg.readBytes()).getOrThrow()
            assertEquals(675, normalized.widthPx)
            assertEquals(900, normalized.heightPx)
            assertContentEquals(PNG_SIGNATURE, normalized.pngBytes.copyOfRange(0, PNG_SIGNATURE.size))

            val outputBitmap = BitmapFactory.decodeByteArray(normalized.pngBytes, 0, normalized.pngBytes.size)
            try {
                assertEquals(675, outputBitmap.width)
                assertEquals(900, outputBitmap.height)
            } finally {
                outputBitmap.recycle()
            }

            val outputExif = ExifInterface(ByteArrayInputStream(normalized.pngBytes))
            assertNull(outputExif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
            assertEquals(
                ExifInterface.ORIENTATION_UNDEFINED,
                outputExif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED),
            )
        } finally {
            tempJpeg.delete()
        }
    }

    @Test
    fun normalizePickedImageRejectsNonContentScheme(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val result = normalizePickedImage(context, android.net.Uri.parse("file:///etc/passwd"), Dispatchers.IO)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    private companion object {
        val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    }
}
