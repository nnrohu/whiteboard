package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardBackupImporter
import com.chalkmate.core.domain.api.ImportedBoardResult
import com.chalkmate.core.model.BoardId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/**
 * In-memory fake [BoardBackupImporter] recording document URIs with failure injection, optional
 * delay, and an explicit hold/release gate (`S8-06`).
 */
class FakeBoardBackupImporter(
    private val resultFactory: (String) -> Result<ImportedBoardResult> = {
        Result.success(
            ImportedBoardResult(
                boardId = BoardId("b_imported01"),
                title = "Imported Board",
                pageCount = 1,
                opCount = 2,
                assetCount = 0,
            ),
        )
    },
) : BoardBackupImporter {
    private val lock = Any()
    private val recorded = mutableListOf<String>()
    private var nextResult: Result<ImportedBoardResult>? = null
    private var importGate: CompletableDeferred<Unit>? = null

    @Volatile
    var delayMs: Long = 0L

    val calls: List<String>
        get() = synchronized(lock) { recorded.toList() }

    override suspend fun importBackup(uri: String): Result<ImportedBoardResult> {
        val (gate, waitMs) = synchronized(lock) {
            recorded += uri
            importGate to delayMs
        }
        gate?.await()
        if (waitMs > 0L) delay(waitMs)
        val overrideResult = synchronized(lock) { nextResult.also { nextResult = null } }
        return overrideResult ?: resultFactory(uri)
    }

    fun failNextWith(error: Throwable) = synchronized(lock) { nextResult = Result.failure(error) }

    fun succeedNextWith(result: ImportedBoardResult) = synchronized(lock) { nextResult = Result.success(result) }

    fun hold(): CompletableDeferred<Unit> = synchronized(lock) {
        CompletableDeferred<Unit>().also { importGate = it }
    }

    fun release() {
        synchronized(lock) { importGate.also { importGate = null } }?.complete(Unit)
    }

    fun reset() = synchronized(lock) {
        recorded.clear()
        nextResult = null
        delayMs = 0L
        importGate = null
    }
}
