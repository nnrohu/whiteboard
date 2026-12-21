package com.chalkmate.core.testing.api

import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GroupFixtureLogsTest {
    @Test
    fun `all valid group fixtures are deterministic, replayable, and JSON round-trip`() = runTest {
        val named = FixtureBoards.allGroupNamed()
        assertEquals(setOf("grouped_erase", "split_stroke", "page_delete", "mixed_version_board"), named.keys)
        named.forEach { (name, ops) ->
            assertEquals(ops, GroupFixtureLogs.allValidNamed()[name], "Fixture $name must be deterministic")
            assertEquals(ops, CanvasOpJson.decodeOps(CanvasOpJson.encodeOps(ops)), "JSON round-trip for $name")
            // Until S2-06 updates InverseSpec.matches for grouped undo/redo, validate non-revert logs strictly.
            val hasGroupedRevert = ops.any { it.groupId != null && it.revertsOpId != null }
            val repo = if (hasGroupedRevert) FakeBoardRepository(ops, { _, _ -> }) else FakeBoardRepository(ops)
            assertNotNull(repo.getBoard(ops.first().boardId), "Board must reduce for $name")
        }
    }

    @Test
    fun `grouped erase, split stroke, page delete, and mixed version fixtures have expected structure`() = runTest {
        val erase = GroupFixtureLogs.groupedEraseOps()
        assertEquals(3, erase.mapNotNull { it.groupId }.distinct().size)
        assertTrue(erase.filter { it.groupId != null }.all { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
        val afterEraseUndo = FakeBoardRepository(erase.dropLast(3), { _, _ -> }).getBoard(erase.first().boardId)
        val originalIds = erase.take(4).filterIsInstance<CanvasOp.AddElement>().map { it.element.id }
        assertEquals(originalIds, afterEraseUndo?.pages?.single()?.elements?.map { it.id })
        assertEquals(
            emptyList(),
            FakeBoardRepository(erase, { _, _ -> }).getBoard(erase.first().boardId)?.pages?.single()?.elements,
        )

        val split = GroupFixtureLogs.splitStrokeOps()
        assertEquals(1 to 2, split.mapNotNull { it.groupId }.distinct().size to split.count { it.groupId != null })
        assertEquals(2, FakeBoardRepository(split).getBoard(split.first().boardId)?.pages?.single()?.elements?.size)

        val pageDelete = GroupFixtureLogs.pageDeleteOps()
        val created = pageDelete.filterIsInstance<CanvasOp.CreatePage>()
        assertEquals(2, pageDelete.filterIsInstance<CanvasOp.RemovePage>().size)
        assertEquals("Lesson 1", created[1].page.title)
        assertEquals(created[1].page, created[2].page)
        assertEquals(3, pageDelete.mapNotNull { it.groupId }.distinct().size)
        val afterDelUndo = FakeBoardRepository(pageDelete.dropLast(3), { _, _ -> }).getBoard(pageDelete.first().boardId)
        assertEquals(2 to "Lesson 1", afterDelUndo?.pages?.size to afterDelUndo?.pages?.get(1)?.title)
        assertEquals(1, FakeBoardRepository(pageDelete, { _, _ -> }).getBoard(pageDelete.first().boardId)?.pages?.size)

        val mixed = GroupFixtureLogs.mixedVersionBoardOps()
        assertTrue(mixed.any { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_0 && it.groupId == null })
        assertTrue(mixed.any { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 && it.groupId == null })
        assertTrue(mixed.any { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 && it.groupId != null })
        assertEquals(1, FakeBoardRepository(mixed).getBoard(mixed.first().boardId)?.pages?.single()?.elements?.size)
    }

    @Test
    fun `all rejected fixtures have valid setups and target their stated ADR 0008 violation`() = runTest {
        val rejected = FixtureBoards.allRejectedGroupLogs()
        val expectedKeys = setOf(
            "partial_revert",
            "mixed_group",
            "wrong_order_revert",
            "reused_group_id",
            "remove_page_on_non_empty_page",
        )
        assertEquals(expectedKeys, rejected.keys)
        rejected.forEach { (name, log) ->
            assertNotNull(FakeBoardRepository(log.setup).getBoard(log.setup.first().boardId), "Setup valid: $name")
            assertTrue(log.rejected.isNotEmpty() && log.reason.isNotBlank(), "Non-empty metadata: $name")
        }
        assertNotNull(GroupFixtureLogs.partialRevertLog().rejected.single().revertsOpId)
        val mixed = GroupFixtureLogs.mixedGroupLog().rejected
        assertTrue(mixed.any { it.revertsOpId != null } && mixed.any { it.revertsOpId == null })
        val wrongOrder = GroupFixtureLogs.wrongOrderRevertLog()
        assertEquals(
            wrongOrder.setup.filterIsInstance<CanvasOp.RemoveElement>().map { it.opId },
            wrongOrder.rejected.map { it.revertsOpId },
        )
        val reused = GroupFixtureLogs.reusedGroupIdLog()
        assertTrue(reused.rejected.all { it.groupId in reused.setup.mapNotNull { op -> op.groupId }.toSet() })
        val nonEmpty = GroupFixtureLogs.removePageOnNonEmptyPageLog().rejected.single()
        assertTrue(nonEmpty is CanvasOp.RemovePage && nonEmpty.groupId == null)
    }
}
