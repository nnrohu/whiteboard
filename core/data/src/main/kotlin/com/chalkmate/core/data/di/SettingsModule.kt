package com.chalkmate.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.chalkmate.core.data.settings.DataStoreSessionSettingsRepository
import com.chalkmate.core.data.settings.DataStoreTeacherIdProvider
import com.chalkmate.core.domain.api.ApplicationScope
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.TeacherIdProvider
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.UlidGenerator
import com.chalkmate.core.model.UserId
import dagger.Binds
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import java.security.SecureRandom
import java.util.Optional
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlin.random.asKotlinRandom
import kotlin.time.Clock

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class TeacherIdStore

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class SessionSettingsStore

@Module
@InstallIn(SingletonComponent::class)
internal abstract class SettingsModule {
    @Binds
    @Singleton
    abstract fun bindTeacherIdProvider(impl: DataStoreTeacherIdProvider): TeacherIdProvider

    @Binds
    @Singleton
    abstract fun bindSessionSettingsRepository(impl: DataStoreSessionSettingsRepository): SessionSettingsRepository

    @BindsOptionalOf
    abstract fun bindOptionalIdGenerator(): IdGenerator

    companion object {
        private const val TEACHER_ID_FILE = "chalkmate_teacher_id"
        private const val SESSION_SETTINGS_FILE = "chalkmate_session_settings"

        @Provides
        @Singleton
        @TeacherIdStore
        fun provideTeacherIdDataStore(
            @ApplicationContext context: Context,
            optionalDispatchers: Optional<DispatcherProvider>,
            @ApplicationScope optionalApplicationScope: Optional<CoroutineScope>,
        ): DataStore<Preferences> {
            val dispatchers = optionalDispatchers.orElse(DefaultSettingsDispatchers)
            return PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = dataStoreScope(optionalApplicationScope.orElse(null), dispatchers),
                produceFile = { context.preferencesDataStoreFile(TEACHER_ID_FILE) },
            )
        }

        @Provides
        @Singleton
        @SessionSettingsStore
        fun provideSessionSettingsDataStore(
            @ApplicationContext context: Context,
            optionalDispatchers: Optional<DispatcherProvider>,
            @ApplicationScope optionalApplicationScope: Optional<CoroutineScope>,
        ): DataStore<Preferences> {
            val dispatchers = optionalDispatchers.orElse(DefaultSettingsDispatchers)
            return PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = dataStoreScope(optionalApplicationScope.orElse(null), dispatchers),
                produceFile = { context.preferencesDataStoreFile(SESSION_SETTINGS_FILE) },
            )
        }

        @Provides
        @Singleton
        fun provideTeacherIdProvider(
            @TeacherIdStore dataStore: DataStore<Preferences>,
            optionalIdGenerator: Optional<IdGenerator>,
            optionalDispatchers: Optional<DispatcherProvider>,
        ): DataStoreTeacherIdProvider = DataStoreTeacherIdProvider(
            dataStore = dataStore,
            idGenerator = optionalIdGenerator.orElseGet { DefaultSecureIdGenerator },
            dispatchers = optionalDispatchers.orElse(DefaultSettingsDispatchers),
        )

        @Provides
        @Singleton
        fun provideSessionSettingsRepository(
            @SessionSettingsStore dataStore: DataStore<Preferences>,
            optionalDispatchers: Optional<DispatcherProvider>,
        ): DataStoreSessionSettingsRepository = DataStoreSessionSettingsRepository(
            dataStore = dataStore,
            dispatchers = optionalDispatchers.orElse(DefaultSettingsDispatchers),
        )
    }
}

private object DefaultSettingsDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}

internal fun dataStoreScope(applicationScope: CoroutineScope?, dispatchers: DispatcherProvider): CoroutineScope {
    val parentJob = applicationScope?.coroutineContext?.get(Job)
    return CoroutineScope(SupervisorJob(parentJob) + dispatchers.io)
}

private object DefaultSecureIdGenerator : IdGenerator {
    private val ulid: UlidGenerator by lazy {
        UlidGenerator(Clock.System, SecureRandom().asKotlinRandom())
    }

    override fun nextOpId(): OpId = ulid.nextOpId()

    override fun nextBoardId(): BoardId = ulid.nextBoardId()

    override fun nextPageId(): PageId = ulid.nextPageId()

    override fun nextElementId(): ElementId = ulid.nextElementId()

    override fun nextUserId(): UserId = ulid.nextUserId()

    override fun nextRunId(): RunId = ulid.nextRunId()
}
