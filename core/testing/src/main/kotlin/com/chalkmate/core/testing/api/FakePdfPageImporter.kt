package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.ImportedPdfResult
import com.chalkmate.core.domain.api.PdfPageImporter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/**
 * In-memory fake [PdfPageImporter] recording `(uri, maxPages)` calls with success/failure
 * overrides, optional delay, and an explicit hold/release gate (`S10-03`, `PI1`).
 */
class FakePdfPageImporter(
    private val defaultResultFactory: (uri: String, maxPages: Int) -> Result<ImportedPdfResult> = { _, _ ->
        Result.success(
            ImportedPdfResult(
                pagePngs = listOf(BetaPolishFixtures.sampleThumbnailPngBytes()),
                totalSourcePages = 1,
                truncated = false,
            ),
        )
    },
) : PdfPageImporter {
    private val lock = Any()
    private val recorded = mutableListOf<Pair<String, Int>>()
    private var nextResult: Result<ImportedPdfResult>? = null
    private var importGate: CompletableDeferred<Unit>? = null

    @Volatile
    var delayMs: Long = 0L

    val calls: List<Pair<String, Int>>
        get() = synchronized(lock) { recorded.toList() }

    override suspend fun renderPdfPages(uri: String, maxPages: Int): Result<ImportedPdfResult> {
        val (gate, waitMs) = synchronized(lock) {
            recorded += uri to maxPages
            importGate to delayMs
        }
        gate?.await()
        if (waitMs > 0L) delay(waitMs)
        val overrideResult = synchronized(lock) { nextResult.also { nextResult = null } }
        return overrideResult ?: defaultResultFactory(uri, maxPages)
    }

    fun succeedNextWith(result: ImportedPdfResult) = synchronized(lock) { nextResult = Result.success(result) }

    fun failNextWith(error: Throwable) = synchronized(lock) { nextResult = Result.failure(error) }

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
