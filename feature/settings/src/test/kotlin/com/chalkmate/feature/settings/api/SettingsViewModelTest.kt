package com.chalkmate.feature.settings.api

import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.domain.api.UpdateDefaultPageBackgroundUseCase
import com.chalkmate.core.domain.api.UpdateStylusOnlyUseCase
import com.chalkmate.core.domain.api.UpdateThemeModeUseCase
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @Test
    fun `loads initial persisted settings into ui state`() = runTest {
        val initial = SessionSettings(
            themeMode = ThemeMode.DARK,
            defaultPageBackground = PageBackground.GRID,
            stylusOnly = true,
        )
        val harness = Harness(testScheduler, initial)
        val viewModel = harness.createViewModel()

        assertFalse(viewModel.uiState.value.isLoaded)

        advanceUntilIdle()

        assertEquals(
            SettingsUiState(
                isLoaded = true,
                themeMode = ThemeMode.DARK,
                defaultPageBackground = PageBackground.GRID,
                stylusOnly = true,
            ),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `updates theme mode and skips redundant write`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        viewModel.onThemeModeSelected(ThemeMode.SYSTEM)
        advanceUntilIdle()
        assertEquals(0, harness.repository.updateCount)

        viewModel.onThemeModeSelected(ThemeMode.DARK)
        advanceUntilIdle()
        assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
        assertEquals(ThemeMode.DARK, harness.repository.getSettings().themeMode)
        assertEquals(1, harness.repository.updateCount)

        viewModel.onThemeModeSelected(ThemeMode.LIGHT)
        advanceUntilIdle()
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
        assertEquals(ThemeMode.LIGHT, harness.repository.getSettings().themeMode)
        assertEquals(2, harness.repository.updateCount)
    }

    @Test
    fun `updates default page background and skips redundant write`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        viewModel.onDefaultBackgroundSelected(PageBackground.PLAIN)
        advanceUntilIdle()
        assertEquals(0, harness.repository.updateCount)

        listOf(
            PageBackground.RULED,
            PageBackground.GRID,
            PageBackground.DOTS,
            PageBackground.PLAIN,
        ).forEachIndexed { index, background ->
            viewModel.onDefaultBackgroundSelected(background)
            advanceUntilIdle()
            assertEquals(background, viewModel.uiState.value.defaultPageBackground)
            assertEquals(background, harness.repository.getSettings().defaultPageBackground)
            assertEquals(index + 1, harness.repository.updateCount)
        }
    }

    @Test
    fun `updates stylus only and reacts to external repository changes`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        viewModel.onStylusOnlyChanged(false)
        advanceUntilIdle()
        assertEquals(0, harness.repository.updateCount)

        viewModel.onStylusOnlyChanged(true)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.stylusOnly)
        assertTrue(harness.repository.getSettings().stylusOnly)
        assertEquals(1, harness.repository.updateCount)

        harness.repository.updateSettings { it.withStylusOnly(false) }
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.stylusOnly)
    }

    private class Harness(scheduler: TestCoroutineScheduler, initialSettings: SessionSettings = SessionSettings()) {
        val repository = FakeSessionSettingsRepository(initialSettings)
        val dispatchers = FakeDispatcherProvider(scheduler)

        fun createViewModel(): SettingsViewModel = SettingsViewModel(
            sessionSettingsRepository = repository,
            updateThemeMode = UpdateThemeModeUseCase(repository),
            updateDefaultPageBackground = UpdateDefaultPageBackgroundUseCase(repository),
            updateStylusOnly = UpdateStylusOnlyUseCase(repository),
            dispatchers = dispatchers,
        )
    }
}
