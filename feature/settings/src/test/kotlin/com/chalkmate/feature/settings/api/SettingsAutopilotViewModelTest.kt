package com.chalkmate.feature.settings.api

import com.chalkmate.core.domain.api.UpdateDefaultPageBackgroundUseCase
import com.chalkmate.core.domain.api.UpdateStylusOnlyUseCase
import com.chalkmate.core.domain.api.UpdateThemeModeUseCase
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeGatewayEndpointRepository
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsAutopilotViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `validates, saves, and clears optional gateway URL through repository`() = runTest(testDispatcher) {
        val settingsRepo = FakeSessionSettingsRepository()
        val gatewayRepo = FakeGatewayEndpointRepository()
        val vm = SettingsViewModel(
            sessionSettingsRepository = settingsRepo,
            updateThemeMode = UpdateThemeModeUseCase(settingsRepo),
            updateDefaultPageBackground = UpdateDefaultPageBackgroundUseCase(settingsRepo),
            updateStylusOnly = UpdateStylusOnlyUseCase(settingsRepo),
            dispatchers = FakeDispatcherProvider(testDispatcher),
            gatewayEndpointRepository = gatewayRepo,
        )
        advanceUntilIdle()
        assertNull(vm.uiState.value.gatewayBaseUrl)

        vm.onGatewayUrlInputChanged("http://insecure.example.com")
        vm.onSaveGatewayUrl()
        advanceUntilIdle()
        assertEquals(GatewaySaveStatus.ERROR, vm.uiState.value.gatewaySaveStatus)
        assertNotNull(vm.uiState.value.gatewayErrorMessage)
        assertNull(gatewayRepo.getBaseUrl())

        vm.onGatewayUrlInputChanged("https://gateway.example.com/")
        vm.onSaveGatewayUrl()
        advanceUntilIdle()
        assertEquals(GatewaySaveStatus.SAVED, vm.uiState.value.gatewaySaveStatus)
        assertEquals("https://gateway.example.com", vm.uiState.value.gatewayBaseUrl)
        assertEquals("https://gateway.example.com", vm.uiState.value.gatewayUrlInput)
        assertEquals(1, gatewayRepo.clearTokenCallCount)

        vm.onClearGatewayUrl()
        advanceUntilIdle()
        assertEquals(GatewaySaveStatus.CLEARED, vm.uiState.value.gatewaySaveStatus)
        assertNull(vm.uiState.value.gatewayBaseUrl)
        assertEquals("", vm.uiState.value.gatewayUrlInput)
        assertEquals(2, gatewayRepo.clearTokenCallCount)
    }
}
