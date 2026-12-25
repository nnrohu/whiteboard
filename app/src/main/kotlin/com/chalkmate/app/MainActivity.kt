package com.chalkmate.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.FullyDrawnReporter
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.chalkmate.app.navigation.ChalkmateNavHost
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.ObserveThemeModeUseCase
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Observes persisted [ThemeMode] without blocking cold-start frame 1 (`ST2`, Q6). */
@HiltViewModel
internal class AppThemeViewModel @Inject constructor(sessionSettingsRepository: SessionSettingsRepository) :
    ViewModel() {
    val themeMode: StateFlow<ThemeMode> = ObserveThemeModeUseCase(sessionSettingsRepository)()
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
}

/**
 * Single activity hosting the Navigation 3 graph between `feature:home` and `feature:board`
 * (`S1-19`, `S3-12`, `ADR 0007`).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    internal lateinit var idGenerator: IdGenerator

    @Inject
    internal lateinit var imageProvider: AppInkImageProvider

    @Inject
    internal lateinit var thumbnailProvider: AppBoardThumbnailProvider

    @Inject
    internal lateinit var pageThumbnailProvider: AppPageThumbnailProvider

    @Inject
    internal lateinit var dispatchers: DispatcherProvider

    override val fullyDrawnReporter: FullyDrawnReporter by lazy {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            lateinit var executor: AttachedDrawExecutor
            val host = WindowDecorDrawHost(
                window = window,
                lifecycle = lifecycle,
                onDestroyed = { executor.clear() },
            )
            executor = AttachedDrawExecutor(host)
            FullyDrawnReporter(executor) { reportFullyDrawn() }
        } else {
            super.fullyDrawnReporter
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeViewModel: AppThemeViewModel = hiltViewModel()
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            ChalkmateTheme(darkTheme = darkTheme) {
                ChalkmateNavHost(
                    idGenerator = idGenerator,
                    imageProvider = imageProvider,
                    dispatchers = dispatchers,
                )
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::imageProvider.isInitialized) {
            imageProvider.clear()
        }
        if (::thumbnailProvider.isInitialized) {
            thumbnailProvider.clear()
        }
        if (::pageThumbnailProvider.isInitialized) {
            pageThumbnailProvider.clear()
        }
    }
}
