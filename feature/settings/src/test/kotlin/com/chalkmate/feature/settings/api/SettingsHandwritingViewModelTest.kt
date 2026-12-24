package com.chalkmate.feature.settings.api

import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelState
import com.chalkmate.core.domain.api.UpdateDefaultPageBackgroundUseCase
import com.chalkmate.core.domain.api.UpdateHandwritingLanguageUseCase
import com.chalkmate.core.domain.api.UpdateStylusOnlyUseCase
import com.chalkmate.core.domain.api.UpdateThemeModeUseCase
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeHandwritingModelManager
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsHandwritingViewModelTest {
    @Test
    fun `language selection persists without auto-downloading model`() = runTest {
        val repo = FakeSessionSettingsRepository()
        val manager = FakeHandwritingModelManager()
        val vm = SettingsViewModel(
            sessionSettingsRepository = repo,
            updateThemeMode = UpdateThemeModeUseCase(repo),
            updateDefaultPageBackground = UpdateDefaultPageBackgroundUseCase(repo),
            updateStylusOnly = UpdateStylusOnlyUseCase(repo),
            dispatchers = FakeDispatcherProvider(testScheduler),
            updateHandwritingLanguage = UpdateHandwritingLanguageUseCase(repo),
            handwritingModelManager = manager,
        )
        advanceUntilIdle()
        assertEquals(HandwritingLanguage.ENGLISH, vm.uiState.value.handwritingLanguage)
        assertTrue(manager.downloadCalls.isEmpty())

        vm.onHandwritingLanguageSelected(HandwritingLanguage.HINDI)
        advanceUntilIdle()
        assertEquals(HandwritingLanguage.HINDI, vm.uiState.value.handwritingLanguage)
        assertEquals(HandwritingLanguage.HINDI, repo.getSettings().handwritingLanguage)
        assertTrue(manager.downloadCalls.isEmpty())
    }

    @Test
    fun `explicit download, failure, retry, and delete update model states`() = runTest {
        val repo = FakeSessionSettingsRepository()
        val manager = FakeHandwritingModelManager()
        val vm = SettingsViewModel(
            sessionSettingsRepository = repo,
            updateThemeMode = UpdateThemeModeUseCase(repo),
            updateDefaultPageBackground = UpdateDefaultPageBackgroundUseCase(repo),
            updateStylusOnly = UpdateStylusOnlyUseCase(repo),
            dispatchers = FakeDispatcherProvider(testScheduler),
            updateHandwritingLanguage = UpdateHandwritingLanguageUseCase(repo),
            handwritingModelManager = manager,
        )
        advanceUntilIdle()

        manager.nextDownloadResult = Result.failure(IllegalStateException("offline"))
        vm.onDownloadModel(HandwritingLanguage.HINDI)
        advanceUntilIdle()
        assertEquals(
            HandwritingModelState.DownloadFailed,
            vm.uiState.value.handwritingModels[HandwritingLanguage.HINDI],
        )

        manager.nextDownloadResult = Result.success(Unit)
        vm.onDownloadModel(HandwritingLanguage.HINDI)
        advanceUntilIdle()
        assertEquals(HandwritingModelState.Ready, vm.uiState.value.handwritingModels[HandwritingLanguage.HINDI])

        vm.onDeleteModel(HandwritingLanguage.HINDI)
        advanceUntilIdle()
        assertEquals(HandwritingModelState.NotDownloaded, vm.uiState.value.handwritingModels[HandwritingLanguage.HINDI])
        assertEquals(listOf(HandwritingLanguage.HINDI, HandwritingLanguage.HINDI), manager.downloadCalls)
        assertEquals(listOf(HandwritingLanguage.HINDI), manager.deleteCalls)
    }
}
