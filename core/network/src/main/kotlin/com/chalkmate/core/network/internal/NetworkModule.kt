package com.chalkmate.core.network.internal

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.chalkmate.core.network.api.GatewayClient
import com.chalkmate.core.network.api.GatewayConfig
import com.chalkmate.core.network.api.GatewayTokenStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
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
    fun provideGatewayConfig(): GatewayConfig = GatewayConfig(baseUrl = null, allowDebugLoopback = false)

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
        config: GatewayConfig,
        tokenStore: GatewayTokenStore,
        engine: HttpClientEngine,
    ): GatewayClient = KtorGatewayClient(config, tokenStore, engine)
}
