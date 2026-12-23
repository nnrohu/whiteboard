package com.chalkmate.feature.settings.internal

import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.UpdateDefaultPageBackgroundUseCase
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

internal class SettingsViewModelDependencies(
    val sessionSettingsRepository: SessionSettingsRepository,
    val updateThemeMode: UpdateThemeModeUseCase,
    val updateDefaultPageBackground: UpdateDefaultPageBackgroundUseCase,
    val updateStylusOnly: UpdateStylusOnlyUseCase,
    val dispatchers: DispatcherProvider,
)

@Module
@InstallIn(ViewModelComponent::class)
internal abstract class SettingsHiltModule {
    @BindsOptionalOf
    abstract fun bindOptionalDispatcherProvider(): DispatcherProvider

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
        fun provideSettingsViewModelDependencies(
            sessionSettingsRepository: SessionSettingsRepository,
            updateThemeMode: UpdateThemeModeUseCase,
            updateDefaultPageBackground: UpdateDefaultPageBackgroundUseCase,
            updateStylusOnly: UpdateStylusOnlyUseCase,
            optionalDispatchers: Optional<DispatcherProvider>,
        ): SettingsViewModelDependencies = SettingsViewModelDependencies(
            sessionSettingsRepository = sessionSettingsRepository,
            updateThemeMode = updateThemeMode,
            updateDefaultPageBackground = updateDefaultPageBackground,
            updateStylusOnly = updateStylusOnly,
            dispatchers = optionalDispatchers.orElse(DefaultSettingsDispatchers),
        )
    }
}

private object DefaultSettingsDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
