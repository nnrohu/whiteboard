package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardTemplate
import com.chalkmate.core.domain.api.CreateBoardFromTemplateUseCase
import com.chalkmate.core.domain.api.DuplicateBoardUseCase
import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UndoRedoHistory
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Deterministic Sprint 9 fixture logs covering starter board templates (`TP1`), cross-board
 * duplication reusing shared [AssetId]s (`BD1`), and a tiny valid 2x1 PNG payload (`HT1`, `S9-03`).
 */
object BetaPolishFixtures {
    val SOURCE_BOARD_ID: BoardId = BoardId("b_betaSrc01")
    val SOURCE_PAGE_1: PageId = PageId("p_betaSrc01")
    val SOURCE_PAGE_2: PageId = PageId("p_betaSrc02")
    val SHARED_ASSET_ID: AssetId = AssetId("a_betaShr01")
    private val BASE_TIME: Instant = Instant.parse("2026-12-24T12:00:00Z")

    private val SAMPLE_PNG_2X1: ByteArray = byteArrayOf(
        0x89.toByte(), 0x50.toByte(), 0x4e.toByte(), 0x47.toByte(), 0x0d.toByte(), 0x0a.toByte(),
        0x1a.toByte(), 0x0a.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x0d.toByte(),
        0x49.toByte(), 0x48.toByte(), 0x44.toByte(), 0x52.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x00.toByte(), 0x02.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x01.toByte(),
        0x08.toByte(), 0x02.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x7b.toByte(),
        0x40.toByte(), 0xe8.toByte(), 0xdd.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x0d.toByte(), 0x49.toByte(), 0x44.toByte(), 0x41.toByte(), 0x54.toByte(), 0x78.toByte(),
        0x9c.toByte(), 0x63.toByte(), 0x50.toByte(), 0x48.toByte(), 0xb8.toByte(), 0x00.toByte(),
        0x44.toByte(), 0x00.toByte(), 0x07.toByte(), 0xd7.toByte(), 0x02.toByte(), 0xa1.toByte(),
        0xc9.toByte(), 0x91.toByte(), 0x96.toByte(), 0x78.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x00.toByte(), 0x00.toByte(), 0x49.toByte(), 0x45.toByte(), 0x4e.toByte(), 0x44.toByte(),
        0xae.toByte(), 0x42.toByte(), 0x60.toByte(), 0x82.toByte(),
    )

    /** Returns a defensive copy of a valid 2x1 PNG image suitable for thumbnail tests. */
    fun sampleThumbnailPngBytes(): ByteArray = SAMPLE_PNG_2X1.copyOf()

    /** Produces the ops emitted by [CreateBoardFromTemplateUseCase] for [template]. */
    suspend fun templateBoardOps(
        template: BoardTemplate = BoardTemplate.RULED_LESSON,
        customTitle: String? = null,
    ): Pair<BoardId, List<CanvasOp>> {
        val repository = FakeBoardRepository()
        val useCase = CreateBoardFromTemplateUseCase(repository, FakeIdGenerator(), FakeClock(BASE_TIME))
        val board = useCase(template, customTitle)
        return board.id to repository.getOps(board.id)
    }

    /** Source board ops containing two pages and an image referencing [SHARED_ASSET_ID]. */
    fun sourceBoardWithImageOps(): List<CanvasOp> {
        val ids = FakeIdGenerator()
        val clock = FakeClock(BASE_TIME)
        val system = Author.System(SystemReason.TEMPLATE)
        val teacher = Author.Teacher(ids.nextUserId())
        val image = Element.Image(
            id = ids.nextElementId(),
            bounds = Bounds(100.0, 100.0, 320.0, 180.0),
            assetId = SHARED_ASSET_ID,
            alt = "Shared diagram",
        )
        return listOf(
            CanvasOp.CreatePage(
                opId = ids.nextOpId(),
                boardId = SOURCE_BOARD_ID,
                pageId = SOURCE_PAGE_1,
                author = system,
                page = PageSpec(index = 0, background = PageBackground.RULED, title = "Intro"),
                createdAt = clock.advance(),
            ),
            CanvasOp.AddElement(
                opId = ids.nextOpId(),
                boardId = SOURCE_BOARD_ID,
                pageId = SOURCE_PAGE_1,
                author = teacher,
                element = image,
                createdAt = clock.advance(),
            ),
            CanvasOp.CreatePage(
                opId = ids.nextOpId(),
                boardId = SOURCE_BOARD_ID,
                pageId = SOURCE_PAGE_2,
                author = teacher,
                page = PageSpec(index = 1, background = PageBackground.GRID, title = "Practice"),
                createdAt = clock.advance(),
            ),
            CanvasOp.SetBoardTitle(
                opId = ids.nextOpId(),
                boardId = SOURCE_BOARD_ID,
                author = teacher,
                title = "Physics Unit 2",
                createdAt = clock.advance(),
                schemaVersion = CanvasOp.SCHEMA_VERSION_1_2,
            ),
        )
    }

    /**
     * Runs [DuplicateBoardUseCase] against [sourceBoardWithImageOps] and returns both source and
     * duplicated board IDs along with the duplicated op log reusing [SHARED_ASSET_ID].
     */
    suspend fun duplicateBoardWithSharedAssetOps(): Pair<BoardId, List<CanvasOp>> {
        val repository = FakeBoardRepository()
        repository.appendAll(sourceBoardWithImageOps())
        val useCase = DuplicateBoardUseCase(
            boardReader = repository,
            opLogWriter = repository,
            idGenerator = FakeIdGenerator(),
            clock = FakeClock(BASE_TIME + 10.seconds),
        )
        val duplicate = requireNotNull(useCase(SOURCE_BOARD_ID)) { "Expected duplicated board" }
        return duplicate.id to repository.getOps(duplicate.id)
    }

    /** Validates that [sourceBoardWithImageOps] replays cleanly on [SOURCE_BOARD_ID]. */
    fun sourceBoardAssetIds(): Set<AssetId> = UndoRedoHistory
        .rebuild(SOURCE_BOARD_ID, sourceBoardWithImageOps())
        .board
        .pages
        .flatMap { it.elements }
        .filterIsInstance<Element.Image>()
        .map { it.assetId }
        .toSet()

    private fun FakeClock.advance(): Instant = now().also { advanceBy(1.seconds) }
}
