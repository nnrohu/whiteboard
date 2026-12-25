package com.chalkmate.core.domain.api

/**
 * Pure-Kotlin port for inspecting and clearing derived dry-page preview cache bytes (`ST4`, `S16-02`).
 *
 * Implementations must operate strictly on disposable thumbnail caches (for example
 * `cacheDir/dry_pages/` and in-memory thumbnail LRUs) and must never delete board op logs,
 * user settings, or local image assets.
 */
interface PreviewCacheManager {
    /** Total size in bytes currently occupied by on-disk preview cache files. */
    suspend fun getCacheSizeBytes(): Long

    /**
     * Clears disposable preview cache files and in-memory thumbnail LRUs, returning the total
     * number of bytes reclaimed.
     */
    suspend fun clearCache(): Long
}
