package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BACKUP_FILE_EXTENSION
import com.chalkmate.core.domain.api.BoardBackupExporter
import com.chalkmate.core.domain.api.ExportedBackup
import com.chalkmate.core.domain.api.MIME_TYPE_CHALKMATE_BACKUP
import com.chalkmate.core.model.BoardId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/**
 * In-memory fake [BoardBackupExporter] recording calls with failure injection, optional delay, and
 * an explicit hold/release gate (`S8-06`).
 */
class FakeBoardBackupExporter(
    private val resultFactory: (BoardId) -> Result<ExportedBackup> = { boardId ->
        Result.success(
            ExportedBackup(
                uri = "fake://exports/${boardId.value}$BACKUP_FILE_EXTENSION",
                displayName = "${boardId.value}$BACKUP_FILE_EXTENSION",
                mimeType = MIME_TYPE_CHALKMATE_BACKUP,
                sizeBytes = DEFAULT_BACKUP_SIZE_BYTES,
            ),
        )
    },
) : BoardBackupExporter {
    private val lock = Any()
    private val recorded = mutableListOf<BoardId>()
    private var nextResult: Result<ExportedBackup>? = null
    private var exportGate: CompletableDeferred<Unit>? = null

    @Volatile
    var delayMs: Long = 0L

    val calls: List<BoardId>
        get() = synchronized(lock) { recorded.toList() }

    override suspend fun exportBackup(boardId: BoardId): Result<ExportedBackup> {
        val (gate, waitMs) = synchronized(lock) {
            recorded += boardId
            exportGate to delayMs
        }
        gate?.await()
        if (waitMs > 0L) delay(waitMs)
        val overrideResult = synchronized(lock) { nextResult.also { nextResult = null } }
        return overrideResult ?: resultFactory(boardId)
    }

    fun failNextWith(error: Throwable) = synchronized(lock) { nextResult = Result.failure(error) }

    fun succeedNextWith(backup: ExportedBackup) = synchronized(lock) { nextResult = Result.success(backup) }

    fun hold(): CompletableDeferred<Unit> = synchronized(lock) {
        CompletableDeferred<Unit>().also { exportGate = it }
    }

    fun release() {
        synchronized(lock) { exportGate.also { exportGate = null } }?.complete(Unit)
    }

    fun reset() = synchronized(lock) {
        recorded.clear()
        nextResult = null
        delayMs = 0L
        exportGate = null
    }

    private companion object {
        const val DEFAULT_BACKUP_SIZE_BYTES = 4_096L
    }
}
