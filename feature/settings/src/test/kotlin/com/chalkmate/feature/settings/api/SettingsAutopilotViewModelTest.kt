package com.chalkmate.feature.settings.api

import com.chalkmate.core.domain.api.GatewayHealthResult
import com.chalkmate.core.domain.api.UpdateDefaultPageBackgroundUseCase
import com.chalkmate.core.domain.api.UpdateStylusOnlyUseCase
import com.chalkmate.core.domain.api.UpdateThemeModeUseCase
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeGatewayEndpointRepository
import com.chalkmate.core.testing.api.FakeGatewayHealthChecker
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
import kotlin.test.assertFalse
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

    @Test
    fun `tests gateway health and clears result on input edit, save, or clear`() = runTest(testDispatcher) {
        val settingsRepo = FakeSessionSettingsRepository()
        val gatewayRepo = FakeGatewayEndpointRepository()
        val healthChecker = FakeGatewayHealthChecker()
        val vm = SettingsViewModel(
            sessionSettingsRepository = settingsRepo,
            updateThemeMode = UpdateThemeModeUseCase(settingsRepo),
            updateDefaultPageBackground = UpdateDefaultPageBackgroundUseCase(settingsRepo),
            updateStylusOnly = UpdateStylusOnlyUseCase(settingsRepo),
            dispatchers = FakeDispatcherProvider(testDispatcher),
            gatewayEndpointRepository = gatewayRepo,
            gatewayHealthChecker = healthChecker,
        )
        advanceUntilIdle()

        vm.onTestGatewayConnection()
        advanceUntilIdle()
        assertEquals(emptyList(), healthChecker.checkedUrls)

        vm.onGatewayUrlInputChanged("  https://gateway.example.com  ")
        vm.onTestGatewayConnection()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isCheckingGatewayHealth)
        assertEquals(listOf("https://gateway.example.com"), healthChecker.checkedUrls)
        assertEquals("gemini", vm.uiState.value.gatewayHealthProvider)
        assertEquals("1.1", vm.uiState.value.gatewayHealthSchemaVersion)
        assertNull(vm.uiState.value.gatewayHealthErrorMessage)

        vm.onGatewayUrlInputChanged("https://other.example.com")
        assertNull(vm.uiState.value.gatewayHealthProvider)
        assertNull(vm.uiState.value.gatewayHealthSchemaVersion)

        healthChecker.nextResult = GatewayHealthResult.Error("Gateway returned HTTP 503")
        vm.onTestGatewayConnection()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isCheckingGatewayHealth)
        assertNull(vm.uiState.value.gatewayHealthProvider)
        assertEquals("Gateway returned HTTP 503", vm.uiState.value.gatewayHealthErrorMessage)

        vm.onSaveGatewayUrl()
        advanceUntilIdle()
        assertNull(vm.uiState.value.gatewayHealthErrorMessage)

        healthChecker.nextResult = GatewayHealthResult.Ok(provider = "mock", schemaVersion = "1.1")
        vm.onTestGatewayConnection()
        advanceUntilIdle()
        assertEquals("mock", vm.uiState.value.gatewayHealthProvider)

        vm.onClearGatewayUrl()
        advanceUntilIdle()
        assertNull(vm.uiState.value.gatewayHealthProvider)
        assertNull(vm.uiState.value.gatewayHealthSchemaVersion)
        assertNull(vm.uiState.value.gatewayHealthErrorMessage)
    }
}
