package com.chalkmate.core.data.repository

import com.chalkmate.core.data.room.BoardDeleteDao
import com.chalkmate.core.data.room.BoardDeletionEntity
import com.chalkmate.core.data.room.BoardLogStatsRow
import com.chalkmate.core.data.room.BoardSummaryDao
import com.chalkmate.core.data.room.BoardSummaryEntity
import com.chalkmate.core.data.room.CanvasOpDao
import com.chalkmate.core.data.room.CanvasOpEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

internal class FakeCanvasOpDao : CanvasOpDao {
    private var nextSeq = 1L
    var requireTransaction: () -> Unit = {}
    var getByBoardIdCallCount: Int = 0
    var getByBoardAndPageIdCallCount: Int = 0
    var getAfterCallCount: Int = 0
    var failAfterInserts: Int? = null
    private val state = MutableStateFlow<List<CanvasOpEntity>>(emptyList())

    override suspend fun insertAll(entities: List<CanvasOpEntity>): List<Long> {
        requireTransaction()
        val updated = state.value.toMutableList()
        val seenOpIds = updated.mapTo(HashSet()) { it.opId }
        val assignedSeqs = ArrayList<Long>(entities.size)
        val failAt = failAfterInserts
        entities.forEachIndexed { index, entity ->
            if (!seenOpIds.add(entity.opId)) {
                throw IllegalStateException("UNIQUE constraint failed: canvas_ops.op_id=${entity.opId}")
            }
            val seq = nextSeq++
            updated += entity.copy(seq = seq)
            assignedSeqs += seq
            if (failAt != null && index + 1 == failAt) {
                state.value = updated
                failAfterInserts = null
                throw IllegalStateException("Simulated store failure after $failAt op(s)")
            }
        }
        state.value = updated
        return assignedSeqs
    }

    override suspend fun getByBoardId(boardId: String): List<CanvasOpEntity> {
        getByBoardIdCallCount++
        return state.value.filter { it.boardId == boardId }.sortedBy { it.seq }
    }

    override suspend fun getByBoardAndPageId(boardId: String, pageId: String): List<CanvasOpEntity> {
        getByBoardAndPageIdCallCount++
        return state.value.filter { it.boardId == boardId && it.pageId == pageId }.sortedBy { it.seq }
    }

    override suspend fun getByBoardExcludingPageUpTo(
        boardId: String,
        pageId: String,
        maxSeq: Long,
    ): List<CanvasOpEntity> = state.value
        .filter { it.boardId == boardId && (it.pageId == null || it.pageId != pageId || it.seq > maxSeq) }
        .sortedBy { it.seq }

    override suspend fun getByBoardIdAfter(boardId: String, afterSeq: Long): List<CanvasOpEntity> {
        getAfterCallCount++
        return state.value.filter { it.boardId == boardId && it.seq > afterSeq }.sortedBy { it.seq }
    }

    override fun observeByBoardId(boardId: String): Flow<List<CanvasOpEntity>> =
        state.map { rows -> rows.filter { it.boardId == boardId }.sortedBy { it.seq } }

    override fun observeMaxSeq(boardId: String): Flow<Long> =
        state.map { rows -> rows.filter { it.boardId == boardId }.maxOfOrNull { it.seq } ?: 0L }

    override fun observeBoardIds(): Flow<List<String>> = state.map { rows ->
        rows.groupBy { it.boardId }.entries.sortedBy { (_, boardRows) -> boardRows.minOf { it.seq } }.map { it.key }
    }

    fun insertRaw(entity: CanvasOpEntity) {
        state.value += entity.copy(seq = nextSeq++)
    }

    fun rows(): List<CanvasOpEntity> = state.value

    fun deleteByBoardGuarded(boardId: String, guards: Set<String>): Int {
        check(boardId in guards) { "canvas_ops is append-only: deletes are forbidden" }
        val before = state.value
        val remaining = before.filterNot { it.boardId == boardId }
        state.value = remaining
        return before.size - remaining.size
    }

    fun restore(snapshot: List<CanvasOpEntity>) {
        state.value = snapshot
    }
}

internal class FakeBoardSummaryDao(private val opDao: FakeCanvasOpDao) : BoardSummaryDao {
    private val state = MutableStateFlow<List<BoardSummaryEntity>>(emptyList())

    override suspend fun upsert(entity: BoardSummaryEntity) {
        state.value = state.value.filterNot { it.boardId == entity.boardId } + entity
    }

    override suspend fun upsertAll(entities: List<BoardSummaryEntity>) {
        val replaced = entities.mapTo(HashSet()) { it.boardId }
        state.value = state.value.filterNot { it.boardId in replaced } + entities
    }

    override fun observeAll(): Flow<List<BoardSummaryEntity>> = state.map(::sorted)

    override suspend fun getAll(): List<BoardSummaryEntity> = sorted(state.value)

    override suspend fun getByBoardId(boardId: String): BoardSummaryEntity? =
        state.value.firstOrNull { it.boardId == boardId }

    override suspend fun deleteByBoardId(boardId: String): Int {
        val before = state.value
        val remaining = before.filterNot { it.boardId == boardId }
        state.value = remaining
        return before.size - remaining.size
    }

    override suspend fun deleteOrphanSummaries(): Int {
        val live = opDao.rows().mapTo(HashSet()) { it.boardId }
        val before = state.value
        val remaining = before.filter { it.boardId in live }
        state.value = remaining
        return before.size - remaining.size
    }

    override suspend fun getBoardLogStats(): List<BoardLogStatsRow> = opDao.rows()
        .groupBy { it.boardId }
        .map { (boardId, rows) -> BoardLogStatsRow(boardId = boardId, maxSeq = rows.maxOf { it.seq }) }

    override suspend fun getPageMaxSeq(boardId: String, pageId: String): Long? =
        opDao.rows().filter { it.boardId == boardId && it.pageId == pageId }.maxOfOrNull { it.seq }

    fun rows(): List<BoardSummaryEntity> = state.value

    fun replaceAll(entities: List<BoardSummaryEntity>) {
        state.value = entities
    }

    fun clearAll() {
        state.value = emptyList()
    }

    private fun sorted(items: List<BoardSummaryEntity>): List<BoardSummaryEntity> = items.sortedWith(
        compareByDescending<BoardSummaryEntity> { it.lastChangedAtEpochMs }.thenByDescending { it.lastSeq },
    )
}

internal class FakeBoardDeleteDao(private val opDao: FakeCanvasOpDao, private val summaryDao: FakeBoardSummaryDao) :
    BoardDeleteDao {
    private val guards = LinkedHashSet<String>()
    var failOnDeleteSummary: Throwable? = null
    var failOnDeleteGuard: Throwable? = null

    override suspend fun insertDeletionGuard(guard: BoardDeletionEntity) {
        guards += guard.boardId
    }

    override suspend fun deleteOpsForBoard(boardId: String): Int = opDao.deleteByBoardGuarded(boardId, guards)

    override suspend fun deleteSummaryForBoard(boardId: String): Int {
        failOnDeleteSummary?.let { failure ->
            failOnDeleteSummary = null
            throw failure
        }
        return summaryDao.deleteByBoardId(boardId)
    }

    override suspend fun deleteDeletionGuard(boardId: String): Int {
        failOnDeleteGuard?.let { failure ->
            failOnDeleteGuard = null
            throw failure
        }
        return if (guards.remove(boardId)) 1 else 0
    }

    override suspend fun getImageOpPayloadsForBoard(boardId: String): List<String> = opDao.rows()
        .filter { it.boardId == boardId && "\"image\"" in it.payloadJson }
        .map { it.payloadJson }

    override suspend fun getAllImageOpPayloads(): List<String> = opDao.rows()
        .filter { "\"image\"" in it.payloadJson }
        .map { it.payloadJson }

    fun guardRows(): Set<String> = guards.toSet()

    fun restoreGuards(snapshot: Set<String>) {
        guards.clear()
        guards.addAll(snapshot)
    }
}

internal class FakeTransactionRunner(
    private val opDao: FakeCanvasOpDao,
    private val summaryDao: FakeBoardSummaryDao? = null,
    private val deleteDao: FakeBoardDeleteDao? = null,
) : OpLogTransactionRunner {
    var commitCount: Int = 0
    var active: Boolean = false
    var failOnCommit: Throwable? = null

    init {
        opDao.requireTransaction = { check(active) { "DAO insertAll must run inside runInTransaction" } }
    }

    override suspend fun runInTransaction(block: suspend () -> Unit) {
        check(!active) { "Nested transactions are unexpected" }
        val beforeOps = opDao.rows()
        val beforeSummaries = summaryDao?.rows()
        val beforeGuards = deleteDao?.guardRows()
        active = true
        try {
            block()
            failOnCommit?.let { failure ->
                failOnCommit = null
                throw failure
            }
            commitCount++
        } catch (t: Throwable) {
            opDao.restore(beforeOps)
            if (beforeSummaries != null) summaryDao.replaceAll(beforeSummaries)
            if (beforeGuards != null) deleteDao.restoreGuards(beforeGuards)
            throw t
        } finally {
            active = false
        }
    }
}
