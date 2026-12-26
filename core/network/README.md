# core:network

**Owner:** A6 Data and sync · **Layer:** Data

## Purpose
Client for our backend: auth, requests and streaming (SSE/WebSocket). The only module that touches HTTP. Never calls model providers directly (ADR 0003).

## Public API
Types other modules may use live in `com.chalkmate.core.network.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `GatewayConfig`, `GatewayLoopbackPolicy`, `GatewayDefaultEndpoint`, `GatewayConfigProvider` | Runtime gateway URL configuration (HTTPS enforced outside explicit debug loopback, no userinfo/query/fragment), loopback policy bound to `ApplicationInfo.FLAG_DEBUGGABLE` in `app`, optional built-in beta default endpoint, and live config provider (`S17-04`, `S18-03`, `S21-03`, ADR 0017, ADR 0021) |
| `GatewayErrorKind`, `GatewaySseEvent`, `GatewayStreamItem` | Typed SSE frame and error models emitted by `GatewayClient` |
| `GatewayTokenStore` | Encrypted token and anonymous `dev_*` ID store (Android Keystore AES-GCM + DataStore Preferences; zero deprecated `EncryptedSharedPreferences`) |
| `GatewayClient` | Ktor `3.6.3` OkHttp client interface for `POST /v1/auth/beta-token` and `POST /v1/agent/run` SSE streaming (single 401 refresh retry, typed error mapping) |
| `GatewayHealthStatus`, `GatewayHealthClient` | Lightweight `10 s` `GET <baseUrl>/healthz` readiness probe enforcing `GatewayConfig` validation (`S21-03`, ADR 0021) |
| `GatewayMathRequest`, `GatewayMathResponse`, `GatewayMathStatus`, `GatewayMathClient` | Ktor client for JWT-authenticated `POST <baseUrl>/v1/tools/math/solve` with single HTTP 401 refresh retry (`S22-02`, ADR 0020) |

## Allowed dependencies
`core:model`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:network:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
