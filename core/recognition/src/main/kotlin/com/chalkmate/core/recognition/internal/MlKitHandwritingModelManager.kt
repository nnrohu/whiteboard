package com.chalkmate.core.recognition.internal

import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelManager
import com.chalkmate.core.domain.api.HandwritingModelState
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages on-device ML Kit Digital Ink language packs with zero automatic downloads (`HR1`,
 * `ADR 0015`). Models download or delete strictly when requested by the teacher in Settings.
 */
@Singleton
internal class MlKitHandwritingModelManager @Inject constructor() : HandwritingModelManager {
    private val remoteModelManager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }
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
    override fun observeModelStates(): Flow<Map<HandwritingLanguage, HandwritingModelState>> =
        modelStates.asStateFlow().onStart {
            HandwritingLanguage.entries.forEach { language ->
                if (modelStates.value[language] != HandwritingModelState.Downloading) {
                    try {
                        isModelDownloaded(language)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Keep last known state when ML Kit status lookup fails offline.
                    }
                }
            }
        }

    override suspend fun isModelDownloaded(language: HandwritingLanguage): Boolean {
        val model = MlKitStrokeMapper.buildModel(language)
        val downloaded = remoteModelManager.isModelDownloaded(model).awaitTask()
        modelStates.update { current ->
            val currentState = current[language]
            when {
                currentState == HandwritingModelState.Downloading -> current
                downloaded -> current + (language to HandwritingModelState.Ready)
                currentState == HandwritingModelState.DownloadFailed -> current
                else -> current + (language to HandwritingModelState.NotDownloaded)
            }
        }
        return downloaded
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun downloadModel(language: HandwritingLanguage): Result<Unit> {
        modelStates.update { it + (language to HandwritingModelState.Downloading) }
        return try {
            val model = MlKitStrokeMapper.buildModel(language)
            remoteModelManager.download(model, DownloadConditions.Builder().build()).awaitTask()
            modelStates.update { it + (language to HandwritingModelState.Ready) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            modelStates.update { it + (language to HandwritingModelState.NotDownloaded) }
            throw e
        } catch (e: Exception) {
            modelStates.update { it + (language to HandwritingModelState.DownloadFailed) }
            Result.failure(e)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun deleteModel(language: HandwritingLanguage): Result<Unit> = try {
        val model = MlKitStrokeMapper.buildModel(language)
        evictListeners.forEach { it(language) }
        remoteModelManager.deleteDownloadedModel(model).awaitTask()
        modelStates.update { it + (language to HandwritingModelState.NotDownloaded) }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
