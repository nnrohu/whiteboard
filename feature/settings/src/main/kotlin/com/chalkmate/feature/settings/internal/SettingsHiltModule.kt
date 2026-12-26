package com.chalkmate.feature.settings.internal

import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.GatewayEndpointRepository
import com.chalkmate.core.domain.api.GatewayHealthChecker
import com.chalkmate.core.domain.api.HandwritingModelManager
import com.chalkmate.core.domain.api.PreviewCacheManager
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.UpdateDefaultPageBackgroundUseCase
import com.chalkmate.core.domain.api.UpdateHandwritingLanguageUseCase
import com.chalkmate.core.domain.api.UpdateStylusOnlyUseCase
import com.chalkmate.core.domain.api.UpdateThemeModeUseCase
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.util.Optional

@Suppress("LongParameterList")
internal class SettingsViewModelDependencies(
    val sessionSettingsRepository: SessionSettingsRepository,
    val updateThemeMode: UpdateThemeModeUseCase,
    val updateDefaultPageBackground: UpdateDefaultPageBackgroundUseCase,
    val updateStylusOnly: UpdateStylusOnlyUseCase,
    val dispatchers: DispatcherProvider,
    val updateHandwritingLanguage: UpdateHandwritingLanguageUseCase =
        UpdateHandwritingLanguageUseCase(sessionSettingsRepository),
    val handwritingModelManager: HandwritingModelManager? = null,
    val previewCacheManager: PreviewCacheManager? = null,
    val gatewayEndpointRepository: GatewayEndpointRepository? = null,
    val gatewayHealthChecker: GatewayHealthChecker? = null,
)

@Module
@InstallIn(ViewModelComponent::class)
internal abstract class SettingsHiltModule {
    @BindsOptionalOf
    abstract fun bindOptionalDispatcherProvider(): DispatcherProvider

    @BindsOptionalOf
    abstract fun bindOptionalHandwritingModelManager(): HandwritingModelManager

    @BindsOptionalOf
    abstract fun bindOptionalPreviewCacheManager(): PreviewCacheManager

    @BindsOptionalOf
    abstract fun bindOptionalGatewayEndpointRepository(): GatewayEndpointRepository

    @BindsOptionalOf
    abstract fun bindOptionalGatewayHealthChecker(): GatewayHealthChecker

    companion object {
        @Provides
        fun provideUpdateThemeModeUseCase(
            sessionSettingsRepository: SessionSettingsRepository,
        ): UpdateThemeModeUseCase = UpdateThemeModeUseCase(sessionSettingsRepository)

        @Provides
        fun provideUpdateDefaultPageBackgroundUseCase(
            sessionSettingsRepository: SessionSettingsRepository,
        ): UpdateDefaultPageBackgroundUseCase = UpdateDefaultPageBackgroundUseCase(sessionSettingsRepository)

        @Provides
        fun provideUpdateStylusOnlyUseCase(
            sessionSettingsRepository: SessionSettingsRepository,
        ): UpdateStylusOnlyUseCase = UpdateStylusOnlyUseCase(sessionSettingsRepository)

        @Provides
        fun provideUpdateHandwritingLanguageUseCase(
            sessionSettingsRepository: SessionSettingsRepository,
        ): UpdateHandwritingLanguageUseCase = UpdateHandwritingLanguageUseCase(sessionSettingsRepository)

        @Suppress("LongParameterList")
        @Provides
        fun provideSettingsViewModelDependencies(
            sessionSettingsRepository: SessionSettingsRepository,
            updateThemeMode: UpdateThemeModeUseCase,
            updateDefaultPageBackground: UpdateDefaultPageBackgroundUseCase,
            updateStylusOnly: UpdateStylusOnlyUseCase,
            updateHandwritingLanguage: UpdateHandwritingLanguageUseCase,
            optionalHandwritingModelManager: Optional<HandwritingModelManager>,
            optionalPreviewCacheManager: Optional<PreviewCacheManager>,
            optionalGatewayEndpointRepository: Optional<GatewayEndpointRepository>,
            optionalGatewayHealthChecker: Optional<GatewayHealthChecker>,
            optionalDispatchers: Optional<DispatcherProvider>,
        ): SettingsViewModelDependencies = SettingsViewModelDependencies(
            sessionSettingsRepository = sessionSettingsRepository,
            updateThemeMode = updateThemeMode,
            updateDefaultPageBackground = updateDefaultPageBackground,
            updateStylusOnly = updateStylusOnly,
            dispatchers = optionalDispatchers.orElse(DefaultSettingsDispatchers),
            updateHandwritingLanguage = updateHandwritingLanguage,
            handwritingModelManager = optionalHandwritingModelManager.orElse(null),
            previewCacheManager = optionalPreviewCacheManager.orElse(null),
            gatewayEndpointRepository = optionalGatewayEndpointRepository.orElse(null),
            gatewayHealthChecker = optionalGatewayHealthChecker.orElse(null),
        )
    }
}

private object DefaultSettingsDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
