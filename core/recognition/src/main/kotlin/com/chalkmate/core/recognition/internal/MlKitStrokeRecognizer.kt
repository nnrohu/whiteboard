package com.chalkmate.core.recognition.internal

import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.StrokeRecognizer
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-device ML Kit Digital Ink implementation of [StrokeRecognizer] (`HR2`, `ARCH-003`).
 * Caches one recognizer client per downloaded language and closes/evicts it when a model is deleted.
 */
@Singleton
internal class MlKitStrokeRecognizer @Inject constructor(
    private val modelManager: MlKitHandwritingModelManager,
    private val dispatchers: DispatcherProvider,
) : StrokeRecognizer {
    private val mutex = Mutex()
    private val recognizers = HashMap<HandwritingLanguage, DigitalInkRecognizer>()

    init {
        modelManager.registerEvictListener { language ->
            recognizers.remove(language)?.close()
        }
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun recognize(strokes: List<Element.Stroke>, language: HandwritingLanguage): Result<String?> =
        withContext(dispatchers.default) {
            if (strokes.isEmpty()) {
                Result.success(null)
            } else {
                try {
                    val recognizer = getOrCreateRecognizer(language)
                    val ink = MlKitStrokeMapper.toMlKitInk(strokes)
                    val context = RecognitionContext.builder()
                        .setWritingArea(WritingArea(Page.WIDTH.toFloat(), Page.HEIGHT.toFloat()))
                        .build()
                    val result = recognizer.recognize(ink, context).awaitTask()
                    val text = result.candidates.firstOrNull()?.text?.trim()?.ifEmpty { null }
                    Result.success(text)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    private suspend fun getOrCreateRecognizer(language: HandwritingLanguage): DigitalInkRecognizer = mutex.withLock {
        recognizers.getOrPut(language) {
            val model = MlKitStrokeMapper.buildModel(language)
            DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())
        }
    }
}
