package com.chalkmate.core.network.internal

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.chalkmate.core.network.api.GatewayClient
import com.chalkmate.core.network.api.GatewayConfigProvider
import com.chalkmate.core.network.api.GatewayHealthClient
import com.chalkmate.core.network.api.GatewayLoopbackPolicy
import com.chalkmate.core.network.api.GatewayMathClient
import com.chalkmate.core.network.api.GatewayTokenStore
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import java.util.Optional
import javax.inject.Qualifier
import javax.inject.Singleton

private val Context.gatewayTokenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chalkmate_gateway_tokens",
)

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class GatewayTokenPreferences

@Module
@InstallIn(SingletonComponent::class)
internal object NetworkModule {
    @Provides
    @Singleton
    @GatewayTokenPreferences
    fun provideGatewayTokenDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.gatewayTokenDataStore

    @Provides
    @Singleton
    fun provideTokenCipher(): TokenCipher = AndroidKeystoreTokenCipher()

    @Provides
    @Singleton
    fun provideGatewayTokenStore(
        @GatewayTokenPreferences dataStore: DataStore<Preferences>,
        cipher: TokenCipher,
    ): GatewayTokenStore = KeystoreTokenStore(dataStore, cipher)

    @Provides
    @Singleton
    fun provideHttpClientEngine(): HttpClientEngine = OkHttp.create()

    @Provides
    @Singleton
    fun provideGatewayClient(
        configProvider: GatewayConfigProvider,
        tokenStore: GatewayTokenStore,
        engine: HttpClientEngine,
    ): GatewayClient = KtorGatewayClient(configProvider, tokenStore, engine)

    @Provides
    @Singleton
    fun provideGatewayHealthClient(
        optionalLoopbackPolicy: Optional<GatewayLoopbackPolicy>,
        engine: HttpClientEngine,
    ): GatewayHealthClient = KtorGatewayHealthClient(
        loopbackPolicy = optionalLoopbackPolicy.orElse(GatewayLoopbackPolicy(allowDebugLoopback = false)),
        engine = engine,
    )

    @Provides
    @Singleton
    fun provideGatewayMathClient(
        configProvider: GatewayConfigProvider,
        tokenStore: GatewayTokenStore,
        engine: HttpClientEngine,
    ): GatewayMathClient = KtorGatewayMathClient(configProvider, tokenStore, engine)
}
