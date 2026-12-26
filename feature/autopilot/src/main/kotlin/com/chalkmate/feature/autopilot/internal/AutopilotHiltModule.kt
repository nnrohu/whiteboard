package com.chalkmate.feature.autopilot.internal

import com.chalkmate.core.domain.api.AcceptAiDraftUseCase
import com.chalkmate.core.domain.api.AiProvider
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.GatewayEndpointRepository
import com.chalkmate.core.domain.api.GenerateLessonPlanUseCase
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.OpLogWriter
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.util.Optional

internal class AutopilotViewModelDependencies(
    val generateLessonPlan: GenerateLessonPlanUseCase,
    val acceptAiDraft: AcceptAiDraftUseCase,
    val dispatchers: DispatcherProvider,
    val gatewayEndpointRepository: GatewayEndpointRepository? = null,
    val boardReader: BoardReader? = null,
)

@Module
@InstallIn(ViewModelComponent::class)
internal abstract class AutopilotHiltModule {
    @BindsOptionalOf
    abstract fun bindOptionalDispatcherProvider(): DispatcherProvider

    @BindsOptionalOf
    abstract fun bindOptionalGatewayEndpointRepository(): GatewayEndpointRepository

    @BindsOptionalOf
    abstract fun bindOptionalBoardReader(): BoardReader

    companion object {
        @Provides
        fun provideGenerateLessonPlanUseCase(
            boardReader: BoardReader,
            aiProvider: AiProvider,
        ): GenerateLessonPlanUseCase = GenerateLessonPlanUseCase(boardReader, aiProvider)

        @Provides
        fun provideAcceptAiDraftUseCase(
            boardReader: BoardReader,
            opLogWriter: OpLogWriter,
            idGenerator: IdGenerator,
        ): AcceptAiDraftUseCase = AcceptAiDraftUseCase(boardReader, opLogWriter, idGenerator)

        @Provides
        fun provideAutopilotViewModelDependencies(
            generateLessonPlan: GenerateLessonPlanUseCase,
            acceptAiDraft: AcceptAiDraftUseCase,
            optionalGatewayEndpointRepository: Optional<GatewayEndpointRepository>,
            optionalDispatchers: Optional<DispatcherProvider>,
            optionalBoardReader: Optional<BoardReader>,
        ): AutopilotViewModelDependencies = AutopilotViewModelDependencies(
            generateLessonPlan = generateLessonPlan,
            acceptAiDraft = acceptAiDraft,
            dispatchers = optionalDispatchers.orElse(DefaultAutopilotDispatchers),
            gatewayEndpointRepository = optionalGatewayEndpointRepository.orElse(null),
            boardReader = optionalBoardReader.orElse(null),
        )
    }
}

private object DefaultAutopilotDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
