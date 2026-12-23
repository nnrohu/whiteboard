package com.chalkmate.core.testing.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.SystemReason
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Deterministic Sprint 6 fixture logs exercising `set_page_title` (`canvas-ops` `1.4`, ADR 0012):
 * set, rename, clear (`null`), undo, and redo (`S6-04`).
 */
object PageTitleFixtures {
    val BOARD_ID: BoardId = BoardId("b_titleFix01")
    val PAGE_ID: PageId = PageId("p_titleFix01")
    const val INITIAL_TITLE: String = "Introduction"
    const val RENAMED_TITLE: String = "Linear Equations"
    private val BASE_TIME: Instant = Instant.parse("2026-12-23T10:00:00Z")
    private const val SET_LEN = 2
    private const val RENAME_LEN = 3
    private const val CLEAR_LEN = 4
    private const val UNDO_LEN = 5

    /** Single-page log covering set, rename, clear (`null`), undo, and redo. */
    fun setRenameClearUndoRedoOps(): List<CanvasOp> {
        val ids = FakeIdGenerator()
        val clock = FakeClock(BASE_TIME)
        val teacher = Author.Teacher(ids.nextUserId())
        val pageSpec = PageSpec(index = 0, background = PageBackground.PLAIN, title = null)
        val createPage = CanvasOp.CreatePage(
            ids.nextOpId(),
            BOARD_ID,
            PAGE_ID,
            Author.System(SystemReason.TEMPLATE),
            pageSpec,
            clock.advance(),
        )
        val setOp = titleOp(ids, teacher, INITIAL_TITLE, clock.advance())
        val renameOp = titleOp(ids, teacher, RENAMED_TITLE, clock.advance())
        val clearOp = titleOp(ids, teacher, null, clock.advance())
        val undoClear = titleOp(ids, teacher, RENAMED_TITLE, clock.advance(), clearOp.opId)
        val redoClear = titleOp(ids, teacher, null, clock.advance(), undoClear.opId)
        return listOf(createPage, setOp, renameOp, clearOp, undoClear, redoClear)
    }

    /** Valid replayable `set_page_title` fixture prefixes keyed by scenario name. */
    fun allNamed(): Map<String, List<CanvasOp>> {
        val ops = setRenameClearUndoRedoOps()
        return mapOf(
            "setTitle" to ops.take(SET_LEN),
            "renameTitle" to ops.take(RENAME_LEN),
            "clearTitle" to ops.take(CLEAR_LEN),
            "undoClearTitle" to ops.take(UNDO_LEN),
            "redoClearTitle" to ops,
        )
    }

    private fun titleOp(
        ids: FakeIdGenerator,
        author: Author,
        title: String?,
        createdAt: Instant,
        revertsOpId: OpId? = null,
    ) = CanvasOp.SetPageTitle(ids.nextOpId(), BOARD_ID, PAGE_ID, author, title, createdAt, revertsOpId)

    private fun FakeClock.advance(): Instant = now().also { advanceBy(1.seconds) }
}
