package com.chalkmate.core.testing.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import java.io.File
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/**
 * Deterministic schema-valid op logs for replay (`S1-09`), undo/redo (`S1-10`), contract tests
 * (`S1-11`), and cold-start Macrobenchmarks (`S1-19`, `S1-21`).
 */
object FixtureBoards {
    const val BENCHMARK_STROKE_COUNT: Int = 1_000
    const val BENCHMARK_POINTS_PER_STROKE: Int = 150
    const val BENCHMARK_JSON_REPO_PATH: String = "core/testing/fixtures/benchmark-1000-strokes.json"

    private const val EMPTY_SEED: Long = 101L
    private const val ONE_PAGE_SEED: Long = 202L
    private const val SEVERAL_PAGES_SEED: Long = 303L
    private const val BENCHMARK_SEED: Long = 404L
    private const val PEN_SIZE: Double = 4.0
    private const val HIGHLIGHTER_SIZE: Double = 24.0
    private const val STANDARD_POINT_COUNT: Int = 12
    private const val BENCHMARK_GRID_COLUMNS: Int = 40
    private const val BENCHMARK_GRID_ROWS: Int = 25
    private const val PAGE_MARGIN: Double = 24.0
    private const val CELL_PADDING: Double = 6.0
    private const val HIGHLIGHTER_INTERVAL: Int = 5
    private const val ONE_STROKE_Y_STEP: Double = 90.0
    private const val SAMPLE_START_X: Double = 120.0
    private const val SAMPLE_START_Y: Double = 140.0
    private const val SAMPLE_SPAN_X: Double = 480.0
    private const val SAMPLE_WAVE_Y: Double = 28.0
    private const val HALF: Double = 0.5

    private const val SEVERAL_PAGES_COUNT: Int = 3

    private val penColors = listOf("ink.default", "ink.blue", "ink.red", "ink.green", "ink.orange")
    private val highlighterColors = listOf("highlight.yellow", "highlight.green", "highlight.pink")

    /** Returns an empty board initialized with one blank `system/template` plain page. */
    fun emptyBoardOps(): List<CanvasOp> {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(EMPTY_SEED))
        val system = Author.System(SystemReason.TEMPLATE)
        return listOf(createPageOp(ids, clock, ids.nextBoardId(), ids.nextPageId(), 0, system))
    }

    /** Returns one plain page containing overlapping pen and highlighter strokes by a teacher. */
    fun onePageOfStrokesOps(): List<CanvasOp> {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(ONE_PAGE_SEED))
        val boardId = ids.nextBoardId()
        val pageId = ids.nextPageId()
        val teacher = Author.Teacher(ids.nextUserId())
        val system = Author.System(SystemReason.TEMPLATE)
        val ops = mutableListOf<CanvasOp>(createPageOp(ids, clock, boardId, pageId, 0, system))
        penColors.forEachIndexed { i, token ->
            val startY = SAMPLE_START_Y + i * ONE_STROKE_Y_STEP
            val stroke = buildStroke(
                id = ids.nextElementId(),
                brush = Brush(BrushFamily.PEN, PEN_SIZE, ColorToken(token)),
                startX = SAMPLE_START_X,
                startY = startY,
                spanX = SAMPLE_SPAN_X,
            )
            ops += addElementOp(ids, clock, boardId, pageId, teacher, stroke)
        }
        val highlight = buildStroke(
            id = ids.nextElementId(),
            brush = Brush(BrushFamily.HIGHLIGHTER, HIGHLIGHTER_SIZE, ColorToken(highlighterColors.first())),
            startX = SAMPLE_START_X,
            startY = SAMPLE_START_Y,
            spanX = SAMPLE_SPAN_X,
            amplitudeY = 0.0,
        )
        ops += addElementOp(ids, clock, boardId, pageId, teacher, highlight)
        return ops
    }

    /**
     * Returns a multi-page session including middle page insertion, element removal, and undo of
     * removal while strictly obeying ADR 0006 two-stack rules.
     */
    fun severalPagesOps(): List<CanvasOp> {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(SEVERAL_PAGES_SEED))
        val boardId = ids.nextBoardId()
        val (page0, page1, pageInserted) = List(SEVERAL_PAGES_COUNT) { ids.nextPageId() }
        val teacher = Author.Teacher(ids.nextUserId())
        val (s0, s1, s2, s3) = listOf(
            Triple(Brush(BrushFamily.PEN, PEN_SIZE, ColorToken("ink.default")), SAMPLE_START_Y, SAMPLE_WAVE_Y),
            Triple(
                Brush(BrushFamily.HIGHLIGHTER, HIGHLIGHTER_SIZE, ColorToken("highlight.pink")),
                SAMPLE_START_Y,
                0.0,
            ),
            Triple(
                Brush(BrushFamily.PEN, PEN_SIZE, ColorToken("ink.blue")),
                SAMPLE_START_Y + ONE_STROKE_Y_STEP,
                SAMPLE_WAVE_Y,
            ),
            Triple(
                Brush(BrushFamily.PEN, PEN_SIZE, ColorToken("ink.green")),
                SAMPLE_START_Y + ONE_STROKE_Y_STEP * 2,
                -SAMPLE_WAVE_Y,
            ),
        ).map { (brush, y, amp) ->
            buildStroke(ids.nextElementId(), brush, SAMPLE_START_X, y, SAMPLE_SPAN_X, amplitudeY = amp)
        }
        val eraseS0Op = CanvasOp.RemoveElement(
            opId = ids.nextOpId(),
            boardId = boardId,
            pageId = page0,
            author = teacher,
            elementId = s0.id,
            createdAt = clock.next(),
        )
        return listOf(
            createPageOp(ids, clock, boardId, page0, 0, Author.System(SystemReason.TEMPLATE)),
            addElementOp(ids, clock, boardId, page0, teacher, s0),
            addElementOp(ids, clock, boardId, page0, teacher, s1),
            createPageOp(ids, clock, boardId, page1, 1, teacher),
            addElementOp(ids, clock, boardId, page1, teacher, s2),
            createPageOp(ids, clock, boardId, pageInserted, 1, teacher),
            addElementOp(ids, clock, boardId, pageInserted, teacher, s3),
            eraseS0Op,
            CanvasOp.AddElement(
                opId = ids.nextOpId(),
                boardId = boardId,
                pageId = page0,
                author = teacher,
                element = s0,
                createdAt = clock.next(),
                revertsOpId = eraseS0Op.opId,
            ),
        )
    }

    /** Returns a single-page board with 1,000 strokes (~150 points each) for S1-21 benchmarks. */
    fun thousandStrokeBoardOps(): List<CanvasOp> {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(BENCHMARK_SEED))
        val boardId = ids.nextBoardId()
        val pageId = ids.nextPageId()
        val teacher = Author.Teacher(ids.nextUserId())
        val cellWidth = (Page.WIDTH - PAGE_MARGIN * 2) / BENCHMARK_GRID_COLUMNS
        val cellHeight = (Page.HEIGHT - PAGE_MARGIN * 2) / BENCHMARK_GRID_ROWS
        val spanX = cellWidth - CELL_PADDING * 2
        val amplitude = (cellHeight - CELL_PADDING * 2) * HALF
        return buildList(BENCHMARK_STROKE_COUNT + 1) {
            add(createPageOp(ids, clock, boardId, pageId, 0, Author.System(SystemReason.TEMPLATE)))
            repeat(BENCHMARK_STROKE_COUNT) { index ->
                val col = index % BENCHMARK_GRID_COLUMNS
                val row = index / BENCHMARK_GRID_COLUMNS
                val startX = PAGE_MARGIN + col * cellWidth + CELL_PADDING
                val startY = PAGE_MARGIN + row * cellHeight + cellHeight * HALF
                val brush = if (index % HIGHLIGHTER_INTERVAL == 0) {
                    val color = ColorToken(highlighterColors[index % highlighterColors.size])
                    Brush(BrushFamily.HIGHLIGHTER, HIGHLIGHTER_SIZE, color)
                } else {
                    Brush(BrushFamily.PEN, PEN_SIZE, ColorToken(penColors[index % penColors.size]))
                }
                val stroke = buildStroke(
                    id = ids.nextElementId(),
                    brush = brush,
                    startX = startX,
                    startY = startY,
                    spanX = spanX,
                    amplitudeY = amplitude,
                    pointCount = BENCHMARK_POINTS_PER_STROKE,
                )
                add(addElementOp(ids, clock, boardId, pageId, teacher, stroke))
            }
        }
    }

    /** All Sprint 1 fixture boards keyed by descriptive name for parameterized replay and schema tests. */
    fun allNamed(): Map<String, List<CanvasOp>> = linkedMapOf(
        "empty" to emptyBoardOps(),
        "one_page_of_strokes" to onePageOfStrokesOps(),
        "several_pages" to severalPagesOps(),
        "thousand_strokes" to thousandStrokeBoardOps(),
    )

    /** Valid Sprint 2 ADR 0008 group and page-delete fixture logs (index alias for [GroupFixtureLogs]). */
    fun allGroupNamed(): Map<String, List<CanvasOp>> = GroupFixtureLogs.allValidNamed()

    /** Rejected Sprint 2 ADR 0008 fixture logs (index alias for [GroupFixtureLogs]). */
    fun allRejectedGroupLogs(): Map<String, RejectedFixtureLog> = GroupFixtureLogs.allRejectedNamed()

    /** Serializes [thousandStrokeBoardOps] as strict `canvas-ops` 1.0 JSON for `app/src/benchmark/assets`. */
    fun encodeThousandStrokeBoardJson(): String = CanvasOpJson.encodeOps(thousandStrokeBoardOps())

    /** Writes [encodeThousandStrokeBoardJson] (with a trailing newline) to [targetFile]. */
    fun exportThousandStrokeBoardJson(targetFile: File) {
        targetFile.parentFile?.mkdirs()
        targetFile.writeText(encodeThousandStrokeBoardJson() + "\n")
    }

    private fun buildStroke(
        id: ElementId,
        brush: Brush,
        startX: Double,
        startY: Double,
        spanX: Double,
        amplitudeY: Double = SAMPLE_WAVE_Y,
        pointCount: Int = STANDARD_POINT_COUNT,
    ): Element.Stroke {
        val round = { value: Double -> (value * ROUNDING_SCALE).roundToInt() / ROUNDING_SCALE }
        val points = List(pointCount) { i ->
            val progress = if (pointCount == 1) 0.0 else i.toDouble() / (pointCount - 1)
            val px = round((startX + spanX * progress).coerceIn(0.0, Page.WIDTH))
            val py = round((startY + amplitudeY * sin(progress * 2.0 * PI)).coerceIn(0.0, Page.HEIGHT))
            val p = round(PRESSURE_BASE + PRESSURE_RANGE * sin(progress * PI))
            StrokePoint(x = px, y = py, p = p, t = i * POINT_INTERVAL_MS)
        }
        val minX = points.minOf { it.x }
        val minY = points.minOf { it.y }
        val maxX = points.maxOf { it.x }
        val maxY = points.maxOf { it.y }
        return Element.Stroke(id, Bounds(minX, minY, round(maxX - minX), round(maxY - minY)), brush, points)
    }
}

private fun FakeClock.next() = now().also { advanceBy(1.milliseconds) }

private fun createPageOp(
    ids: FakeIdGenerator,
    clock: FakeClock,
    boardId: BoardId,
    pageId: PageId,
    index: Int,
    author: Author,
) = CanvasOp.CreatePage(ids.nextOpId(), boardId, pageId, author, PageSpec(index, PageBackground.PLAIN), clock.next())

private fun addElementOp(
    ids: FakeIdGenerator,
    clock: FakeClock,
    boardId: BoardId,
    pageId: PageId,
    author: Author,
    element: Element,
) = CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, author, element, clock.next())

private const val ROUNDING_SCALE = 100.0
private const val PRESSURE_BASE = 0.45
private const val PRESSURE_RANGE = 0.4
private const val POINT_INTERVAL_MS = 8L
