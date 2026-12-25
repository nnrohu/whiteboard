package com.chalkmate.core.recognition.internal

import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelManager
import com.chalkmate.core.domain.api.HandwritingModelState
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Abstraction over ML Kit's [RemoteModelManager] so caching and state transitions are JVM-testable. */
internal interface ModelPackBackend {
    suspend fun isModelDownloaded(language: HandwritingLanguage): Boolean
    suspend fun downloadModel(language: HandwritingLanguage)
    suspend fun deleteModel(language: HandwritingLanguage)
}

private class MlKitModelPackBackend : ModelPackBackend {
    private val remoteModelManager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }

    override suspend fun isModelDownloaded(language: HandwritingLanguage): Boolean {
        val model = MlKitStrokeMapper.buildModel(language)
        return remoteModelManager.isModelDownloaded(model).awaitTask()
    }

    override suspend fun downloadModel(language: HandwritingLanguage) {
        val model = MlKitStrokeMapper.buildModel(language)
        remoteModelManager.download(model, DownloadConditions.Builder().build()).awaitTask()
    }

    override suspend fun deleteModel(language: HandwritingLanguage) {
        val model = MlKitStrokeMapper.buildModel(language)
        remoteModelManager.deleteDownloadedModel(model).awaitTask()
    }
}

/**
 * Manages on-device ML Kit Digital Ink language packs with zero automatic downloads (`HR1`,
 * `HR3`, `ADR 0015`). Emits [HandwritingModelState.Checking] during initial MDD lookup and caches
 * verified download status in memory until invalidated by [downloadModel] or [deleteModel].
 */
@Singleton
internal class MlKitHandwritingModelManager internal constructor(private val backend: ModelPackBackend) :
    HandwritingModelManager {
    @Inject
    constructor() : this(MlKitModelPackBackend())

    private val cachedDownloaded = ConcurrentHashMap<HandwritingLanguage, Boolean>()
    private val modelStates = MutableStateFlow(
        HandwritingLanguage.entries.associateWith<HandwritingLanguage, HandwritingModelState> {
            HandwritingModelState.NotDownloaded
        },
    )
    private val evictListeners = ConcurrentHashMap.newKeySet<(HandwritingLanguage) -> Unit>()

    fun registerEvictListener(listener: (HandwritingLanguage) -> Unit) {
        evictListeners += listener
    }

    @Suppress("TooGenericExceptionCaught")
    override fun observeModelStates(): Flow<Map<HandwritingLanguage, HandwritingModelState>> = channelFlow {
        val collector = launch {
            modelStates.collect { send(it) }
        }
        HandwritingLanguage.entries.forEach { language ->
            val needsCheck = cachedDownloaded[language] == null &&
                modelStates.value[language] != HandwritingModelState.Downloading
            if (needsCheck) {
                try {
                    isModelDownloaded(language)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Keep last known non-Checking state when ML Kit status lookup fails offline.
                }
            }
        }
        collector.join()
    }

    override suspend fun isModelDownloaded(language: HandwritingLanguage): Boolean {
        val cached = cachedDownloaded[language]
        return if (cached != null) {
            cached
        } else {
            refreshModelDownloaded(language)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun refreshModelDownloaded(language: HandwritingLanguage): Boolean {
        modelStates.update { current ->
            val currentState = current[language]
            if (currentState == HandwritingModelState.NotDownloaded) {
                current + (language to HandwritingModelState.Checking)
            } else {
                current
            }
        }
        return try {
            val downloaded = backend.isModelDownloaded(language)
            if (modelStates.value[language] != HandwritingModelState.Downloading) {
                cachedDownloaded[language] = downloaded
            }
            applyResolvedState(language, downloaded)
            downloaded
        } catch (e: CancellationException) {
            revertChecking(language)
            throw e
        } catch (e: Exception) {
            revertChecking(language)
            throw e
        }
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun downloadModel(language: HandwritingLanguage): Result<Unit> {
        cachedDownloaded.remove(language)
        modelStates.update { it + (language to HandwritingModelState.Downloading) }
        return try {
            backend.downloadModel(language)
            cachedDownloaded[language] = true
            modelStates.update { it + (language to HandwritingModelState.Ready) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            cachedDownloaded.remove(language)
            modelStates.update { it + (language to HandwritingModelState.NotDownloaded) }
            throw e
        } catch (e: Exception) {
            cachedDownloaded.remove(language)
            modelStates.update { it + (language to HandwritingModelState.DownloadFailed) }
            Result.failure(e)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun deleteModel(language: HandwritingLanguage): Result<Unit> = try {
        cachedDownloaded.remove(language)
        evictListeners.forEach { it(language) }
        backend.deleteModel(language)
        cachedDownloaded[language] = false
        modelStates.update { it + (language to HandwritingModelState.NotDownloaded) }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun applyResolvedState(language: HandwritingLanguage, downloaded: Boolean) {
        modelStates.update { current ->
            val currentState = current[language]
            when {
                currentState == HandwritingModelState.Downloading -> current
                downloaded -> current + (language to HandwritingModelState.Ready)
                currentState == HandwritingModelState.DownloadFailed -> current
                else -> current + (language to HandwritingModelState.NotDownloaded)
            }
        }
    }

    private fun revertChecking(language: HandwritingLanguage) {
        modelStates.update { current ->
            if (current[language] == HandwritingModelState.Checking) {
                current + (language to HandwritingModelState.NotDownloaded)
            } else {
                current
            }
        }
    }
}
