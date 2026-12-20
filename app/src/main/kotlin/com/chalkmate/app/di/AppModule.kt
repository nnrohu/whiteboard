package com.chalkmate.app.di

import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.UlidGenerator
import com.chalkmate.core.model.UserId
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.security.SecureRandom
import javax.inject.Singleton
import kotlin.random.asKotlinRandom
import kotlin.time.Clock

/**
 * App-level singleton bindings (`S1-19`) shared across `core:data` and `feature:*` modules,
 * overriding module-local `@BindsOptionalOf` fallbacks.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object AppModule {
    @Provides
    @Singleton
    fun provideDispatcherProvider(): DispatcherProvider = DefaultDispatcherProvider()

    @Provides
    @Singleton
    fun provideIdGenerator(): IdGenerator = SecureUlidIdGenerator()
}

@Suppress("InjectDispatcher") // AppModule is the root DI binding providing production dispatchers.
internal class DefaultDispatcherProvider : DispatcherProvider {
    override val main: CoroutineDispatcher get() = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher get() = Dispatchers.IO
    override val default: CoroutineDispatcher get() = Dispatchers.Default
}

internal class SecureUlidIdGenerator(
    private val ulid: UlidGenerator = UlidGenerator(Clock.System, SecureRandom().asKotlinRandom()),
) : IdGenerator {
    override fun nextOpId(): OpId = ulid.nextOpId()

    override fun nextBoardId(): BoardId = ulid.nextBoardId()

    override fun nextPageId(): PageId = ulid.nextPageId()

    override fun nextElementId(): ElementId = ulid.nextElementId()

    override fun nextUserId(): UserId = ulid.nextUserId()

    override fun nextRunId(): RunId = ulid.nextRunId()
}
