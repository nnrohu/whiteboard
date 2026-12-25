package com.chalkmate.core.recognition.internal

import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MlKitHandwritingModelManagerTest {
    @Test
    fun `caches isModelDownloaded until downloadModel or deleteModel invalidates it`() = runTest {
        val backend = FakeModelPackBackend()
        val manager = MlKitHandwritingModelManager(backend)

        assertFalse(manager.isModelDownloaded(HandwritingLanguage.ENGLISH))
        assertFalse(manager.isModelDownloaded(HandwritingLanguage.ENGLISH))
        assertEquals(1, backend.checkCalls[HandwritingLanguage.ENGLISH])

        assertTrue(manager.downloadModel(HandwritingLanguage.ENGLISH).isSuccess)
        assertTrue(manager.isModelDownloaded(HandwritingLanguage.ENGLISH))
        assertEquals(1, backend.checkCalls[HandwritingLanguage.ENGLISH])
        assertEquals(listOf(HandwritingLanguage.ENGLISH), backend.downloadCalls)

        assertTrue(manager.deleteModel(HandwritingLanguage.ENGLISH).isSuccess)
        assertFalse(manager.isModelDownloaded(HandwritingLanguage.ENGLISH))
        assertEquals(1, backend.checkCalls[HandwritingLanguage.ENGLISH])
        assertEquals(listOf(HandwritingLanguage.ENGLISH), backend.deleteCalls)
    }

    @Test
    fun `emits Checking while lookup is in flight and reverts cleanly on error`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val backend = FakeModelPackBackend(gate = gate)
        val manager = MlKitHandwritingModelManager(backend)

        val emissions = mutableListOf<Map<HandwritingLanguage, HandwritingModelState>>()
        val job = launch {
            manager.observeModelStates().collect { emissions += it }
        }
        testScheduler.runCurrent()
        assertTrue(
            emissions.any { it[HandwritingLanguage.ENGLISH] == HandwritingModelState.Checking },
            "Expected Checking emission while MDD lookup is blocked, saw $emissions",
        )
        gate.complete(Unit)
        testScheduler.runCurrent()
        assertEquals(HandwritingModelState.NotDownloaded, emissions.last()[HandwritingLanguage.ENGLISH])
        assertEquals(HandwritingModelState.NotDownloaded, emissions.last()[HandwritingLanguage.HINDI])
        assertTrue(backend.downloadCalls.isEmpty())
        job.cancel()

        val errorBackend = FakeModelPackBackend(failCheck = IOException("offline"))
        val failingManager = MlKitHandwritingModelManager(errorBackend)
        var failed = false
        try {
            failingManager.isModelDownloaded(HandwritingLanguage.HINDI)
        } catch (_: IOException) {
            failed = true
        }
        assertTrue(failed)
        assertEquals(
            HandwritingModelState.NotDownloaded,
            failingManager.observeModelStates().first()[HandwritingLanguage.HINDI],
        )
    }

    private class FakeModelPackBackend(
        private val gate: CompletableDeferred<Unit>? = null,
        private val failCheck: Throwable? = null,
    ) : ModelPackBackend {
        val downloaded = mutableSetOf<HandwritingLanguage>()
        val checkCalls = mutableMapOf<HandwritingLanguage, Int>()
        val downloadCalls = mutableListOf<HandwritingLanguage>()
        val deleteCalls = mutableListOf<HandwritingLanguage>()

        override suspend fun isModelDownloaded(language: HandwritingLanguage): Boolean {
            checkCalls[language] = (checkCalls[language] ?: 0) + 1
            gate?.await()
            failCheck?.let { throw it }
            return language in downloaded
        }

        override suspend fun downloadModel(language: HandwritingLanguage) {
            downloadCalls += language
            downloaded += language
        }

        override suspend fun deleteModel(language: HandwritingLanguage) {
            deleteCalls += language
            downloaded -= language
        }
    }
}
