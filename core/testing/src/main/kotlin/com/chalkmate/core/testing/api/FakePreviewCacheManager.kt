package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.PreviewCacheManager

/**
 * In-memory fake [PreviewCacheManager] tracking call counts and supporting failure injection (`S16-02`, `ST4`).
 */
class FakePreviewCacheManager(initialBytes: Long = 0L) : PreviewCacheManager {
    private val lock = Any()
    private var currentBytes: Long = initialBytes.coerceAtLeast(0L)
    private var sizeCalls: Int = 0
    private var clearCalls: Int = 0
    private var nextFailure: Throwable? = null

    val getCacheSizeCallCount: Int
        get() = synchronized(lock) { sizeCalls }

    val clearCacheCallCount: Int
        get() = synchronized(lock) { clearCalls }

    override suspend fun getCacheSizeBytes(): Long {
        val failure = synchronized(lock) {
            sizeCalls++
            nextFailure.also { nextFailure = null }
        }
        if (failure != null) throw failure
        return synchronized(lock) { currentBytes }
    }

    override suspend fun clearCache(): Long {
        val failure = synchronized(lock) {
            clearCalls++
            nextFailure.also { nextFailure = null }
        }
        if (failure != null) throw failure
        return synchronized(lock) {
            val freed = currentBytes
            currentBytes = 0L
            freed
        }
    }

    fun setCacheSizeBytes(bytes: Long) = synchronized(lock) {
        currentBytes = bytes.coerceAtLeast(0L)
    }

    fun failNextWith(error: Throwable) = synchronized(lock) {
        nextFailure = error
    }

    fun reset(initialBytes: Long = 0L) = synchronized(lock) {
        currentBytes = initialBytes.coerceAtLeast(0L)
        sizeCalls = 0
        clearCalls = 0
        nextFailure = null
    }
}
