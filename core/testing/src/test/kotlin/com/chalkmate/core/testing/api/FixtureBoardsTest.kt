package com.chalkmate.core.testing.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.SystemReason
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FixtureBoardsTest {
    private val repoRoot: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .firstOrNull { File(it, "settings.gradle.kts").isFile }
        ?: error("No settings.gradle.kts above ${File("").absolutePath}")

    @Test
    fun `all fixtures are deterministic and replay cleanly into expected board shapes`() = runTest {
        assertEquals(FixtureBoards.emptyBoardOps(), FixtureBoards.emptyBoardOps())
        assertEquals(FixtureBoards.onePageOfStrokesOps(), FixtureBoards.onePageOfStrokesOps())
        assertEquals(FixtureBoards.severalPagesOps(), FixtureBoards.severalPagesOps())

        val emptyRepo = FakeBoardRepository(FixtureBoards.emptyBoardOps())
        val emptyBoard = emptyRepo.getBoard(emptyRepo.observeBoardIds().first().single())
        assertEquals(1, emptyBoard?.pages?.size)
        assertEquals(emptyList(), emptyBoard?.pages?.first()?.elements)
        val firstOp = FixtureBoards.emptyBoardOps().single()
        assertEquals(Author.System(SystemReason.TEMPLATE), assertIs<CanvasOp.CreatePage>(firstOp).author)

        val onePageOps = FixtureBoards.onePageOfStrokesOps()
        val onePage = FakeBoardRepository(onePageOps).getBoard(onePageOps.first().boardId)
        assertEquals(1, onePage?.pages?.size)
        assertEquals(6, onePage?.pages?.first()?.elements?.size)

        val severalOps = FixtureBoards.severalPagesOps()
        val severalBoard = FakeBoardRepository(severalOps).getBoard(severalOps.first().boardId)
        val createdPages = severalOps.filterIsInstance<CanvasOp.CreatePage>()
        val expectedOrder = listOf(createdPages[0].pageId, createdPages[2].pageId, createdPages[1].pageId)
        assertEquals(expectedOrder, severalBoard?.pages?.map { it.id })
        assertEquals(2, severalBoard?.pages?.first()?.elements?.size)
    }

    @Test
    fun `thousand-stroke benchmark fixture and exported JSON match and round-trip`() = runTest {
        val ops = FixtureBoards.thousandStrokeBoardOps()
        assertEquals(FixtureBoards.BENCHMARK_STROKE_COUNT + 1, ops.size)
        val strokes = ops.drop(1).map { assertIs<Element.Stroke>(assertIs<CanvasOp.AddElement>(it).element) }
        assertEquals(FixtureBoards.BENCHMARK_STROKE_COUNT, strokes.size)
        assertTrue(strokes.all { it.points.size == FixtureBoards.BENCHMARK_POINTS_PER_STROKE })

        val board = FakeBoardRepository(ops).getBoard(ops.first().boardId)
        assertEquals(1, board?.pages?.size)
        assertEquals(FixtureBoards.BENCHMARK_STROKE_COUNT, board?.pages?.single()?.elements?.size)

        val jsonFile = File(repoRoot, FixtureBoards.BENCHMARK_JSON_REPO_PATH)
        assertTrue(jsonFile.isFile, "Missing exported benchmark JSON at ${jsonFile.absolutePath}")
        val fileText = jsonFile.readText()
        assertTrue(fileText.endsWith("\n"), "Exported benchmark JSON must end with a newline")
        assertEquals(FixtureBoards.encodeThousandStrokeBoardJson(), fileText.trimEnd())
        assertEquals(ops, CanvasOpJson.decodeOps(fileText))

        assertEquals(
            setOf("empty", "one_page_of_strokes", "several_pages", "thousand_strokes"),
            FixtureBoards.allNamed().keys,
        )
    }
}
