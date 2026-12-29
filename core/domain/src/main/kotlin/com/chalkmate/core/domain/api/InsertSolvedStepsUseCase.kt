package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import kotlin.time.Clock

private const val STEP_TEXT_GAP_PX = 20.0
private const val MIN_STEPS_HEIGHT_PX = 120.0
private const val LINE_HEIGHT_FACTOR = 1.45
private const val STEPS_FONT_SIZE = 28.0
private const val STEPS_MIN_WIDTH_PX = 640.0
private const val MAX_STEPS_HEIGHT_PX = 360.0

/** Request payload for [InsertSolvedStepsUseCase] (`S22-04`, `S24-03`). */
data class SolvedStepsInsertRequest(
    val boardId: BoardId,
    val pageId: PageId,
    val anchorBounds: Bounds,
    val result: MathSolveResult,
    val color: ColorToken,
    val equationSize: Double = DEFAULT_EQUATION_SIZE,
)

/**
 * Inserts a solved [Element.Equation] together with an optional numbered-steps [Element.Text]
 * block as one atomic, single-step undoable [CanvasOp] group (`S22-04`, ADR 0002, ADR 0020).
 */
class InsertSolvedStepsUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Appends the solved equation and numbered steps sharing one `GroupId`, clamped inside `1600×900`. */
    suspend operator fun invoke(request: SolvedStepsInsertRequest): List<CanvasOp.AddElement> {
        val latex = request.result.latex.ifBlank { request.result.result }.trim()
        require(latex.length in 1..Element.Equation.MAX_LENGTH) {
            "Equation LaTeX must be 1..${Element.Equation.MAX_LENGTH} characters."
        }
        val board = requireNotNull(boardReader.getBoard(request.boardId)) {
            "Board ${request.boardId.value} does not exist"
        }
        require(board.pages.any { it.id == request.pageId }) {
            "Page ${request.pageId.value} does not exist on board ${request.boardId.value}"
        }
        val groupId = idGenerator.nextGroupId()
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val now = clock.now()
        val eqBounds = clampBounds(request.anchorBounds)
        val ops = mutableListOf(
            CanvasOp.AddElement(
                opId = idGenerator.nextOpId(),
                boardId = request.boardId,
                pageId = request.pageId,
                author = author,
                element = Element.Equation(
                    id = idGenerator.nextElementId(),
                    bounds = eqBounds,
                    latex = latex,
                    style = TextStyle(font = TextFont.PRINT, color = request.color, size = request.equationSize),
                ),
                createdAt = now,
                groupId = groupId,
            ),
        )
        buildStepsElement(request.result.steps, eqBounds, request.color)?.let { textElement ->
            ops.add(
                CanvasOp.AddElement(
                    opId = idGenerator.nextOpId(),
                    boardId = request.boardId,
                    pageId = request.pageId,
                    author = author,
                    element = textElement,
                    createdAt = now,
                    groupId = groupId,
                ),
            )
        }
        opLogWriter.appendAll(ops)
        return ops
    }

    private fun clampBounds(anchor: Bounds): Bounds {
        val w = anchor.w.coerceAtMost(Page.WIDTH)
        val h = anchor.h.coerceAtMost(Page.HEIGHT)
        return Bounds(
            x = anchor.x.coerceIn(0.0, (Page.WIDTH - w).coerceAtLeast(0.0)),
            y = anchor.y.coerceIn(0.0, (Page.HEIGHT - h).coerceAtLeast(0.0)),
            w = w,
            h = h,
        )
    }

    private fun buildStepsElement(steps: List<String>, eqBounds: Bounds, color: ColorToken): Element.Text? {
        val formatted = steps
            .map(String::trim)
            .filter(String::isNotEmpty)
            .mapIndexed { idx, line -> "${idx + 1}. $line" }
            .joinToString("\n")
            .take(Element.Text.MAX_LENGTH)
        if (formatted.isEmpty()) return null
        val stepWidth = maxOf(eqBounds.w, STEPS_MIN_WIDTH_PX).coerceAtMost(Page.WIDTH)
        val lines = formatted.count { it == '\n' } + 1
        val stepHeight = (lines * STEPS_FONT_SIZE * LINE_HEIGHT_FACTOR + STEP_TEXT_GAP_PX)
            .coerceIn(MIN_STEPS_HEIGHT_PX, MAX_STEPS_HEIGHT_PX)
        val stepX = eqBounds.x.coerceIn(0.0, (Page.WIDTH - stepWidth).coerceAtLeast(0.0))
        val belowY = eqBounds.y + eqBounds.h + STEP_TEXT_GAP_PX
        val stepY = if (belowY + stepHeight <= Page.HEIGHT) {
            belowY
        } else {
            (eqBounds.y - stepHeight - STEP_TEXT_GAP_PX).coerceIn(0.0, (Page.HEIGHT - stepHeight).coerceAtLeast(0.0))
        }
        return Element.Text(
            id = idGenerator.nextElementId(),
            bounds = Bounds(x = stepX, y = stepY, w = stepWidth, h = stepHeight),
            text = formatted,
            style = TextStyle(font = TextFont.PRINT, color = color, size = STEPS_FONT_SIZE),
        )
    }
}
