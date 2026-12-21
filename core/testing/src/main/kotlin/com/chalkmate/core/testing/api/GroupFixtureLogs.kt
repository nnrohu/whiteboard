package com.chalkmate.core.testing.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** Valid [setup] log paired with a [rejected] op batch that must fail ADR 0008 group validation. */
data class RejectedFixtureLog(
    val name: String,
    val setup: List<CanvasOp>,
    val rejected: List<CanvasOp>,
    val reason: String,
)

/**
 * Deterministic `canvas-ops` 1.0/1.1 fixture logs for ADR 0008 group rules (`S2-04`, `S2-06`,
 * `S2-08`). Valid logs satisfy ADR 0006 and ADR 0008; [allRejectedNamed] covers multi-op
 * rejections that JSON Schema cannot express.
 */
object GroupFixtureLogs {
    private const val ERASE_SEED = 501L
    private const val SPLIT_SEED = 502L
    private const val DELETE_SEED = 503L
    private const val MIXED_SEED = 504L
    private const val PAGE_ONE_TITLE = "Lesson 1"
    private const val ERASE_COUNT = 3
    private const val EXTRA_STROKE_INDEX = 3

    /** 3 ungrouped strokes erased in 1 drag (`groupId`), then undone and redone as groups. */
    fun groupedEraseOps(): List<CanvasOp> {
        val fx = FixtureSession(ERASE_SEED)
        val p0 = fx.ids.nextPageId()
        val strokes = List(ERASE_COUNT) { fx.stroke(it) }
        val (gErase, gUndo, gRedo) = List(ERASE_COUNT) { fx.ids.nextGroupId() }
        val erase = strokes.map { fx.rm(p0, it, g = gErase) }
        val undo = erase.zip(strokes).asReversed().map { (e, s) -> fx.add(p0, s, e.opId, gUndo) }
        val redo = undo.zip(strokes.asReversed()).asReversed().map { (u, s) -> fx.rm(p0, s, u.opId, gRedo) }
        return listOf(fx.templatePage(p0)) + strokes.map { fx.add(p0, it) } + erase + undo + redo
    }

    /** A single long stroke split into 2 adjacent `add_element` parts sharing one `groupId`. */
    fun splitStrokeOps(): List<CanvasOp> = FixtureSession(SPLIT_SEED).run {
        val (p0, g) = ids.nextPageId() to ids.nextGroupId()
        listOf(templatePage(p0), add(p0, stroke(0), g = g), add(p0, stroke(1), g = g))
    }

    /** Page delete removing 2 elements top-down then `remove_page`, plus grouped undo and redo. */
    fun pageDeleteOps(): List<CanvasOp> {
        val fx = FixtureSession(DELETE_SEED)
        val (p0, p1) = fx.ids.nextPageId() to fx.ids.nextPageId()
        val spec = PageSpec(index = 1, background = PageBackground.PLAIN, title = PAGE_ONE_TITLE)
        val (bottom, top) = fx.stroke(0) to fx.stroke(1)
        val (gDel, gUndo, gRedo) = List(ERASE_COUNT) { fx.ids.nextGroupId() }
        val rmTop = fx.rm(p1, top, g = gDel)
        val rmBottom = fx.rm(p1, bottom, g = gDel)
        val rmPage = fx.rmPage(p1, g = gDel)
        val uPage = fx.mkPage(p1, spec, rmPage.opId, gUndo)
        val uBottom = fx.add(p1, bottom, rmBottom.opId, gUndo)
        val uTop = fx.add(p1, top, rmTop.opId, gUndo)
        val rTop = fx.rm(p1, top, uTop.opId, gRedo)
        val rBottom = fx.rm(p1, bottom, uBottom.opId, gRedo)
        val rPage = fx.rmPage(p1, uPage.opId, gRedo)
        return listOf(
            fx.templatePage(p0), fx.mkPage(p1, spec), fx.add(p1, bottom), fx.add(p1, top),
            rmTop, rmBottom, rmPage, uPage, uBottom, uTop, rTop, rBottom, rPage,
        )
    }

    /** Mixed board combining `1.0` ungrouped ops, a `1.1` ungrouped op, and a `1.1` group. */
    fun mixedVersionBoardOps(): List<CanvasOp> = FixtureSession(MIXED_SEED).run {
        val (p0, g) = ids.nextPageId() to ids.nextGroupId()
        val (s0, s1, s2) = List(ERASE_COUNT) { stroke(it) }
        val addS2V11 = add(p0, s2, v = CanvasOp.SCHEMA_VERSION_1_1)
        listOf(templatePage(p0), add(p0, s0), add(p0, s1), addS2V11, rm(p0, s0, g = g), rm(p0, s1, g = g))
    }

    /** Rejected: reverts only the last op of a 2-op erase group. */
    fun partialRevertLog(): RejectedFixtureLog = twoOpEraseSetup("partial_revert", "Partial group revert") { fx, p0 ->
        listOf(fx.add(p0, second, e2.opId, fx.ids.nextGroupId()))
    }

    /** Rejected: shares one `groupId` between an undo op and a new op without `revertsOpId`. */
    fun mixedGroupLog(): RejectedFixtureLog = twoOpEraseSetup("mixed_group", "Mixed revertsOpId in group") { fx, p0 ->
        val g = fx.ids.nextGroupId()
        listOf(fx.add(p0, second, e2.opId, g), fx.add(p0, fx.stroke(2), g = g))
    }

    /** Rejected: reverts a 2-op erase group in forward order instead of reverse order. */
    fun wrongOrderRevertLog(): RejectedFixtureLog =
        twoOpEraseSetup("wrong_order_revert", "Wrong revert order in group") { fx, p0 ->
            val g = fx.ids.nextGroupId()
            listOf(fx.add(p0, first, e1.opId, g), fx.add(p0, second, e2.opId, g))
        }

    /** Rejected: reuses a `groupId` already present earlier in the board's op log. */
    fun reusedGroupIdLog(): RejectedFixtureLog = twoOpEraseSetup("reused_group_id", "Reused groupId") { fx, p0 ->
        listOf(fx.add(p0, fx.stroke(2), g = gErase), fx.add(p0, fx.stroke(EXTRA_STROKE_INDEX), g = gErase))
    }

    /** Rejected: teacher `remove_page` while the page still has an element on it. */
    fun removePageOnNonEmptyPageLog(): RejectedFixtureLog = FixtureSession(REJECTED_SEED).run {
        val (p0, p1) = ids.nextPageId() to ids.nextPageId()
        val setup = listOf(templatePage(p0), mkPage(p1, PageSpec(1, PageBackground.PLAIN)), add(p1, stroke(0)))
        RejectedFixtureLog("remove_page_on_non_empty_page", setup, listOf(rmPage(p1)), "remove_page on non-empty page")
    }

    /** Valid ADR 0008 fixture logs keyed by descriptive name. */
    fun allValidNamed(): Map<String, List<CanvasOp>> = linkedMapOf(
        "grouped_erase" to groupedEraseOps(),
        "split_stroke" to splitStrokeOps(),
        "page_delete" to pageDeleteOps(),
        "mixed_version_board" to mixedVersionBoardOps(),
    )

    /** Rejected ADR 0008 fixture scenarios keyed by descriptive name. */
    fun allRejectedNamed(): Map<String, RejectedFixtureLog> = linkedMapOf(
        "partial_revert" to partialRevertLog(),
        "mixed_group" to mixedGroupLog(),
        "wrong_order_revert" to wrongOrderRevertLog(),
        "reused_group_id" to reusedGroupIdLog(),
        "remove_page_on_non_empty_page" to removePageOnNonEmptyPageLog(),
    )

    internal class FixtureSession(seed: Long) {
        private val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(seed))
        private val boardId: BoardId = ids.nextBoardId()
        private val teacher = Author.Teacher(ids.nextUserId())
        private val system = Author.System(SystemReason.TEMPLATE)

        fun stroke(index: Int): Element.Stroke {
            val y = START_Y + index * STEP_Y
            val pts = listOf(StrokePoint(START_X, y, PRESSURE, 0L), StrokePoint(START_X + SPAN_X, y, PRESSURE, DT_MS))
            return Element.Stroke(ids.nextElementId(), Bounds(START_X, y, SPAN_X, HEIGHT), PEN_BRUSH, pts)
        }

        fun templatePage(p: PageId) =
            CanvasOp.CreatePage(ids.nextOpId(), boardId, p, system, PageSpec(0, PageBackground.PLAIN), nextTime())

        fun mkPage(p: PageId, spec: PageSpec, rev: OpId? = null, g: GroupId? = null) =
            CanvasOp.CreatePage(ids.nextOpId(), boardId, p, teacher, spec, nextTime(), rev, g)

        fun rmPage(p: PageId, rev: OpId? = null, g: GroupId? = null) =
            CanvasOp.RemovePage(ids.nextOpId(), boardId, p, teacher, nextTime(), rev, g)

        fun add(p: PageId, el: Element, rev: OpId? = null, g: GroupId? = null, v: String = versionFor(g)) =
            CanvasOp.AddElement(ids.nextOpId(), boardId, p, teacher, el, nextTime(), rev, g, v)

        fun rm(p: PageId, el: Element, rev: OpId? = null, g: GroupId? = null) =
            CanvasOp.RemoveElement(ids.nextOpId(), boardId, p, teacher, el.id, nextTime(), rev, g)

        private fun nextTime() = clock.now().also { clock.advanceBy(1.milliseconds) }
        private fun versionFor(g: GroupId?) = CanvasOp.schemaVersionFor(g)
    }
}

private const val REJECTED_SEED = 601L
private const val START_X = 40.0
private const val START_Y = 60.0
private const val SPAN_X = 60.0
private const val STEP_Y = 30.0
private const val HEIGHT = 10.0
private const val PRESSURE = 0.5
private const val DT_MS = 16L
private val PEN_BRUSH = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default"))

private data class EraseSetup(
    val first: Element.Stroke,
    val second: Element.Stroke,
    val gErase: GroupId,
    val e1: CanvasOp.RemoveElement,
    val e2: CanvasOp.RemoveElement,
)

private fun twoOpEraseSetup(
    name: String,
    reason: String,
    buildRejected: EraseSetup.(GroupFixtureLogs.FixtureSession, PageId) -> List<CanvasOp>,
): RejectedFixtureLog = GroupFixtureLogs.FixtureSession(REJECTED_SEED).run {
    val (p0, g) = ids.nextPageId() to ids.nextGroupId()
    val (first, second) = stroke(0) to stroke(1)
    val (e1, e2) = rm(p0, first, g = g) to rm(p0, second, g = g)
    val setup = listOf(templatePage(p0), add(p0, first), add(p0, second), e1, e2)
    RejectedFixtureLog(name, setup, EraseSetup(first, second, g, e1, e2).buildRejected(this, p0), reason)
}
