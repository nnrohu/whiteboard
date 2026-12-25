package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Clock

private const val TEXT_BOUNDS_PADDING: Double = 12.0
private const val MIN_TEXT_WIDTH: Double = 120.0
private const val MIN_TEXT_HEIGHT: Double = 48.0
private const val FONT_HEIGHT_RATIO: Double = 0.55
private const val MIN_FONT_SIZE: Double = 24.0
private const val MAX_FONT_SIZE: Double = 96.0
private const val TWO: Double = 2.0

/** Supported on-device handwriting recognition languages (`HR1`, Sprint 12). */
enum class HandwritingLanguage(val code: String) {
    ENGLISH("en"),
    HINDI("hi"),
    ;

    companion object {
        /** Parses persisted or BCP-47 language codes (`"en"`, `"en-US"`, `"hi"`), or `null` if unsupported. */
        fun fromCodeOrNull(raw: String?): HandwritingLanguage? = when (raw?.trim()?.lowercase()) {
            "en", "en-us" -> ENGLISH
            "hi", "hi-in" -> HINDI
            else -> null
        }
    }
}

/** Download lifecycle state for one on-device handwriting language pack (`HR1`, `HR3`). */
sealed interface HandwritingModelState {
    /** Initial or in-flight local model availability check is running. */
    data object Checking : HandwritingModelState

    /** Pack is not present on disk; nothing downloads automatically. */
    data object NotDownloaded : HandwritingModelState

    /** Explicit user-requested download is in progress. */
    data object Downloading : HandwritingModelState

    /** Pack is downloaded and available offline. */
    data object Ready : HandwritingModelState

    /** Most recent explicit download attempt failed; user may retry. */
    data object DownloadFailed : HandwritingModelState
}

/** Manages on-device handwriting language packs with explicit user-initiated download/delete (`HR1`). */
interface HandwritingModelManager {
    /** Emits current states for every [HandwritingLanguage]. */
    fun observeModelStates(): Flow<Map<HandwritingLanguage, HandwritingModelState>>

    /** Checks whether the model for [language] is currently downloaded on this device. */
    suspend fun isModelDownloaded(language: HandwritingLanguage): Boolean

    /** Explicitly downloads the language pack for [language]. */
    suspend fun downloadModel(language: HandwritingLanguage): Result<Unit>

    /** Deletes the downloaded language pack for [language] from local storage. */
    suspend fun deleteModel(language: HandwritingLanguage): Result<Unit>
}

/** Pure-Kotlin port implemented by `core:recognition` using ML Kit Digital Ink (`HR2`, `ARCH-003`). */
fun interface StrokeRecognizer {
    /** Recognizes [strokes] in [language], returning `null` or blank when no text is detected. */
    suspend fun recognize(strokes: List<Element.Stroke>, language: HandwritingLanguage): Result<String?>
}

/** Outcome of running [RecognizeStrokesToTextUseCase] on the current lasso selection (`HR2`). */
sealed interface RecognizeStrokesResult {
    /** Selected strokes were replaced atomically with [element] under one ADR 0008 group. */
    data class Converted(val element: Element.Text, val language: HandwritingLanguage) : RecognizeStrokesResult

    /** Active language pack is not yet downloaded; strokes remain untouched. */
    data class ModelNotDownloaded(val language: HandwritingLanguage) : RecognizeStrokesResult

    /** Recognizer returned blank/null or failed; strokes remain untouched. */
    data object Unrecognized : RecognizeStrokesResult

    /** Selection was empty, missing from the page, or contained non-stroke elements. */
    data object InvalidSelection : RecognizeStrokesResult
}

/** Updates the persisted default [HandwritingLanguage] in [SessionSettingsRepository] (`HR1`). */
class UpdateHandwritingLanguageUseCase(private val sessionSettingsRepository: SessionSettingsRepository) {
    /** Saves [language] as the active recognition language without auto-downloading its model. */
    suspend operator fun invoke(language: HandwritingLanguage) {
        sessionSettingsRepository.updateSettings { it.withHandwritingLanguage(language) }
    }
}

/**
 * Converts a pure-stroke lasso selection into a single editable [Element.Text] in one atomic,
 * undoable ADR 0008 op group (`HR2`).
 */
@Suppress("LongParameterList")
class RecognizeStrokesToTextUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val modelManager: HandwritingModelManager,
    private val strokeRecognizer: StrokeRecognizer,
    private val sessionSettingsRepository: SessionSettingsRepository,
    private val clock: Clock = Clock.System,
) {
    /** Recognizes [selectedIds] on [pageId] of [boardId] and swaps them for one [Element.Text]. */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        selectedIds: Set<ElementId>,
    ): Result<RecognizeStrokesResult> {
        val outcome = if (selectedIds.isEmpty()) {
            Result.success(RecognizeStrokesResult.InvalidSelection)
        } else {
            val loaded = loadPureStrokes(boardId, pageId, selectedIds)
            val strokes = loaded.getOrNull()
            when {
                loaded.isFailure -> Result.failure(requireNotNull(loaded.exceptionOrNull()))
                strokes == null -> Result.success(RecognizeStrokesResult.InvalidSelection)
                else -> convertWhenReady(boardId, pageId, strokes)
            }
        }
        return outcome
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun convertWhenReady(
        boardId: BoardId,
        pageId: PageId,
        strokes: List<Element.Stroke>,
    ): Result<RecognizeStrokesResult> {
        val language = sessionSettingsRepository.getSettings().handwritingLanguage
        val downloaded = try {
            modelManager.isModelDownloaded(language)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        return if (!downloaded) {
            Result.success(RecognizeStrokesResult.ModelNotDownloaded(language))
        } else {
            recognizeAndReplace(boardId, pageId, strokes, language)
        }
    }

    private suspend fun loadPureStrokes(
        boardId: BoardId,
        pageId: PageId,
        selectedIds: Set<ElementId>,
    ): Result<List<Element.Stroke>?> = try {
        val board = requireNotNull(boardReader.getBoard(boardId)) { "Board ${boardId.value} does not exist" }
        val page = requireNotNull(board.pages.find { it.id == pageId }) {
            "Page ${pageId.value} does not exist on board ${boardId.value}"
        }
        val matched = page.elements.filter { it.id in selectedIds }
        val pureStrokes = matched.filterIsInstance<Element.Stroke>()
        Result.success(
            if (matched.size == selectedIds.size && pureStrokes.size == matched.size) pureStrokes else null,
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: CorruptOpLogException) {
        Result.failure(e)
    } catch (e: IllegalArgumentException) {
        Result.failure(e)
    }

    private suspend fun recognizeAndReplace(
        boardId: BoardId,
        pageId: PageId,
        strokes: List<Element.Stroke>,
        language: HandwritingLanguage,
    ): Result<RecognizeStrokesResult> {
        val rawText = strokeRecognizer.recognize(strokes, language).getOrNull()
        val normalized = rawText?.trim()?.take(Element.Text.MAX_LENGTH).orEmpty()
        return if (normalized.isEmpty()) {
            Result.success(RecognizeStrokesResult.Unrecognized)
        } else {
            appendReplacementGroup(boardId, pageId, strokes, normalized, language)
        }
    }

    private suspend fun appendReplacementGroup(
        boardId: BoardId,
        pageId: PageId,
        strokes: List<Element.Stroke>,
        text: String,
        language: HandwritingLanguage,
    ): Result<RecognizeStrokesResult> {
        val bounds = computeTextBounds(strokes)
        val fontSize = (bounds.h * FONT_HEIGHT_RATIO).coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)
        val element = Element.Text(
            id = idGenerator.nextElementId(),
            bounds = bounds,
            text = text,
            style = TextStyle(font = TextFont.HAND, color = strokes.first().brush.color, size = fontSize),
        )
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val createdAt = clock.now()
        val groupId = idGenerator.nextGroupId()
        val ops = buildList {
            strokes.forEach { stroke ->
                add(
                    CanvasOp.RemoveElement(
                        opId = idGenerator.nextOpId(),
                        boardId = boardId,
                        pageId = pageId,
                        author = author,
                        elementId = stroke.id,
                        createdAt = createdAt,
                        groupId = groupId,
                    ),
                )
            }
            add(
                CanvasOp.AddElement(
                    opId = idGenerator.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = author,
                    element = element,
                    createdAt = createdAt,
                    groupId = groupId,
                ),
            )
        }
        return try {
            opLogWriter.appendAll(ops)
            Result.success(RecognizeStrokesResult.Converted(element, language))
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidCanvasOpException) {
            Result.failure(e)
        } catch (e: CorruptOpLogException) {
            Result.failure(e)
        }
    }

    private fun computeTextBounds(strokes: List<Element.Stroke>): Bounds {
        var minX = Double.POSITIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY
        strokes.forEach { stroke ->
            minX = min(minX, stroke.bounds.x)
            minY = min(minY, stroke.bounds.y)
            maxX = max(maxX, stroke.bounds.x + stroke.bounds.w)
            maxY = max(maxY, stroke.bounds.y + stroke.bounds.h)
        }
        val width = max(MIN_TEXT_WIDTH, (maxX - minX) + TWO * TEXT_BOUNDS_PADDING).coerceAtMost(Page.WIDTH)
        val height = max(MIN_TEXT_HEIGHT, (maxY - minY) + TWO * TEXT_BOUNDS_PADDING).coerceAtMost(Page.HEIGHT)
        val x = (minX - TEXT_BOUNDS_PADDING).coerceIn(0.0, Page.WIDTH - width)
        val y = (minY - TEXT_BOUNDS_PADDING).coerceIn(0.0, Page.HEIGHT - height)
        return Bounds(x = x, y = y, w = width, h = height)
    }
}
