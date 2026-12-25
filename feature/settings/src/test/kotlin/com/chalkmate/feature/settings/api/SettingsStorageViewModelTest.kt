package com.chalkmate.feature.settings.api

import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.UpdateDefaultPageBackgroundUseCase
import com.chalkmate.core.domain.api.UpdateStylusOnlyUseCase
import com.chalkmate.core.domain.api.UpdateThemeModeUseCase
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakePreviewCacheManager
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsStorageViewModelTest {
    @Test
    fun `loads initial preview cache size and clears cache with polite status`() = runTest {
        val h = Harness(testScheduler, initialCacheBytes = 131_072L)
        val vm = h.createViewModel()
        advanceUntilIdle()

        assertEquals(131_072L, vm.uiState.value.previewCacheBytes)
        assertEquals(1, h.cacheManager.getCacheSizeCallCount)
        assertFalse(vm.uiState.value.isClearingPreviewCache)
        assertNull(vm.uiState.value.previewCacheStatus)

        vm.onClearPreviewCache()
        advanceUntilIdle()

        assertEquals(0L, vm.uiState.value.previewCacheBytes)
        assertEquals(1, h.cacheManager.clearCacheCallCount)
        assertFalse(vm.uiState.value.isClearingPreviewCache)
        assertEquals(PreviewCacheStatus.CLEARED, vm.uiState.value.previewCacheStatus)

        vm.onCacheFeedbackShown()
        assertNull(vm.uiState.value.previewCacheStatus)
    }

    @Test
    fun `sets FAILED status when clearCache throws without altering settings`() = runTest {
        val h = Harness(testScheduler, initialCacheBytes = 4_096L)
        val vm = h.createViewModel()
        advanceUntilIdle()

        h.cacheManager.failNextWith(IOException("disk busy"))
        vm.onClearPreviewCache()
        advanceUntilIdle()

        assertEquals(4_096L, vm.uiState.value.previewCacheBytes)
        assertFalse(vm.uiState.value.isClearingPreviewCache)
        assertEquals(PreviewCacheStatus.FAILED, vm.uiState.value.previewCacheStatus)
        assertEquals(0, h.repository.updateCount)
    }

    @Test
    fun `falls back to 0 bytes when initial size read fails`() = runTest {
        val h = Harness(testScheduler, initialCacheBytes = 4_096L)
        h.cacheManager.failNextWith(IOException("permission denied"))
        val vm = h.createViewModel()
        advanceUntilIdle()

        assertEquals(0L, vm.uiState.value.previewCacheBytes)
        assertNull(vm.uiState.value.previewCacheStatus)
    }

    private class Harness(scheduler: TestCoroutineScheduler, initialCacheBytes: Long) {
        val repository = FakeSessionSettingsRepository(SessionSettings())
        val cacheManager = FakePreviewCacheManager(initialBytes = initialCacheBytes)
        val dispatchers = FakeDispatcherProvider(scheduler)

        fun createViewModel(): SettingsViewModel = SettingsViewModel(
            sessionSettingsRepository = repository,
            updateThemeMode = UpdateThemeModeUseCase(repository),
            updateDefaultPageBackground = UpdateDefaultPageBackgroundUseCase(repository),
            updateStylusOnly = UpdateStylusOnlyUseCase(repository),
            dispatchers = dispatchers,
            previewCacheManager = cacheManager,
        )
    }
}
