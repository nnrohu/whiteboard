package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.LocalImageAssetStore
import com.chalkmate.core.model.AssetId

/**
 * In-memory fake implementation of [LocalImageAssetStore] supporting put/get/delete, orphan
 * cleanup, and one-shot failure injection without touching disk (`S7-06`).
 */
class FakeLocalImageAssetStore : LocalImageAssetStore {
    private val assets = linkedMapOf<AssetId, ByteArray>()
    private var nextPutFailure: Throwable? = null

    var putCount: Int = 0
        private set
    var deleteCount: Int = 0
        private set

    fun failNextPutWith(error: Throwable) {
        nextPutFailure = error
    }

    fun seed(assetId: AssetId, pngBytes: ByteArray = MINIMAL_PNG_BYTES) {
        assets[assetId] = pngBytes.copyOf()
    }

    fun reset() {
        assets.clear()
        nextPutFailure = null
        putCount = 0
        deleteCount = 0
    }

    override suspend fun putPng(assetId: AssetId, pngBytes: ByteArray): Result<Unit> {
        putCount++
        val failure = nextPutFailure
        return if (failure != null) {
            nextPutFailure = null
            Result.failure(failure)
        } else {
            assets[assetId] = pngBytes.copyOf()
            Result.success(Unit)
        }
    }

    override suspend fun getPngBytes(assetId: AssetId): ByteArray? = assets[assetId]?.copyOf()

    override suspend fun deleteAsset(assetId: AssetId) {
        deleteCount++
        assets.remove(assetId)
    }

    override suspend fun listAssetIds(): Set<AssetId> = assets.keys.toSet()

    override suspend fun deleteUnreferenced(referencedAssetIds: Set<AssetId>): Int {
        val stale = assets.keys - referencedAssetIds
        stale.forEach { id ->
            assets.remove(id)
            deleteCount++
        }
        return stale.size
    }

    companion object {
        val MINIMAL_PNG_BYTES: ByteArray = byteArrayOf(
            0x89.toByte(),
            0x50,
            0x4E,
            0x47,
            0x0D,
            0x0A,
            0x1A,
            0x0A,
            0x00,
            0x00,
            0x00,
            0x0D,
        )
    }
}
