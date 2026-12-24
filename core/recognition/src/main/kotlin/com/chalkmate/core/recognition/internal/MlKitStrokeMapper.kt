package com.chalkmate.core.recognition.internal

import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.model.Element
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.Ink

private const val INTER_STROKE_GAP_MS: Long = 100L

internal data class MappedInkPoint(val x: Float, val y: Float, val timestampMs: Long)

internal data class MappedInkStroke(val points: List<MappedInkPoint>)

/**
 * Maps pure-domain [Element.Stroke] lists to monotonically timed ML Kit [Ink] objects and
 * isolates language-pack tag resolution inside `core:recognition` (`ARCH-003`).
 */
internal object MlKitStrokeMapper {
    fun languageTagFor(language: HandwritingLanguage): String = when (language) {
        HandwritingLanguage.ENGLISH -> "en-US"
        HandwritingLanguage.HINDI -> "hi"
    }

    fun buildModel(language: HandwritingLanguage): DigitalInkRecognitionModel {
        val tag = languageTagFor(language)
        val identifier = requireNotNull(DigitalInkRecognitionModelIdentifier.fromLanguageTag(tag)) {
            "Unsupported ML Kit Digital Ink language tag: $tag"
        }
        return DigitalInkRecognitionModel.builder(identifier).build()
    }

    fun mapPoints(strokes: List<Element.Stroke>): List<MappedInkStroke> {
        var nextStartMs = 0L
        return strokes.mapNotNull { stroke ->
            if (stroke.points.isEmpty()) return@mapNotNull null
            val firstT = stroke.points.first().t
            var lastTs = nextStartMs
            val mappedPoints = stroke.points.mapIndexed { index, pt ->
                val rawDelta = (pt.t - firstT).coerceAtLeast(0L)
                val ts = if (index == 0) nextStartMs else maxOf(lastTs + 1L, nextStartMs + rawDelta)
                lastTs = ts
                MappedInkPoint(x = pt.x.toFloat(), y = pt.y.toFloat(), timestampMs = ts)
            }
            nextStartMs = lastTs + INTER_STROKE_GAP_MS
            MappedInkStroke(mappedPoints)
        }
    }

    fun toMlKitInk(strokes: List<Element.Stroke>): Ink {
        val inkBuilder = Ink.builder()
        mapPoints(strokes).forEach { mappedStroke ->
            val strokeBuilder = Ink.Stroke.builder()
            mappedStroke.points.forEach { pt ->
                strokeBuilder.addPoint(Ink.Point.create(pt.x, pt.y, pt.timestampMs))
            }
            inkBuilder.addStroke(strokeBuilder.build())
        }
        return inkBuilder.build()
    }
}
