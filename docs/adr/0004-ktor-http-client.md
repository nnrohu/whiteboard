# 0004: The app talks to our backend with the Ktor client on the OkHttp engine

- Status: Accepted
- Date: 2026-12-18
- Deciders: product owner, A0, A6

## Context

`core:network` is the only module that may make HTTP calls (rule 3 in
[architecture.md](../architecture.md#dependency-rules)). It needs to:

- make ordinary JSON requests to `backend/agent-gateway` (ADR 0003),
- stream the agent's output: Server-Sent Events and WebSockets (module table in
  [architecture.md](../architecture.md#modules)),
- fit our stack: Kotlin coroutines everywhere, `kotlinx.serialization` for JSON, Hilt for wiring,
  minimum SDK 24.

The plan listed two candidates: Ktor, or Retrofit with OkHttp.

## Decision

1. `core:network` uses the [Ktor client](https://ktor.io/docs/client-create-and-configure.html).
2. The engine is **OkHttp**. Ktor's `Android` engine does not support WebSockets; OkHttp supports
   both WebSockets and SSE and runs on Android 5.0+.
3. JSON goes through Ktor's `ContentNegotiation` plugin with `kotlinx.serialization`.
4. Streaming uses Ktor's `SSE` and `WebSockets` client plugins.
5. Only `core:network` imports `io.ktor.*` or `okhttp3.*`. ARCH-003 already enforces this.

## Consequences

- One API, built on coroutines, covers plain requests, SSE and WebSockets.
- Ktor and our app share `kotlinx.serialization`, so the same `@Serializable` types serve both.
- No Ktor artifact is added in Week 0. The first `core:network` task adds it through a
  "Dependency proposal" (AGENTS.md). That PR must pick a Ktor release that works with the Kotlin
  version pinned in `gradle/libs.versions.toml` (see Toolchain in [architecture.md](../architecture.md#open-decisions)).
- Tests use Ktor's `MockEngine` instead of a real server, so `core:testing` fakes stay simple.
- Agents must work from the Ktor docs for the version in `gradle/libs.versions.toml`, not from
  memory of Retrofit-style examples.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Retrofit + OkHttp | Retrofit is a type-safe request/response client. Streaming would go through OkHttp's own WebSocket and SSE APIs, so `core:network` would use two APIs instead of one. |
| Ktor client on the `Android` engine | No WebSocket support. |
| Ktor client on the `CIO` engine | Also supports SSE and WebSockets (Android 7.0+). We pick one engine so tests and production behave the same; switching later touches only `core:network`. |

## References

- [Ktor client engines](https://ktor.io/docs/client-engines.html) (Android support and limitations per engine)
- [Ktor client: Server-Sent Events](https://ktor.io/docs/client-server-sent-events.html)
- [Ktor client: WebSockets](https://ktor.io/docs/client-websockets.html)
- [Ktor client: content negotiation and serialization](https://ktor.io/docs/client-serialization.html)
- [Ktor client: testing with MockEngine](https://ktor.io/docs/client-testing.html)
- [Ktor licence (Apache-2.0)](https://github.com/ktorio/ktor/blob/main/LICENSE)
- [Retrofit README](https://github.com/square/retrofit) and [OkHttp README](https://github.com/square/okhttp) (WebSockets and SSE)
