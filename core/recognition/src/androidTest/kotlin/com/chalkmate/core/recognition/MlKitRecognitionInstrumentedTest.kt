package com.chalkmate.core.recognition

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelState
import com.chalkmate.core.recognition.internal.MlKitHandwritingModelManager
import com.chalkmate.core.recognition.internal.MlKitStrokeMapper
import com.chalkmate.core.testing.api.HandwritingFixtures
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies real Android ML Kit Digital Ink initialization and status lookup without triggering any
 * automatic model download (`HR3`, `S13-04`).
 */
@RunWith(AndroidJUnit4::class)
class MlKitRecognitionInstrumentedTest {
    @Test
    fun initializesModelManagerAndMapsInkWithoutAutoDownloading(): Unit = runBlocking {
        val manager = MlKitHandwritingModelManager()
        val englishDownloaded = manager.isModelDownloaded(HandwritingLanguage.ENGLISH)
        val hindiDownloaded = manager.isModelDownloaded(HandwritingLanguage.HINDI)
        val states = manager.observeModelStates().first()

        assertEquals(
            if (englishDownloaded) HandwritingModelState.Ready else HandwritingModelState.NotDownloaded,
            states[HandwritingLanguage.ENGLISH],
        )
        assertEquals(
            if (hindiDownloaded) HandwritingModelState.Ready else HandwritingModelState.NotDownloaded,
            states[HandwritingLanguage.HINDI],
        )
        assertNotEquals(HandwritingModelState.Downloading, states[HandwritingLanguage.ENGLISH])
        assertNotEquals(HandwritingModelState.Downloading, states[HandwritingLanguage.HINDI])

        val ink = MlKitStrokeMapper.toMlKitInk(HandwritingFixtures.englishStrokes())
        assertEquals(2, ink.strokes.size)
    }
}
