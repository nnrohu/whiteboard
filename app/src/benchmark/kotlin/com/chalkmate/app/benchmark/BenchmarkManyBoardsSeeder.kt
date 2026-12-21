package com.chalkmate.app.benchmark

import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UlidGenerator
import kotlinx.coroutines.withContext
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Idempotent pre-launch fixture seeder for the 50-board home screen Macrobenchmark (`S3-14`,
 * `F1`). Packaged only in the `benchmark` build type.
 *
 * Writes 50 distinct boards (each with `create_page` `1.0`, `set_board_title` `1.2`, and 20
 * `add_element` strokes) through [OpLogWriter] so `board_summaries` and `page_id` match real app
 * writes, then sets `startOnHome = true` so the measured cold start opens the home screen.
 */
internal class BenchmarkManyBoardsSeeder(
    private val opLogReader: OpLogReader,
    private val opLogWriter: OpLogWriter,
    private val sessionSettingsRepository: SessionSettingsRepository,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun seedBoards(): BenchmarkManyBoardsResult = withContext(dispatchers.io) {
        var seededBoards = 0
        var totalOps = 0
        var totalStrokes = 0
        repeat(BOARD_COUNT) { boardIndex ->
            val ops = buildBoardOps(boardIndex)
            val boardId = ops.first().boardId
            totalOps += ops.size
            totalStrokes += STROKES_PER_BOARD
            val existing = opLogReader.getOps(boardId)
            if (existing.isEmpty()) {
                opLogWriter.appendAll(ops)
                seededBoards++
            } else {
                check(existing.size == ops.size) {
                    "Unexpected op count for seeded board ${boardId.value}: ${existing.size} != ${ops.size}"
                }
            }
        }
        sessionSettingsRepository.updateSettings { current ->
            current.copy(lastBoardId = null, lastPageId = null, startOnHome = true)
        }
        BenchmarkManyBoardsResult(
            boardCount = BOARD_COUNT,
            opCount = totalOps,
            strokeCount = totalStrokes,
            seededBoards = seededBoards,
            seeded = seededBoards > 0,
        )
    }

    private fun buildBoardOps(boardIndex: Int): List<CanvasOp> {
        val clock = FixedStepClock(BASE_INSTANT + boardIndex.minutes)
        val ids = UlidGenerator(clock, Random(SEED_BASE + boardIndex))
        val boardId = ids.nextBoardId()
        val pageId = ids.nextPageId()
        val teacher = Author.Teacher(ids.nextUserId())
        val system = Author.System(SystemReason.TEMPLATE)
        val title = formatTitle(boardIndex, clock.now())
        return buildList(HEADER_OP_COUNT + STROKES_PER_BOARD) {
            add(
                CanvasOp.CreatePage(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = system,
                    page = PageSpec(0, PageBackground.PLAIN),
                    createdAt = clock.next(),
                    schemaVersion = CanvasOp.SCHEMA_VERSION_1_0,
                ),
            )
            add(
                CanvasOp.SetBoardTitle(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    author = system,
                    title = title,
                    createdAt = clock.next(),
                    schemaVersion = CanvasOp.SCHEMA_VERSION_1_2,
                ),
            )
            repeat(STROKES_PER_BOARD) { strokeIndex ->
                add(
                    CanvasOp.AddElement(
                        opId = ids.nextOpId(),
                        boardId = boardId,
                        pageId = pageId,
                        author = teacher,
                        element = buildStroke(ids, strokeIndex),
                        createdAt = clock.next(),
                        schemaVersion = CanvasOp.SCHEMA_VERSION_1_0,
                    ),
                )
            }
        }
    }

    private fun buildStroke(ids: UlidGenerator, index: Int): Element.Stroke {
        val col = index % GRID_COLUMNS
        val row = index / GRID_COLUMNS
        val x = START_X + col * COL_STEP_X
        val y = START_Y + row * ROW_STEP_Y
        val points = listOf(
            StrokePoint(x = x, y = y, p = PRESSURE, t = 0L),
            StrokePoint(x = x + SPAN_X, y = y + SPAN_Y, p = PRESSURE, t = DT_MS),
        )
        return Element.Stroke(ids.nextElementId(), Bounds(x, y, SPAN_X, SPAN_Y), PEN_BRUSH, points)
    }

    private fun formatTitle(boardIndex: Int, createdAt: Instant): String {
        val iso = createdAt.toString()
        val time = iso.substringAfter('T').take(UTC_TIME_LENGTH)
        val boardNumber = (boardIndex + 1).toString().padStart(BOARD_NUMBER_WIDTH, '0')
        return "Board $boardNumber — ${iso.substringBefore('T')} $time UTC"
    }

    private class FixedStepClock(initialInstant: Instant) : Clock {
        private var current: Instant = initialInstant

        override fun now(): Instant = current

        fun next(step: Duration = 1.milliseconds): Instant = current.also { current += step }
    }

    companion object {
        const val BOARD_COUNT: Int = 50
        const val STROKES_PER_BOARD: Int = 20

        private const val HEADER_OP_COUNT = 2
        private const val SEED_BASE = 800L
        private const val BOARD_NUMBER_WIDTH = 2
        private const val UTC_TIME_LENGTH = 5
        private const val GRID_COLUMNS = 4
        private const val START_X = 60.0
        private const val START_Y = 80.0
        private const val COL_STEP_X = 320.0
        private const val ROW_STEP_Y = 120.0
        private const val SPAN_X = 180.0
        private const val SPAN_Y = 24.0
        private const val PRESSURE = 0.5
        private const val DT_MS = 16L
        private val BASE_INSTANT = Instant.parse("2026-12-18T09:00:00Z")
        private val PEN_BRUSH = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default"))
    }
}

internal data class BenchmarkManyBoardsResult(
    val boardCount: Int,
    val opCount: Int,
    val strokeCount: Int,
    val seededBoards: Int,
    val seeded: Boolean,
)
