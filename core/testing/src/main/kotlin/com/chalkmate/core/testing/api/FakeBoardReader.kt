package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Snapshot-backed fake implementing [BoardReader] for tests that supply prebuilt [Board]
 * instances without constructing an op log (for example UI or Present-mode tests).
 *
 * For tests where writes through `OpLogWriter` must reflect in [BoardReader] and `OpLogReader`,
 * prefer [FakeBoardRepository].
 */
class FakeBoardReader(initialBoards: List<Board> = emptyList()) : BoardReader {
    private val lock = Any()
    private val boards = MutableStateFlow<Map<BoardId, Board>>(
        initialBoards.associateByTo(LinkedHashMap()) { it.id },
    )

    override fun observeBoardIds(): Flow<List<BoardId>> = boards.map { it.keys.toList() }.distinctUntilChanged()

    override fun observeBoard(boardId: BoardId): Flow<Board?> = boards.map { it[boardId] }.distinctUntilChanged()

    override suspend fun getBoard(boardId: BoardId): Board? = boards.value[boardId]

    /** Replaces or inserts [board] and notifies active observers. */
    fun setBoard(board: Board) {
        synchronized(lock) {
            boards.value = LinkedHashMap(boards.value).apply { put(board.id, board) }
        }
    }

    /** Removes the board matching [boardId], causing observers to emit `null`. */
    fun removeBoard(boardId: BoardId) {
        synchronized(lock) {
            boards.value = LinkedHashMap(boards.value).apply { remove(boardId) }
        }
    }

    /** Removes every board snapshot from this fake. */
    fun clear() {
        synchronized(lock) {
            boards.value = emptyMap()
        }
    }
}
