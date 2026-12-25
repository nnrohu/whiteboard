package com.chalkmate.feature.present.api

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.present.R
import com.chalkmate.feature.present.internal.PresentErrorCard
import com.chalkmate.feature.present.internal.PresentFloatingHud
import com.chalkmate.feature.present.internal.PresentLoadingCard
import com.chalkmate.feature.present.internal.PresentPageListSheet

private const val PAGE_ASPECT_RATIO: Float = (Page.WIDTH / Page.HEIGHT).toFloat()

/**
 * Stateful navigation entry binding [PresentViewModel] into [PresentScreen] (`S6-08`, `PR1`–`PR3`).
 *
 * Keeps the screen awake via [WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON] while composed
 * (restoring the previous window flag state on dispose) and toggles system bars through
 * [WindowInsetsControllerCompat] with transient swipe reveal whenever chrome visibility flips.
 */
@Composable
fun PresentRoute(
    onExitClick: () -> Unit,
    pageSurface: @Composable (PresentPageSlotState, Modifier) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PresentViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pageThumbnails by viewModel.pageThumbnails.collectAsStateWithLifecycle()
    KeepScreenAwakeEffect()
    SystemBarsVisibilityEffect(isChromeVisible = uiState.isChromeVisible)

    PresentScreen(
        uiState = uiState,
        onPreviousPage = viewModel::onPreviousPage,
        onNextPage = viewModel::onNextPage,
        onJumpToPage = viewModel::onJumpToPage,
        onToggleChrome = viewModel::onToggleChrome,
        onToggleLaser = viewModel::onToggleLaser,
        onOpenPageList = viewModel::onOpenPageList,
        onDismissPageList = viewModel::onDismissPageList,
        onRetryClick = viewModel::onRetry,
        onExitClick = onExitClick,
        pageSurface = pageSurface,
        modifier = modifier,
        onToggleTimerPanel = viewModel::onToggleTimerPanel,
        onHideTimerPanel = viewModel::onHideTimerPanel,
        onSelectTimerMode = viewModel::onSelectTimerMode,
        onToggleTimerRunning = viewModel::onToggleTimerRunning,
        onResetTimer = viewModel::onResetTimer,
        onToggleToolsPanel = viewModel::onToggleToolsPanel,
        onHideToolsPanel = viewModel::onHideToolsPanel,
        onToggleSpotlight = viewModel::onToggleSpotlight,
        onToggleCurtain = viewModel::onToggleCurtain,
        onToggleQuickMarkup = viewModel::onToggleQuickMarkup,
        onClearQuickMarkup = viewModel::onClearQuickMarkup,
        pageThumbnails = pageThumbnails,
    )
}

/**
 * Stateless full-screen offline Present screen (`S6-08`, `PR1`–`PR4`, `X1`, Q3, Q4, Q8).
 */
@Suppress("LongParameterList")
@Composable
fun PresentScreen(
    uiState: PresentUiState,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onJumpToPage: (PageId) -> Unit,
    onToggleChrome: () -> Unit,
    onToggleLaser: () -> Unit,
    onOpenPageList: () -> Unit,
    onDismissPageList: () -> Unit,
    onRetryClick: () -> Unit,
    onExitClick: () -> Unit,
    pageSurface: @Composable (PresentPageSlotState, Modifier) -> Unit,
    modifier: Modifier = Modifier,
    onToggleTimerPanel: () -> Unit = {},
    onHideTimerPanel: () -> Unit = {},
    onSelectTimerMode: (PresentTimerMode) -> Unit = {},
    onToggleTimerRunning: () -> Unit = {},
    onResetTimer: () -> Unit = {},
    onToggleToolsPanel: () -> Unit = {},
    onHideToolsPanel: () -> Unit = {},
    onToggleSpotlight: () -> Unit = {},
    onToggleCurtain: () -> Unit = {},
    onToggleQuickMarkup: () -> Unit = {},
    onClearQuickMarkup: () -> Unit = {},
    pageThumbnails: Map<PageId, ByteArray> = emptyMap(),
) {
    val colors = ChalkmateTheme.colors
    val focusRequester = remember { FocusRequester() }
    val errorKind = uiState.errorKind
    val boardId = uiState.boardId
    val activePage = uiState.activePage
    val showCanvas = !uiState.isLoading && errorKind == null && boardId != null && activePage != null
    val keyHandlers = remember(onPreviousPage, onNextPage, onToggleLaser, onDismissPageList, onExitClick) {
        PresentKeyHandlers(onPreviousPage, onNextPage, onToggleLaser, onDismissPageList, onExitClick)
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.board.surround)
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event -> handlePresentKeyEvent(event.type, event.key, uiState, keyHandlers) }
            .pointerInput(showCanvas) {
                if (showCanvas) detectTapGestures { onToggleChrome() }
            },
    ) {
        PresentStageContent(
            uiState = uiState,
            onToggleChrome = onToggleChrome,
            onRetryClick = onRetryClick,
            onExitClick = onExitClick,
            pageSurface = pageSurface,
            modifier = Modifier.align(Alignment.Center),
        )

        PresentFloatingHud(
            uiState, onPreviousPage, onNextPage, onOpenPageList, onToggleLaser, onExitClick,
            Modifier.align(Alignment.BottomCenter), onToggleTimerPanel, onHideTimerPanel, onSelectTimerMode,
            onToggleTimerRunning, onResetTimer, onToggleToolsPanel, onHideToolsPanel, onToggleSpotlight,
            onToggleCurtain, onToggleQuickMarkup, onClearQuickMarkup,
        )
    }

    if (showCanvas && uiState.isPageListOpen) {
        PresentPageListSheet(
            pages = uiState.pages,
            currentPageId = activePage.id,
            pageThumbnails = pageThumbnails,
            onSelectPage = onJumpToPage,
            onDismiss = onDismissPageList,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PresentStageContent(
    uiState: PresentUiState,
    onToggleChrome: () -> Unit,
    onRetryClick: () -> Unit,
    onExitClick: () -> Unit,
    pageSurface: @Composable (PresentPageSlotState, Modifier) -> Unit,
    modifier: Modifier = Modifier,
    onToggleTimerPanel: () -> Unit = {},
    onHideTimerPanel: () -> Unit = {},
    onSelectTimerMode: (PresentTimerMode) -> Unit = {},
    onToggleTimerRunning: () -> Unit = {},
    onResetTimer: () -> Unit = {},
    onToggleToolsPanel: () -> Unit = {},
    onHideToolsPanel: () -> Unit = {},
    onToggleSpotlight: () -> Unit = {},
    onToggleCurtain: () -> Unit = {},
    onToggleQuickMarkup: () -> Unit = {},
    onClearQuickMarkup: () -> Unit = {},
) {
    val errorKind = uiState.errorKind
    val boardId = uiState.boardId
    val activePage = uiState.activePage
    when {
        uiState.isLoading -> PresentLoadingCard(onExitClick = onExitClick, modifier = modifier)

        errorKind != null -> PresentErrorCard(
            errorKind = errorKind,
            onRetryClick = onRetryClick,
            onExitClick = onExitClick,
            modifier = modifier,
        )

        boardId != null && activePage != null -> {
            val pageDescription = stringResource(
                R.string.present_page_area_description,
                uiState.pageNumber,
                uiState.pageCount,
            )
            val slotState = PresentPageSlotState(
                boardId = boardId,
                page = activePage,
                pageRevision = uiState.pageRevision,
                laserEnabled = uiState.isLaserEnabled,
                onCanvasTap = onToggleChrome,
                spotlightEnabled = uiState.focusTools.spotlightEnabled,
                curtainEnabled = uiState.focusTools.curtainEnabled,
                quickMarkupEnabled = uiState.focusTools.quickMarkupEnabled,
                quickMarkupClearToken = uiState.focusTools.quickMarkupClearToken,
            )
            pageSurface(
                slotState,
                modifier
                    .aspectRatio(PAGE_ASPECT_RATIO)
                    .semantics { contentDescription = pageDescription },
            )
        }
    }
}

private class PresentKeyHandlers(
    val onPreviousPage: () -> Unit,
    val onNextPage: () -> Unit,
    val onToggleLaser: () -> Unit,
    val onDismissPageList: () -> Unit,
    val onExitClick: () -> Unit,
)

private fun handlePresentKeyEvent(
    eventType: KeyEventType,
    key: Key,
    uiState: PresentUiState,
    handlers: PresentKeyHandlers,
): Boolean = when {
    eventType != KeyEventType.KeyDown -> false

    uiState.isPageListOpen -> if (key == Key.Escape) {
        handlers.onDismissPageList()
        true
    } else {
        false
    }

    else -> {
        val canNavigate = !uiState.isLoading && uiState.errorKind == null
        when (key) {
            Key.DirectionLeft, Key.PageUp -> runIfCanNavigate(canNavigate) {
                if (uiState.canGoPrevious) handlers.onPreviousPage()
            }

            Key.DirectionRight, Key.PageDown, Key.Spacebar, Key.Enter -> runIfCanNavigate(canNavigate) {
                if (uiState.canGoNext) handlers.onNextPage()
            }

            Key.L -> runIfCanNavigate(canNavigate, handlers.onToggleLaser)

            Key.Escape -> {
                handlers.onExitClick()
                true
            }

            else -> false
        }
    }
}

private inline fun runIfCanNavigate(canNavigate: Boolean, action: () -> Unit): Boolean {
    if (!canNavigate) return false
    action()
    return true
}

@Composable
private fun KeepScreenAwakeEffect() {
    val view = LocalView.current
    val window = remember(view) { view.context.findActivity()?.window }
    DisposableEffect(window) {
        if (window == null) return@DisposableEffect onDispose {}
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        val wasKeepScreenOn = (window.attributes.flags and flag) != 0
        window.addFlags(flag)
        onDispose {
            if (!wasKeepScreenOn) {
                window.clearFlags(flag)
            }
        }
    }
}

@Composable
private fun SystemBarsVisibilityEffect(isChromeVisible: Boolean) {
    val view = LocalView.current
    val window = remember(view) { view.context.findActivity()?.window }
    DisposableEffect(window) {
        if (window == null) return@DisposableEffect onDispose {}
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val previousBehavior = controller.systemBarsBehavior
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = previousBehavior
        }
    }
    LaunchedEffect(window, isChromeVisible) {
        if (window == null) return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (isChromeVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
