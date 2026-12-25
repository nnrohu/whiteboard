package com.chalkmate.core.ai.internal

import com.chalkmate.core.domain.api.AiProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class AiModule {
    @Binds
    @Singleton
    abstract fun bindAiProvider(impl: GatewayAiProvider): AiProvider
}
