package com.chalkmate.core.model

import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.GroupFixtureLogs
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class GroupUndoRedoHistoryTest {
    @Test
    fun `all valid S2-04 group fixtures replay and match BoardReducer`() {
        val valid = GroupFixtureLogs.allValidNamed()
        assertEquals(setOf("grouped_erase", "split_stroke", "page_delete", "mixed_version_board"), valid.keys)
        valid.forEach { (name, ops) ->
            val boardId = ops.first().boardId
            val snap = UndoRedoHistory.rebuild(boardId, ops)
            assertEquals(BoardReducer.reduce(boardId, ops), snap.board, "Board mismatch for $name")
            UndoRedoHistory.validateAppendAll(boardId, emptyList(), ops)
        }
    }

    @Test
    fun `all rejected S2-04 group fixtures fail with messages naming the violated rule`() {
        val expectedFragments = mapOf(
            "partial_revert" to "Partial revert",
            "mixed_group" to "mixed group",
            "wrong_order_revert" to "Wrong revert order",
            "reused_group_id" to "Reused groupId",
            "remove_page_on_non_empty_page" to "remove_page on non-empty page",
        )
        GroupFixtureLogs.allRejectedNamed().forEach { (name, log) ->
            val boardId = log.setup.first().boardId
            val error = assertFailsWith<IllegalArgumentException>("Expected rejection for $name") {
                UndoRedoHistory.validateAppendAll(boardId, log.setup, log.rejected)
            }
            val fragment = expectedFragments.getValue(name)
            assertTrue(
                error.message.orEmpty().contains(fragment, ignoreCase = true),
                "Expected '$fragment' in message for $name, got: ${error.message}",
            )
        }
    }

    @Test
    fun `erase three in one drag, undo, redo, rebuild, undo restores original stacking order`() {
        val fx = GroupFixture()
        val ops = mutableListOf<CanvasOp>(fx.systemPage())
        val (a, b, c) = listOf("ink.default", "ink.blue", "ink.green").map(fx::stroke)
        listOf(a, b, c).forEach { ops += fx.add(fx.page0, it) }
        val gErase = fx.ids.nextGroupId()
        ops += listOf(a, b, c).map { fx.remove(fx.page0, it.id, gErase) }

        val afterErase = UndoRedoHistory.rebuild(fx.boardId, ops)
        assertTrue(afterErase.board.pages.single().elements.isEmpty())
        assertEquals(4, afterErase.undoGroups.size)

        val undoOps = afterErase.nextUndoGroup!!.toCanvasOps(fx.ids.nextGroupId(), fx.ids::nextOpId, fx.tick())
        assertEquals(3, undoOps.size)
        assertTrue(undoOps.all { it.groupId != null && it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
        UndoRedoHistory.validateAppendAll(fx.boardId, ops, undoOps)
        ops += undoOps
        val afterUndo = UndoRedoHistory.rebuild(fx.boardId, ops)
        assertEquals(listOf<Element>(a, b, c), afterUndo.board.pages.single().elements)
        assertEquals(1, afterUndo.redoGroups.size)

        val redoOps = afterUndo.nextRedoGroup!!.toCanvasOps(fx.ids.nextGroupId(), fx.ids::nextOpId, fx.tick())
        UndoRedoHistory.validateAppendAll(fx.boardId, ops, redoOps)
        ops += redoOps
        val afterRedo = UndoRedoHistory.rebuild(fx.boardId, ops)
        assertTrue(afterRedo.board.pages.single().elements.isEmpty())

        // Rebuild and undo again in one step.
        val undoAgain = afterRedo.nextUndoGroup!!.toCanvasOps(fx.ids.nextGroupId(), fx.ids::nextOpId, fx.tick())
        UndoRedoHistory.validateAppendAll(fx.boardId, ops, undoAgain)
        val finalSnap = UndoRedoHistory.rebuild(fx.boardId, ops + undoAgain)
        assertEquals(listOf<Element>(a, b, c), finalSnap.board.pages.single().elements)
    }

    @Test
    fun `split stroke is undone and redone in one step`() {
        val fx = GroupFixture()
        val gSplit = fx.ids.nextGroupId()
        val (p1, p2) = fx.stroke("ink.default") to fx.stroke("ink.default")
        val ops = mutableListOf<CanvasOp>(fx.systemPage(), fx.add(fx.page0, p1, gSplit), fx.add(fx.page0, p2, gSplit))

        val snap = UndoRedoHistory.rebuild(fx.boardId, ops)
        assertEquals(1, snap.undoGroups.size)
        val undoOps = snap.nextUndoGroup!!.toCanvasOps(fx.ids.nextGroupId(), fx.ids::nextOpId, fx.tick())
        assertEquals(listOf(p2.id, p1.id), undoOps.map { (it as CanvasOp.RemoveElement).elementId })
        UndoRedoHistory.validateAppendAll(fx.boardId, ops, undoOps)
        ops += undoOps
        assertTrue(UndoRedoHistory.rebuild(fx.boardId, ops).board.pages.single().elements.isEmpty())

        val redoOps = UndoRedoHistory.rebuild(fx.boardId, ops)
            .nextRedoGroup!!
            .toCanvasOps(fx.ids.nextGroupId(), fx.ids::nextOpId, fx.tick())
        assertEquals(listOf(p1.id, p2.id), redoOps.map { (it as CanvasOp.AddElement).element.id })
        UndoRedoHistory.validateAppendAll(fx.boardId, ops, redoOps)
        assertEquals(
            listOf<Element>(p1, p2),
            UndoRedoHistory.rebuild(fx.boardId, ops + redoOps).board.pages.single().elements,
        )
    }

    @Test
    fun `deleting system first page with elements restores index, meta, and stacking order on undo and redo`() {
        val fx = GroupFixture()
        val p1 = fx.ids.nextPageId()
        val (bottom, top) = fx.stroke("ink.default") to fx.stroke("ink.red")
        val ops = mutableListOf<CanvasOp>(
            fx.systemPage(bg = PageBackground.RULED, title = "Cover"),
            fx.createPage(p1, 1, bg = PageBackground.GRID, title = "Page 2"),
            fx.add(fx.page0, bottom),
            fx.add(fx.page0, top),
        )
        val gDel = fx.ids.nextGroupId()
        val deleteOps = listOf(
            fx.remove(fx.page0, top.id, gDel),
            fx.remove(fx.page0, bottom.id, gDel),
            fx.removePage(fx.page0, gDel),
        )
        UndoRedoHistory.validateAppendAll(fx.boardId, ops, deleteOps)
        ops += deleteOps
        assertEquals(listOf(p1), UndoRedoHistory.rebuild(fx.boardId, ops).board.pages.map { it.id })

        val afterDelete = UndoRedoHistory.rebuild(fx.boardId, ops)
        val undoOps = afterDelete.nextUndoGroup!!.toCanvasOps(fx.ids.nextGroupId(), fx.ids::nextOpId, fx.tick())
        assertTrue(undoOps[0] is CanvasOp.CreatePage)
        assertEquals(bottom.id, (undoOps[1] as CanvasOp.AddElement).element.id)
        assertEquals(top.id, (undoOps[2] as CanvasOp.AddElement).element.id)
        UndoRedoHistory.validateAppendAll(fx.boardId, ops, undoOps)
        ops += undoOps

        val restored = UndoRedoHistory.rebuild(fx.boardId, ops)
        assertEquals(listOf(fx.page0, p1), restored.board.pages.map { it.id })
        assertEquals(PageBackground.RULED, restored.board.pages[0].background)
        assertEquals("Cover", restored.board.pages[0].title)
        assertEquals(listOf<Element>(bottom, top), restored.board.pages[0].elements)

        val redoOps = restored.nextRedoGroup!!.toCanvasOps(fx.ids.nextGroupId(), fx.ids::nextOpId, fx.tick())
        UndoRedoHistory.validateAppendAll(fx.boardId, ops, redoOps)
        ops += redoOps
        val rebuilt = UndoRedoHistory.rebuild(fx.boardId, ops)
        assertEquals(listOf(p1), rebuilt.board.pages.map { it.id })
        assertTrue(rebuilt.canUndo && !rebuilt.canRedo)
    }

    @Test
    fun `rejects cross-page, cross-author, split-across-writes groupId, and non-teacher group violations`() {
        val fx = GroupFixture()
        val p1 = fx.ids.nextPageId()
        val (s0, s1) = fx.stroke("ink.default") to fx.stroke("ink.blue")
        val base = listOf(fx.systemPage(), fx.createPage(p1, 1))

        val gCrossPage = fx.ids.nextGroupId()
        val crossPageError = assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppendAll(
                fx.boardId,
                base,
                listOf(fx.add(fx.page0, s0, gCrossPage), fx.add(p1, s1, gCrossPage)),
            )
        }
        assertTrue(crossPageError.message.orEmpty().contains("G8"))

        val gCrossAuthor = fx.ids.nextGroupId()
        val crossAuthorError = assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppendAll(
                fx.boardId,
                base,
                listOf(fx.add(fx.page0, s0, gCrossAuthor), fx.add(fx.page0, s1, gCrossAuthor, author = fx.ai)),
            )
        }
        assertTrue(crossAuthorError.message.orEmpty().contains("authors", ignoreCase = true))

        // GroupId trailing at end of existing cannot be reused by a separate append.
        val gTrailing = fx.ids.nextGroupId()
        val existingWithGroup = base + fx.add(fx.page0, s0, gTrailing)
        val splitWriteError = assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppendAll(fx.boardId, existingWithGroup, listOf(fx.add(fx.page0, s1, gTrailing)))
        }
        assertTrue(splitWriteError.message.orEmpty().contains("Reused groupId"))
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppend(fx.boardId, existingWithGroup, fx.add(fx.page0, s1, gTrailing))
        }
    }

    @Test
    fun `grouped ai ops undo and redo as one teacher step while preserving ai attribution`() {
        val fx = GroupFixture()
        val p1 = fx.ids.nextPageId()
        val (s0, s1) = fx.stroke("ink.default") to fx.stroke("ink.blue")
        val base = listOf(fx.systemPage(), fx.createPage(p1, 1))
        val gAi = fx.ids.nextGroupId()
        val session = UndoRedoHistory.Session(fx.boardId)
        base.forEach(session::apply)
        session.apply(fx.add(fx.page0, fx.stroke("ink.green")))
        session.apply(session.snapshot().nextUndo!!.toCanvasOp(fx.ids.nextOpId(), fx.tick()))
        assertTrue(session.snapshot().canRedo)

        val aiOps = listOf(fx.add(fx.page0, s0, gAi, author = fx.ai), fx.add(fx.page0, s1, gAi, author = fx.ai))
        aiOps.forEach(session::apply)
        val afterAi = session.snapshot()
        assertEquals(gAi, afterAi.nextUndoGroup?.groupId)
        assertEquals(2, afterAi.nextUndoGroup?.size)
        assertEquals(setOf(s0.id, s1.id), afterAi.aiAuthoredElementIds)
        assertTrue(!afterAi.canRedo)
        assertFailsWith<IllegalArgumentException> {
            afterAi.nextUndoGroup!!.toCanvasOps(fx.ids.nextGroupId(), fx.ids::nextOpId, fx.tick())
                .forEach(session::apply)
        }
        val aiUndoOps = afterAi.nextUndoGroup!!.toCanvasOps(
            groupId = fx.ids.nextGroupId(),
            revertAuthor = fx.teacher,
            nextOpId = fx.ids::nextOpId,
            createdAt = fx.tick(),
        )
        aiUndoOps.forEach(session::apply)
        assertTrue(session.snapshot().aiAuthoredElementIds.isEmpty())
        assertTrue(session.snapshot().board.pages.first().elements.isEmpty())
        val aiRedoOps = session.snapshot().nextRedoGroup!!.toCanvasOps(
            groupId = fx.ids.nextGroupId(),
            revertAuthor = fx.teacher,
            nextOpId = fx.ids::nextOpId,
            createdAt = fx.tick(),
        )
        aiRedoOps.forEach(session::apply)
        assertEquals(setOf(s0.id, s1.id), session.snapshot().aiAuthoredElementIds)
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppendAll(
                fx.boardId,
                base + aiOps,
                listOf(fx.add(fx.page0, fx.stroke("ink.red"), gAi, author = fx.ai)),
            )
        }
    }

    @Test
    fun `single-op PendingGroup omits groupId, multi-op requires it, and ungrouped 1_1 inverse matches`() {
        val fx = GroupFixture()
        val s = fx.stroke("ink.default")
        val add = fx.add(fx.page0, s)
        val snap = UndoRedoHistory.rebuild(fx.boardId, listOf(fx.systemPage(), add))
        val singleUndo = snap.nextUndoGroup!!.toCanvasOps(fx.ids.nextGroupId(), fx.ids::nextOpId, fx.tick()).single()
        assertNull(singleUndo.groupId)
        assertEquals(CanvasOp.SCHEMA_VERSION_1_0, singleUndo.schemaVersion)

        val ungroupedV11Undo = CanvasOp.RemoveElement(
            opId = fx.ids.nextOpId(),
            boardId = fx.boardId,
            pageId = fx.page0,
            author = fx.teacher,
            elementId = s.id,
            createdAt = fx.tick(),
            revertsOpId = add.opId,
            groupId = null,
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_1,
        )
        UndoRedoHistory.validateAppendAll(fx.boardId, listOf(fx.systemPage(), add), listOf(ungroupedV11Undo))

        val gMulti = fx.ids.nextGroupId()
        val multiSnap = UndoRedoHistory.rebuild(
            fx.boardId,
            listOf(fx.systemPage(), fx.add(fx.page0, fx.stroke("ink.blue"), gMulti), fx.add(fx.page0, s, gMulti)),
        )
        assertFailsWith<IllegalArgumentException> {
            multiSnap.nextUndoGroup!!.toCanvasOps(null, fx.ids::nextOpId, fx.tick())
        }
    }

    private class GroupFixture {
        private val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(SEED))
        val boardId = ids.nextBoardId()
        val page0 = ids.nextPageId()
        val teacher = Author.Teacher(ids.nextUserId())
        val system = Author.System(SystemReason.TEMPLATE)
        val ai = Author.Ai(ids.nextRunId())

        fun tick() = clock.now().also { clock.advanceBy(1.milliseconds) }
        fun systemPage(bg: PageBackground = PageBackground.PLAIN, title: String? = null) =
            CanvasOp.CreatePage(ids.nextOpId(), boardId, page0, system, PageSpec(0, bg, title), tick())
        fun createPage(pageId: PageId, index: Int, bg: PageBackground = PageBackground.PLAIN, title: String? = null) =
            CanvasOp.CreatePage(ids.nextOpId(), boardId, pageId, teacher, PageSpec(index, bg, title), tick())
        fun removePage(pageId: PageId, g: GroupId? = null) =
            CanvasOp.RemovePage(ids.nextOpId(), boardId, pageId, teacher, tick(), groupId = g)
        fun add(pageId: PageId, el: Element, g: GroupId? = null, author: Author = teacher) =
            CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, author, el, tick(), groupId = g)
        fun remove(pageId: PageId, elId: ElementId, g: GroupId? = null) =
            CanvasOp.RemoveElement(ids.nextOpId(), boardId, pageId, teacher, elId, tick(), groupId = g)
        fun stroke(token: String) = Element.Stroke(
            ids.nextElementId(),
            Bounds(10.0, 20.0, 40.0, 12.0),
            Brush(BrushFamily.PEN, 4.0, ColorToken(token)),
            listOf(StrokePoint(12.0, 24.0, 0.5, 0L)),
        )
    }

    private companion object {
        const val SEED = 707L
    }
}
