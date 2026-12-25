package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.PdfPageStreamImporter
import com.chalkmate.core.domain.api.PdfPageStreamSummary

/**
 * In-memory fake [PdfPageStreamImporter] delivering pages sequentially to verify streaming commit
 * order, truncation notices, and partial-failure rollback (`S13-02`, `PI2`).
 */
class FakePdfPageStreamImporter(
    private val defaultPages: List<ByteArray> = listOf(BetaPolishFixtures.sampleThumbnailPngBytes()),
    private val defaultTotalSourcePages: Int = defaultPages.size,
    private val defaultTruncated: Boolean = false,
) : PdfPageStreamImporter {
    private val lock = Any()
    private val recorded = mutableListOf<Pair<String, Int>>()
    private var nextFailure: Throwable? = null
    private var failAfterPages: Pair<Int, Throwable>? = null

    val calls: List<Pair<String, Int>>
        get() = synchronized(lock) { recorded.toList() }

    override suspend fun renderPdfPagesStream(
        uri: String,
        maxPages: Int,
        onPage: suspend (pageIndex: Int, pngBytes: ByteArray) -> Result<Unit>,
    ): Result<PdfPageStreamSummary> {
        val (initialFailure, partialFailure) = synchronized(lock) {
            recorded += uri to maxPages
            nextFailure.also { nextFailure = null } to failAfterPages.also { failAfterPages = null }
        }
        val pagesToEmit = defaultPages.take(maxPages)
        var failure = initialFailure
        if (failure == null) {
            for ((index, pngBytes) in pagesToEmit.withIndex()) {
                val injected = partialFailure?.takeIf { index == it.first }?.second
                val pageError = injected ?: onPage(index, pngBytes).exceptionOrNull()
                if (pageError != null) {
                    failure = pageError
                    break
                }
            }
        }
        return if (failure != null) {
            Result.failure(failure)
        } else {
            Result.success(
                PdfPageStreamSummary(
                    importedPageCount = pagesToEmit.size,
                    totalSourcePages = maxOf(defaultTotalSourcePages, pagesToEmit.size),
                    truncated = defaultTruncated,
                ),
            )
        }
    }

    fun failNextWith(error: Throwable) = synchronized(lock) { nextFailure = error }

    fun failAfterEmitting(pageCount: Int, error: Throwable) = synchronized(lock) {
        failAfterPages = pageCount to error
    }

    fun reset() = synchronized(lock) {
        recorded.clear()
        nextFailure = null
        failAfterPages = null
    }
}
