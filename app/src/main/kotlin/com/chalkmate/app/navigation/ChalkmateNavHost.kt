package com.chalkmate.app.navigation

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.chalkmate.app.BoardInkPageSlot
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.ResolveStartDestinationUseCase
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.StartDestination
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.board.api.BoardRoute
import com.chalkmate.feature.home.api.HomeRoute
import com.chalkmate.feature.home.api.HomeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import javax.inject.Inject

/** Saveable Navigation 3 route keys for `app` (`N1`–`N5`, `S3-12`). */
@Serializable
sealed interface ChalkmateRoute : NavKey {
    @Serializable
    data object Home : ChalkmateRoute

    @Serializable
    data class Board(val boardId: String, val pageId: String? = null) : ChalkmateRoute
}

/**
 * Resolves the initial start destination (`N1`) and serializes session-location updates when
 * moving between home and board so reopened boards and process deaths land in the right place.
 */
@HiltViewModel
internal class AppStartViewModel @Inject constructor(
    private val resolveStartDestination: ResolveStartDestinationUseCase,
    private val sessionSettingsRepository: SessionSettingsRepository,
) : ViewModel() {
    private val settingsMutex = Mutex()
    private val _startDestination = MutableStateFlow<StartDestination?>(null)
    val startDestination: StateFlow<StartDestination?> = _startDestination.asStateFlow()

    init {
        viewModelScope.launch {
            val destination = resolveStartDestination()
            if (destination is StartDestination.Board) {
                persistBoardLocation(destination.boardId, destination.pageId)
            }
            _startDestination.value = destination
        }
    }

    fun openBoard(boardId: BoardId, pageId: PageId?, onReady: () -> Unit) {
        viewModelScope.launch {
            persistBoardLocation(boardId, pageId)
            onReady()
        }
    }

    private suspend fun persistBoardLocation(boardId: BoardId, pageId: PageId?) {
        settingsMutex.withLock {
            updateLocationSafely { current ->
                val targetPage = pageId ?: current.lastPageFor(boardId)
                if (targetPage != null) {
                    current.withLastLocation(boardId, targetPage)
                } else {
                    current.copy(lastBoardId = boardId, lastPageId = null, startOnHome = false)
                }
            }
        }
    }

    fun markOnHome() {
        viewModelScope.launch {
            settingsMutex.withLock {
                updateLocationSafely { current -> current.withStartOnHome(true) }
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun updateLocationSafely(transform: (SessionSettings) -> SessionSettings) {
        try {
            sessionSettingsRepository.updateSettings(transform)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep navigation responsive; the saved back stack still preserves the active screen.
        }
    }
}

/**
 * Top-level Navigation 3 host wiring `feature:home` and `feature:board` without linking the two
 * feature modules (`N1`–`N5`, `ADR 0007`, `S3-12`).
 */
@Composable
internal fun ChalkmateNavHost(
    idGenerator: IdGenerator,
    modifier: Modifier = Modifier,
    startViewModel: AppStartViewModel = hiltViewModel(),
) {
    val startDestination by startViewModel.startDestination.collectAsStateWithLifecycle()
    val backStack = rememberChalkmateBackStack(startDestination)
    val homeListState = rememberLazyListState()
    val homeGridState = rememberLazyGridState()

    if (backStack.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ChalkmateTheme.colors.board.surround),
        )
        return
    }

    val navigateHome: () -> Unit = {
        while (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
        startViewModel.markOnHome()
    }

    NavDisplay(
        backStack = backStack,
        modifier = modifier.fillMaxSize(),
        onBack = {
            if (backStack.size > 1) navigateHome()
        },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = { key ->
            resolveChalkmateNavEntry(
                key = key,
                idGenerator = idGenerator,
                homeListState = homeListState,
                homeGridState = homeGridState,
                onOpenBoard = { boardId, pageId ->
                    startViewModel.openBoard(boardId, pageId) {
                        backStack.add(ChalkmateRoute.Board(boardId.value, pageId?.value))
                    }
                },
                onAllBoardsClick = navigateHome,
            )
        },
    )
}

@Composable
private fun rememberChalkmateBackStack(startDestination: StartDestination?): NavBackStack<ChalkmateRoute> {
    val backStack: NavBackStack<ChalkmateRoute> = rememberSerializable(serializer = serializer()) {
        NavBackStack()
    }
    LaunchedEffect(startDestination) {
        if (backStack.isEmpty()) {
            when (startDestination) {
                is StartDestination.Home -> backStack.add(ChalkmateRoute.Home)

                is StartDestination.Board -> {
                    // Place Home underneath without composing it so cold start to Board skips Home work (`F1`).
                    backStack.add(ChalkmateRoute.Home)
                    backStack.add(ChalkmateRoute.Board(startDestination.boardId.value, startDestination.pageId?.value))
                }

                null -> Unit
            }
        }
    }
    return backStack
}

@Suppress("LongParameterList")
private fun resolveChalkmateNavEntry(
    key: ChalkmateRoute,
    idGenerator: IdGenerator,
    homeListState: androidx.compose.foundation.lazy.LazyListState,
    homeGridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    onOpenBoard: (BoardId, PageId?) -> Unit,
    onAllBoardsClick: () -> Unit,
): NavEntry<ChalkmateRoute> = when (key) {
    is ChalkmateRoute.Home -> NavEntry(key) {
        val homeViewModel: HomeViewModel = hiltViewModel()
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        ReportDrawnWhen { homeState.isLoaded }
        HomeRoute(
            viewModel = homeViewModel,
            listState = homeListState,
            gridState = homeGridState,
            onOpenBoard = onOpenBoard,
        )
    }

    is ChalkmateRoute.Board -> NavEntry(key) {
        BoardRoute(onAllBoardsClick = onAllBoardsClick) { slotState ->
            BoardInkPageSlot(
                slotState = slotState,
                idGenerator = idGenerator,
            )
        }
    }
}
