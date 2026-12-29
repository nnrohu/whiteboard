package com.chalkmate.app.navigation

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.pm.PackageInfoCompat
import androidx.hilt.lifecycle.viewmodel.HiltViewModelFactory
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.chalkmate.app.AppInkImageProvider
import com.chalkmate.app.BoardInkPageSlot
import com.chalkmate.app.PresentInkSurface
import com.chalkmate.app.normalizePickedImage
import com.chalkmate.app.pdf.launchBackupShareChooser
import com.chalkmate.app.pdf.launchImageShareChooser
import com.chalkmate.app.pdf.launchPdfShareChooser
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.MIME_TYPE_CHALKMATE_BACKUP
import com.chalkmate.core.domain.api.ResolveStartDestinationUseCase
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.StartDestination
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.autopilot.api.AutopilotRoute
import com.chalkmate.feature.board.api.BoardRoute
import com.chalkmate.feature.board.api.BoardViewModel
import com.chalkmate.feature.home.api.HomeRoute
import com.chalkmate.feature.home.api.HomeViewModel
import com.chalkmate.feature.present.api.PRESENT_BOARD_ID_ARG
import com.chalkmate.feature.present.api.PRESENT_INITIAL_PAGE_ID_ARG
import com.chalkmate.feature.present.api.PresentRoute
import com.chalkmate.feature.present.api.PresentViewModel
import com.chalkmate.feature.settings.api.SettingsRoute
import com.chalkmate.feature.share.api.SHARE_BOARD_ID_ARG
import com.chalkmate.feature.share.api.SHARE_PAGE_ID_ARG
import com.chalkmate.feature.share.api.ShareRoute
import com.chalkmate.feature.share.api.ShareViewModel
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

    @Serializable
    data object Settings : ChalkmateRoute

    @Serializable
    data class Present(val boardId: String, val initialPageId: String? = null) : ChalkmateRoute

    @Serializable
    data class Share(val boardId: String, val initialPageId: String? = null) : ChalkmateRoute

    @Serializable
    data class Autopilot(val boardId: String, val pageId: String, val initialPrompt: String? = null) : ChalkmateRoute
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
    imageProvider: AppInkImageProvider,
    dispatchers: DispatcherProvider,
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
    val navigateBack: () -> Unit = {
        if (backStack.size > 1) {
            val popped = backStack.removeLastOrNull()
            if (popped is ChalkmateRoute.Board) startViewModel.markOnHome()
        }
    }

    NavDisplay(
        backStack = backStack,
        modifier = modifier.fillMaxSize(),
        onBack = navigateBack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = { key ->
            resolveChalkmateNavEntry(
                key = key,
                idGenerator = idGenerator,
                imageProvider = imageProvider,
                dispatchers = dispatchers,
                homeListState = homeListState,
                homeGridState = homeGridState,
                onOpenBoard = { boardId, pageId ->
                    startViewModel.openBoard(boardId, pageId) {
                        backStack.add(ChalkmateRoute.Board(boardId.value, pageId?.value))
                    }
                },
                onAllBoardsClick = navigateHome,
                onOpenSettings = { backStack.add(ChalkmateRoute.Settings) },
                onOpenPresent = { b, p -> backStack.add(ChalkmateRoute.Present(b, p)) },
                onOpenShare = { b, p -> backStack.add(ChalkmateRoute.Share(b, p)) },
                onOpenAutopilot = { b, p, prompt -> backStack.add(ChalkmateRoute.Autopilot(b, p, prompt)) },
                onBack = navigateBack,
                onAutopilotAppliedPage = { b, p ->
                    handleAutopilotAppliedPage(startViewModel, backStack, b, p, navigateBack)
                },
            )
        },
    )
}

private fun handleAutopilotAppliedPage(
    startViewModel: AppStartViewModel,
    backStack: NavBackStack<ChalkmateRoute>,
    boardId: BoardId,
    createdPageId: PageId?,
    navigateBack: () -> Unit,
) {
    if (createdPageId == null) {
        navigateBack()
        return
    }
    startViewModel.openBoard(boardId, createdPageId) {
        if (backStack.lastOrNull() is ChalkmateRoute.Autopilot) {
            backStack.removeLastOrNull()
        }
        val previous = backStack.lastOrNull()
        if (previous is ChalkmateRoute.Board && previous.boardId == boardId.value) {
            backStack.removeLastOrNull()
        }
        backStack.add(ChalkmateRoute.Board(boardId.value, createdPageId.value))
    }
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
    imageProvider: AppInkImageProvider,
    dispatchers: DispatcherProvider,
    homeListState: androidx.compose.foundation.lazy.LazyListState,
    homeGridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    onOpenBoard: (BoardId, PageId?) -> Unit,
    onAllBoardsClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPresent: (String, String?) -> Unit,
    onOpenShare: (String, String?) -> Unit,
    onOpenAutopilot: (String, String, String?) -> Unit,
    onBack: () -> Unit,
    onAutopilotAppliedPage: (BoardId, PageId?) -> Unit,
): NavEntry<ChalkmateRoute> = when (key) {
    is ChalkmateRoute.Home -> homeNavEntry(
        key = key,
        homeListState = homeListState,
        homeGridState = homeGridState,
        onOpenBoard = onOpenBoard,
        onOpenSettings = onOpenSettings,
        onOpenPresent = onOpenPresent,
        onOpenShare = onOpenShare,
    )

    is ChalkmateRoute.Board -> boardNavEntry(
        key = key,
        idGenerator = idGenerator,
        imageProvider = imageProvider,
        dispatchers = dispatchers,
        onAllBoardsClick = onAllBoardsClick,
        onOpenPresent = onOpenPresent,
        onOpenShare = onOpenShare,
        onOpenAutopilot = onOpenAutopilot,
        onOpenSettings = onOpenSettings,
    )

    is ChalkmateRoute.Present -> presentNavEntry(key = key, imageProvider = imageProvider, onBack = onBack)

    is ChalkmateRoute.Settings -> NavEntry(key) {
        val context = LocalContext.current
        val appVersionLabel = remember(context) { readAppVersionLabel(context) }
        SettingsRoute(
            onBackClick = onBack,
            appVersionLabel = appVersionLabel,
        )
    }

    is ChalkmateRoute.Share -> shareNavEntry(key = key, onBack = onBack)

    is ChalkmateRoute.Autopilot -> NavEntry(key) {
        AutopilotRoute(
            boardId = BoardId(key.boardId),
            pageId = PageId(key.pageId),
            initialPrompt = key.initialPrompt,
            onBackClick = onBack,
            onDraftApplied = onBack,
            onDraftAppliedPage = { createdPageId ->
                onAutopilotAppliedPage(BoardId(key.boardId), createdPageId)
            },
            onOpenSettingsClick = onOpenSettings,
        )
    }
}

private val BACKUP_OPEN_DOCUMENT_MIME_TYPES: Array<String> =
    arrayOf(MIME_TYPE_CHALKMATE_BACKUP, "application/octet-stream")
private val PDF_OPEN_DOCUMENT_MIME_TYPES: Array<String> = arrayOf("application/pdf")

@Suppress("LongParameterList")
private fun homeNavEntry(
    key: ChalkmateRoute.Home,
    homeListState: androidx.compose.foundation.lazy.LazyListState,
    homeGridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    onOpenBoard: (BoardId, PageId?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPresent: (String, String?) -> Unit,
    onOpenShare: (String, String?) -> Unit,
): NavEntry<ChalkmateRoute> = NavEntry(key) {
    val homeViewModel: HomeViewModel = hiltViewModel()
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { pickedUri ->
        if (pickedUri != null) {
            homeViewModel.onBackupUriPicked(pickedUri.toString())
        }
    }
    ReportDrawnWhen { homeState.isLoaded }
    HomeRoute(
        viewModel = homeViewModel,
        listState = homeListState,
        gridState = homeGridState,
        onOpenBoard = onOpenBoard,
        onSettingsClick = onOpenSettings,
        onShareBoardClick = { boardId -> onOpenShare(boardId.value, null) },
        onPresentBoardClick = { boardId -> onOpenPresent(boardId.value, null) },
        onImportBackupClick = { openBackupLauncher.launch(BACKUP_OPEN_DOCUMENT_MIME_TYPES) },
    )
}

@Suppress("LongParameterList")
private fun boardNavEntry(
    key: ChalkmateRoute.Board,
    idGenerator: IdGenerator,
    imageProvider: AppInkImageProvider,
    dispatchers: DispatcherProvider,
    onAllBoardsClick: () -> Unit,
    onOpenPresent: (String, String?) -> Unit,
    onOpenShare: (String, String?) -> Unit,
    onOpenAutopilot: (String, String, String?) -> Unit,
    onOpenSettings: () -> Unit,
): NavEntry<ChalkmateRoute> = NavEntry(key) {
    val boardViewModel: BoardViewModel = hiltViewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { pickedUri ->
        if (pickedUri != null) {
            scope.launch {
                normalizePickedImage(context, pickedUri, dispatchers.io).onSuccess { normalized ->
                    boardViewModel.onImagePicked(normalized.pngBytes, normalized.widthPx, normalized.heightPx)
                }
            }
        }
    }
    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { pickedUri ->
        if (pickedUri != null) {
            boardViewModel.onPdfPicked(pickedUri.toString())
        }
    }
    BoardRoute(
        viewModel = boardViewModel,
        onAllBoardsClick = onAllBoardsClick,
        onAutopilotClick = {
            val state = boardViewModel.uiState.value
            val targetPageId = state.activePageId?.value ?: return@BoardRoute
            onOpenAutopilot(state.boardId?.value ?: key.boardId, targetPageId, null)
        },
        onAskAutopilotClick = { prompt ->
            val state = boardViewModel.uiState.value
            val targetPageId = state.activePageId?.value ?: return@BoardRoute
            onOpenAutopilot(state.boardId?.value ?: key.boardId, targetPageId, prompt)
        },
        onPresentClick = {
            val state = boardViewModel.uiState.value
            onOpenPresent(state.boardId?.value ?: key.boardId, state.activePageId?.value)
        },
        onShareClick = {
            val state = boardViewModel.uiState.value
            onOpenShare(state.boardId?.value ?: key.boardId, state.activePageId?.value)
        },
        onSettingsClick = onOpenSettings,
        onInsertImageClick = {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onImportPdfClick = { openPdfLauncher.launch(PDF_OPEN_DOCUMENT_MIME_TYPES) },
    ) { slotState ->
        BoardInkPageSlot(
            slotState = slotState,
            idGenerator = idGenerator,
            imageProvider = imageProvider,
        )
    }
}

private fun presentNavEntry(
    key: ChalkmateRoute.Present,
    imageProvider: AppInkImageProvider?,
    onBack: () -> Unit,
): NavEntry<ChalkmateRoute> = NavEntry(key) {
    val presentViewModel: PresentViewModel = hiltViewModelWithArgs {
        putString(PRESENT_BOARD_ID_ARG, key.boardId)
        key.initialPageId?.let { putString(PRESENT_INITIAL_PAGE_ID_ARG, it) }
    }
    PresentRoute(
        onExitClick = onBack,
        pageSurface = { slotState, slotModifier ->
            PresentInkSurface(slot = slotState, modifier = slotModifier, imageProvider = imageProvider)
        },
        viewModel = presentViewModel,
    )
}

private fun shareNavEntry(key: ChalkmateRoute.Share, onBack: () -> Unit): NavEntry<ChalkmateRoute> = NavEntry(key) {
    val context = LocalContext.current
    val shareViewModel: ShareViewModel = hiltViewModelWithArgs {
        putString(SHARE_BOARD_ID_ARG, key.boardId)
        key.initialPageId?.let { putString(SHARE_PAGE_ID_ARG, it) }
    }
    ShareRoute(
        onBackClick = onBack,
        onSharePdf = { exported -> launchPdfShareChooser(context, exported) },
        onShareImage = { exported -> launchImageShareChooser(context, exported) },
        onShareBackup = { exported -> launchBackupShareChooser(context, exported) },
        viewModel = shareViewModel,
    )
}

private fun readAppVersionLabel(context: Context): String = try {
    val pm = context.packageManager
    val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
    } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(context.packageName, 0)
    }
    val versionName = packageInfo.versionName?.takeIf(String::isNotBlank) ?: return ""
    "$versionName (${PackageInfoCompat.getLongVersionCode(packageInfo)})"
} catch (_: PackageManager.NameNotFoundException) {
    ""
}

@Composable
private inline fun <reified VM : ViewModel> hiltViewModelWithArgs(crossinline configureArgs: Bundle.() -> Unit): VM {
    val context = LocalContext.current
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val defaultOwner = checkNotNull(owner as? HasDefaultViewModelProviderFactory) {
        "${VM::class.java.simpleName} route requires a ViewModelStoreOwner with a default factory"
    }
    val extras = MutableCreationExtras(defaultOwner.defaultViewModelCreationExtras).apply {
        val existingArgs = get(DEFAULT_ARGS_KEY)
        set(
            DEFAULT_ARGS_KEY,
            Bundle().apply {
                existingArgs?.let(::putAll)
                configureArgs()
            },
        )
    }
    val factory = HiltViewModelFactory(context, defaultOwner.defaultViewModelProviderFactory)
    return viewModel(
        viewModelStoreOwner = owner,
        factory = factory,
        extras = extras,
    )
}
