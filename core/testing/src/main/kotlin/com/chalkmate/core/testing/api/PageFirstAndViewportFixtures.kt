package com.chalkmate.core.testing.api

import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.Viewport

/**
 * Deterministic fixture logs covering edge cases where page-first decoding ([getPageOps]) and
 * full-board replay could diverge (`S4-05`, `F3`, ADR 0010).
 */
object PageFirstFixtureLogs {
    private const val DELETED_PAGE_SEED = 901L
    private const val CROSS_PAGE_UNDO_SEED = 902L
    private const val GROUPED_PAGE_SEED = 903L
    private const val PAGE_ONE_TITLE = "Removed notes"
    private const val PAGE_GROUP_TITLE = "Worked example"

    /**
     * Two-page board where page 1 receives two strokes, then a grouped delete clears both strokes
     * and removes page 1 (`remove_page`), so page-first replay for page 1 yields no page.
     */
    fun deletedPageBoard(): List<CanvasOp> = GroupFixtureLogs.FixtureSession(DELETED_PAGE_SEED).run {
        val (p0, p1) = ids.nextPageId() to ids.nextPageId()
        val p1Spec = PageSpec(index = 1, background = PageBackground.PLAIN, title = PAGE_ONE_TITLE)
        val (keep, bottom, top) = listOf(stroke(0), stroke(1), stroke(2))
        val gDelete = ids.nextGroupId()
        listOf(
            templatePage(p0),
            add(p0, keep),
            mkPage(p1, p1Spec),
            add(p1, bottom),
            add(p1, top),
            rm(p1, top, g = gDelete),
            rm(p1, bottom, g = gDelete),
            rmPage(p1, g = gDelete),
        )
    }

    /**
     * Multi-page board with interleaved draws, cross-page undos, and cross-page redos so each
     * page's `revertsOpId` chain stays intact when read independently of the other page.
     */
    fun crossPageUndoRedoBoard(): List<CanvasOp> = GroupFixtureLogs.FixtureSession(CROSS_PAGE_UNDO_SEED).run {
        val (p0, p1) = ids.nextPageId() to ids.nextPageId()
        val (s0, s1, s2) = listOf(stroke(0), stroke(1), stroke(2))
        val addP0 = add(p0, s0)
        val addP1 = add(p1, s1)
        val addP1Second = add(p1, s2)
        val undoP1 = rm(p1, s2, rev = addP1Second.opId)
        val undoP1First = rm(p1, s1, rev = addP1.opId)
        val undoP0 = rm(p0, s0, rev = addP0.opId)
        val redoP0 = add(p0, s0, rev = undoP0.opId)
        val redoP1 = add(p1, s1, rev = undoP1First.opId)
        listOf(
            templatePage(p0),
            mkPage(p1, PageSpec(index = 1, background = PageBackground.PLAIN)),
            addP0,
            addP1,
            addP1Second,
            undoP1,
            undoP1First,
            undoP0,
            redoP0,
            redoP1,
        )
    }

    /**
     * Two-page board where page 1 holds a split-stroke `1.1` group plus a grouped erase and grouped
     * undo alongside unrelated strokes on page 0.
     */
    fun groupedPageOpsBoard(): List<CanvasOp> = GroupFixtureLogs.FixtureSession(GROUPED_PAGE_SEED).run {
        val (p0, p1) = ids.nextPageId() to ids.nextPageId()
        val (gSplit, gErase, gUndo) = listOf(ids.nextGroupId(), ids.nextGroupId(), ids.nextGroupId())
        val (other, partA, partB) = listOf(stroke(0), stroke(1), stroke(2))
        val rmB = rm(p1, partB, g = gErase)
        val rmA = rm(p1, partA, g = gErase)
        val undoA = add(p1, partA, rev = rmA.opId, g = gUndo)
        val undoB = add(p1, partB, rev = rmB.opId, g = gUndo)
        listOf(
            templatePage(p0),
            add(p0, other),
            mkPage(p1, PageSpec(index = 1, background = PageBackground.PLAIN, title = PAGE_GROUP_TITLE)),
            add(p1, partA, g = gSplit),
            add(p1, partB, g = gSplit),
            rmB,
            rmA,
            undoA,
            undoB,
        )
    }

    /** Named page-first fixture boards for parameterized verification tests. */
    fun allNamed(): Map<String, List<CanvasOp>> = linkedMapOf(
        "deleted_page" to deletedPageBoard(),
        "cross_page_undo_redo" to crossPageUndoRedoBoard(),
        "grouped_page_ops" to groupedPageOpsBoard(),
    )
}

/** Shared [Viewport] fixtures for zoom screenshot, transform, and hit-test verification (`S4-05`). */
object ViewportFixtures {
    private const val ZOOM_2X = 2.0
    private const val ZOOM_4X = 4.0

    val FIT: Viewport = Viewport.FIT
    val ZOOM_2X_CENTERED: Viewport = Viewport.FIT.zoomAroundCenter(ZOOM_2X)
    val ZOOM_4X_TOP_LEFT: Viewport = Viewport.clamped(ZOOM_4X, 0.0, 0.0)
    val ZOOM_4X_TOP_RIGHT: Viewport = Viewport.clamped(ZOOM_4X, Page.WIDTH, 0.0)
    val ZOOM_4X_BOTTOM_LEFT: Viewport = Viewport.clamped(ZOOM_4X, 0.0, Page.HEIGHT)
    val ZOOM_4X_BOTTOM_RIGHT: Viewport = Viewport.clamped(ZOOM_4X, Page.WIDTH, Page.HEIGHT)

    /** Named viewport fixtures ordered from fit through 2x centred and all four 4x corners. */
    fun allNamed(): Map<String, Viewport> = linkedMapOf(
        "fit" to FIT,
        "2x_centered" to ZOOM_2X_CENTERED,
        "4x_top_left" to ZOOM_4X_TOP_LEFT,
        "4x_top_right" to ZOOM_4X_TOP_RIGHT,
        "4x_bottom_left" to ZOOM_4X_BOTTOM_LEFT,
        "4x_bottom_right" to ZOOM_4X_BOTTOM_RIGHT,
    )
}
