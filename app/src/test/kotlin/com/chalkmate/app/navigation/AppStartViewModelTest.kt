package com.chalkmate.app.navigation

import com.chalkmate.core.domain.api.CreateBoardUseCase
import com.chalkmate.core.domain.api.ResolveStartDestinationUseCase
import com.chalkmate.core.domain.api.StartDestination
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class AppStartViewModelTest {
    @Test
    fun `first start persists created board and page before publishing start destination`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val repository = FakeBoardRepository()
            val settings = FakeSessionSettingsRepository()
            val ids = FakeIdGenerator()
            val createBoard = CreateBoardUseCase(repository, FakeBoardTitleFormatter(), ids, FakeClock())
            val resolveStart = ResolveStartDestinationUseCase(repository, settings, createBoard)

            val viewModel = AppStartViewModel(resolveStart, settings)
            advanceUntilIdle()

            val destination = assertIs<StartDestination.Board>(viewModel.startDestination.value)
            val persisted = settings.getSettings()
            assertEquals(destination.boardId, persisted.lastBoardId)
            assertEquals(destination.pageId, persisted.lastPageFor(destination.boardId))
            assertFalse(persisted.startOnHome)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
