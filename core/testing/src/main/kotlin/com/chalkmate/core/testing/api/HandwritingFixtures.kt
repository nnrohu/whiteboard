package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelManager
import com.chalkmate.core.domain.api.HandwritingModelState
import com.chalkmate.core.domain.api.StrokeRecognizer
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.StrokePoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val HW_STROKE_SIZE: Double = 4.5
private const val HW_EN_FIRST_X: Double = 120.0
private const val HW_EN_SECOND_X: Double = 220.0
private const val HW_EN_Y: Double = 180.0
private const val HW_HI_X: Double = 140.0
private const val HW_HI_Y: Double = 320.0
private const val HW_STROKE_W: Double = 70.0
private const val HW_STROKE_H: Double = 60.0
private const val HW_STEP_MS: Long = 20L

/** Call-tracking [StrokeRecognizer] fake for Sprint 12 unit and UI tests (`HR2`). */
class FakeStrokeRecognizer(private var nextResult: Result<String?> = Result.success("Hello")) : StrokeRecognizer {
    val calls: MutableList<Pair<List<Element.Stroke>, HandwritingLanguage>> = mutableListOf()

    /** Overrides the value returned on subsequent [recognize] calls. */
    fun setResult(result: Result<String?>) {
        nextResult = result
    }

    override suspend fun recognize(strokes: List<Element.Stroke>, language: HandwritingLanguage): Result<String?> {
        calls += strokes to language
        return nextResult
    }
}

/** Call-tracking [HandwritingModelManager] fake with observable state and failure injection (`HR1`). */
class FakeHandwritingModelManager(initialDownloaded: Set<HandwritingLanguage> = emptySet()) :
    HandwritingModelManager {
    private val states = MutableStateFlow(
        HandwritingLanguage.entries.associateWith {
            if (it in initialDownloaded) HandwritingModelState.Ready else HandwritingModelState.NotDownloaded
        },
    )

    val downloadCalls: MutableList<HandwritingLanguage> = mutableListOf()
    val deleteCalls: MutableList<HandwritingLanguage> = mutableListOf()
    var nextDownloadResult: Result<Unit> = Result.success(Unit)
    var nextDeleteResult: Result<Unit> = Result.success(Unit)

    /** Sets explicit state for [language] (e.g., `Downloading` or `DownloadFailed` in UI tests). */
    fun setState(language: HandwritingLanguage, state: HandwritingModelState) {
        states.value = states.value + (language to state)
    }

    override fun observeModelStates(): Flow<Map<HandwritingLanguage, HandwritingModelState>> = states.asStateFlow()

    override suspend fun isModelDownloaded(language: HandwritingLanguage): Boolean =
        states.value[language] == HandwritingModelState.Ready

    override suspend fun downloadModel(language: HandwritingLanguage): Result<Unit> {
        downloadCalls += language
        setState(language, HandwritingModelState.Downloading)
        return nextDownloadResult.also { result ->
            setState(
                language,
                if (result.isSuccess) HandwritingModelState.Ready else HandwritingModelState.DownloadFailed,
            )
        }
    }

    override suspend fun deleteModel(language: HandwritingLanguage): Result<Unit> {
        deleteCalls += language
        return nextDeleteResult.also { result ->
            if (result.isSuccess) setState(language, HandwritingModelState.NotDownloaded)
        }
    }
}

/** Deterministic English and Devanagari (`hi`) handwriting stroke fixtures (`HR1`, `HR2`). */
object HandwritingFixtures {
    fun englishStrokes(): List<Element.Stroke> = listOf(
        handwritingStroke(ElementId("e_HwEn1"), HW_EN_FIRST_X, HW_EN_Y, "ink.blue"),
        handwritingStroke(ElementId("e_HwEn2"), HW_EN_SECOND_X, HW_EN_Y, "ink.blue"),
    )

    fun hindiStroke(): Element.Stroke = handwritingStroke(ElementId("e_HwHi1"), HW_HI_X, HW_HI_Y, "ink.default")

    private fun handwritingStroke(id: ElementId, x: Double, y: Double, colorToken: String): Element.Stroke =
        Element.Stroke(
            id = id,
            bounds = Bounds(x = x, y = y, w = HW_STROKE_W, h = HW_STROKE_H),
            brush = Brush(family = BrushFamily.PEN, size = HW_STROKE_SIZE, color = ColorToken(colorToken)),
            points = listOf(
                StrokePoint(x = x, y = y, t = 0L),
                StrokePoint(x = x + HW_STROKE_W / 2.0, y = y + HW_STROKE_H, t = HW_STEP_MS),
                StrokePoint(x = x + HW_STROKE_W, y = y, t = HW_STEP_MS * 2L),
            ),
        )
}
