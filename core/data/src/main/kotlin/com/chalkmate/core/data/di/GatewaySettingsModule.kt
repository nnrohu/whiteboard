package com.chalkmate.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.chalkmate.core.data.settings.DataStoreGatewayEndpointRepository
import com.chalkmate.core.domain.api.ApplicationScope
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.GatewayEndpointRepository
import com.chalkmate.core.network.api.GatewayConfigProvider
import com.chalkmate.core.network.api.GatewayDefaultEndpoint
import com.chalkmate.core.network.api.GatewayLoopbackPolicy
import com.chalkmate.core.network.api.GatewayTokenStore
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
import java.util.Optional
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class GatewaySettingsStore

@Module
@InstallIn(SingletonComponent::class)
internal abstract class GatewaySettingsModule {
    @Binds
    @Singleton
    abstract fun bindGatewayEndpointRepository(impl: DataStoreGatewayEndpointRepository): GatewayEndpointRepository

    @Binds
    @Singleton
    abstract fun bindGatewayConfigProvider(impl: DataStoreGatewayEndpointRepository): GatewayConfigProvider

    @BindsOptionalOf
    abstract fun bindOptionalGatewayLoopbackPolicy(): GatewayLoopbackPolicy

    @BindsOptionalOf
    abstract fun bindOptionalGatewayDefaultEndpoint(): GatewayDefaultEndpoint

    companion object {
        private const val GATEWAY_SETTINGS_FILE = "chalkmate_gateway_settings"

        @Provides
        @Singleton
        @GatewaySettingsStore
        fun provideGatewaySettingsDataStore(
            @ApplicationContext context: Context,
            optionalDispatchers: Optional<DispatcherProvider>,
            @ApplicationScope optionalApplicationScope: Optional<CoroutineScope>,
        ): DataStore<Preferences> {
            val dispatchers = optionalDispatchers.orElse(DefaultGatewayDispatchers)
            return PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = dataStoreScope(optionalApplicationScope.orElse(null), dispatchers),
                produceFile = { context.preferencesDataStoreFile(GATEWAY_SETTINGS_FILE) },
            )
        }

        @Provides
        @Singleton
        fun provideDataStoreGatewayEndpointRepository(
            @GatewaySettingsStore dataStore: DataStore<Preferences>,
            tokenStore: GatewayTokenStore,
            optionalLoopbackPolicy: Optional<GatewayLoopbackPolicy>,
            optionalDefaultEndpoint: Optional<GatewayDefaultEndpoint>,
            optionalDispatchers: Optional<DispatcherProvider>,
            @ApplicationScope optionalApplicationScope: Optional<CoroutineScope>,
        ): DataStoreGatewayEndpointRepository {
            val dispatchers = optionalDispatchers.orElse(DefaultGatewayDispatchers)
            return DataStoreGatewayEndpointRepository(
                dataStore = dataStore,
                tokenStore = tokenStore,
                loopbackPolicy = optionalLoopbackPolicy.orElse(GatewayLoopbackPolicy(allowDebugLoopback = false)),
                scope = dataStoreScope(optionalApplicationScope.orElse(null), dispatchers),
                dispatchers = dispatchers,
                defaultBaseUrl = optionalDefaultEndpoint.orElse(null)?.baseUrl,
            )
        }
    }
}

private object DefaultGatewayDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
