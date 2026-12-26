# Chalkmate architecture

This page is the map every agent reads before touching code. It describes layers, modules and the
rules CI enforces. The reasons behind the big choices are in the ADRs:

- [ADR 0001: Clean Architecture with a multi-module layout](adr/0001-clean-architecture.md)
- [ADR 0002: Canvas operations are the single write path](adr/0002-canvas-ops-as-single-write-path.md)
- [ADR 0003: The app reaches cloud AI models only through our backend](adr/0003-ai-only-via-backend.md)
- [ADR 0004: The app talks to our backend with the Ktor client on the OkHttp engine](adr/0004-ktor-http-client.md)
- [ADR 0005: The backend is written in Python with FastAPI](adr/0005-python-fastapi-backend.md)
- [ADR 0006: Op log rules for redo and re-adding elements or pages](adr/0006-op-log-replay-and-undo-redo-rules.md) (superseded by 0008)
- [ADR 0007: Board drawing surface route and highlighter compositing](adr/0007-board-ink-route-and-highlighter-compositing.md)
- [ADR 0008: Op groups, group-level undo and canvas-ops 1.1](adr/0008-op-groups-and-canvas-ops-1-1.md)
- [ADR 0009: Board-level ops, canvas-ops 1.2 and deleting a board](adr/0009-board-level-ops-and-board-delete.md)
- [ADR 0010: The viewport (zoom and pan) is view state](adr/0010-viewport-is-view-state.md)
- [ADR 0011: `set_page_background` and `canvas-ops` 1.3](adr/0011-set-page-background-and-canvas-ops-1-3.md)
- [ADR 0012: `set_page_title` and `canvas-ops` 1.4](adr/0012-set-page-title-and-canvas-ops-1-4.md)
- [ADR 0013: `reorder_pages` and `canvas-ops` 1.5](adr/0013-reorder-pages-and-canvas-ops-1-5.md)
- [ADR 0014: `reorder_elements` and `canvas-ops` 1.6](adr/0014-reorder-elements-and-canvas-ops-1-6.md)
- [ADR 0015: ML Kit Digital Ink and release network permission allow-list](adr/0015-mlkit-digital-ink-and-network-allowlist.md)
- [ADR 0016: Allow ML Kit WorkManager transitive permissions in release allow-list](adr/0016-mlkit-workmanager-transitive-permissions.md)
- [ADR 0017: Autopilot v1 — Google Gemini gateway, beta JWT auth, and `agent-tools` 1.0](adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md)
- [ADR 0018: Teacher undo/redo for `Author.Ai` op groups and derived AI attribution](adr/0018-ai-group-undo-redo-and-attribution.md)
- [ADR 0019: `agent-tools` 1.1 `tempPageId` multi-page draft linking and per-item review selection](adr/0019-agent-tools-1-1-temp-page-id-and-draft-selection.md)
- [ADR 0020: Deterministic SymPy maths solver in `backend/tools/` and `MathSolver` domain port](adr/0020-sympy-math-solver-and-backend-tools.md)
- [ADR 0021: Pre-configured Lightsail beta gateway default, explicit clear sentinel, and `/healthz` check](adr/0021-default-beta-gateway-and-health-check.md)

Words in *italics* are defined in the [glossary](glossary.md).

## One rule holds the design together

Teachers and the AI change the board the same way: by producing versioned *canvas operations*
(`CanvasOp`). A pen stroke, a tap on "Simplify" and an AI tool call all become records in the same
append-only *op log*. Undo/redo, sync, offline saving and "added by AI" marking all come from that
one path. The contract is [`contracts/canvas-ops.schema.json`](../contracts/canvas-ops.schema.json).

## Layers

Every dependency points inward, to the domain. UI and data both depend on the domain, never the
reverse, and the domain depends on nothing but the model.

```mermaid
flowchart LR
    subgraph UI
        feature["feature:*"]
        ui["core:ui"]
        ds["core:designsystem"]
    end
    subgraph Domain["Domain (pure Kotlin)"]
        domain["core:domain"]
        model["core:model"]
    end
    subgraph Data
        data["core:data"]
        network["core:network"]
        ai["core:ai"]
    end
    subgraph Platform
        ink["core:ink"]
        recognition["core:recognition"]
    end
    app["app (wiring)"]

    feature --> domain
    feature --> ui --> ds
    ui --> model
    domain --> model
    data --> domain
    data --> network --> model
    ai --> domain
    ai --> network
    recognition --> domain
    ink --> model
    app --> feature
    app --> data
    app --> ai
    app --> recognition
    app --> ink
```

The app follows the [Android guide to app architecture](https://developer.android.com/topic/architecture):

- **UI layer**: Compose screens are stateless. A ViewModel exposes `StateFlow<UiState>` and receives
  events (unidirectional data flow).
- **Domain layer**: one use case per action (`GenerateLessonUseCase`), plus the interfaces that
  data and platform modules implement (`BoardRepository`, `AiProvider`, `StrokeRecognizer`,
  `MathSolver`).
- **Data layer**: repositories, the Room database and op log, sync workers and the backend client.

Hilt binds implementations to domain interfaces in `app` (or in the implementing module's Hilt
module). Feature code only ever sees the interface.

## Modules

| Module | Layer | Owns | May depend on |
| --- | --- | --- | --- |
| `core:model` | Domain (pure Kotlin) | Scene graph: `Board`, `Page`, `Element`, `Stroke`, `CanvasOp`, `Author` | Nothing |
| `core:domain` | Domain (pure Kotlin) | Use cases + repository and service interfaces | `core:model` |
| `core:data` | Data | Room database, op log, repositories, sync worker | `core:domain`, `core:model`, `core:network` |
| `core:network` | Data | HTTP client, auth, streaming (SSE/WebSocket) to our backend | `core:model` |
| `core:ink` | Platform | Jetpack Ink wrapper: live strokes, rendering, hit-testing | `core:model` |
| `core:recognition` | Platform | ML Kit Digital Ink + typesetting; implements `StrokeRecognizer` | `core:domain` |
| `core:ai` | Data | Agent client: board snapshot out, tool calls in, mapped to `CanvasOp`s; implements `AiProvider` | `core:domain`, `core:network` |
| `core:designsystem` | UI | Compose theme (light/dark tokens), typography, components | Nothing app-specific |
| `core:ui` | UI | Shared composables (page thumbnails, AI badge, mic button) | `core:designsystem`, `core:model` |
| `core:testing` | Test | Fakes for every domain interface, test rules, fixture boards | `core:domain` |
| `feature:home`, `feature:board`, `feature:autopilot`, `feature:present`, `feature:share`, `feature:settings` | UI | One screen family each: ViewModel + Compose UI + navigation entry | `core:domain`, `core:ui`, `core:designsystem` |
| `app` | Wiring | Hilt graph, navigation host, build flavours | Everything |
| `backend/agent-gateway` | Server | Auth, quotas, LLM orchestration, tool registry, safety filters | Own modules only |
| `backend/tools` | Server | Maths solver, curriculum lookup, PDF export | Own modules only |
| `contracts/` | Shared | JSON Schemas for `CanvasOp` and agent tool calls | Nothing |
| `architecture-tests` | Test | Konsist tests for the rules on this page | Nothing (reads sources) |
| `baselineprofile` | Test | Baseline Profile generator targeting `app` (`nonMinifiedRelease` build type) | `core:testing` |
| `benchmarks` | Test | Macrobenchmark tests targeting `app` (`benchmark` build type) | `core:testing` |
| `e2e` | Test | Self-instrumenting UI Automator tests targeting `app` (force-stop, relaunch) | `core:testing` |

`core:domain` exposes `core:model` as an `api` dependency, so modules that depend on the domain see
model types without declaring `core:model` themselves. Any module may use `core:testing` in its
test source sets.

## Dependency rules

CI fails the build when any of these break:

1. **Features never import other features.** They navigate through routes: a feature exposes its
   navigation entry and takes lambdas for outgoing navigation (`onOpenBoard: (BoardId) -> Unit`);
   `app` wires the lambdas to the navigation host.
2. **`core:model` and `core:domain` are pure Kotlin.** They may import only the Kotlin standard
   library, `kotlinx.coroutines`, `kotlinx.serialization` and `javax.inject`. No `android.*`,
   `androidx.*`, Google Play services or other third-party SDKs.
3. **One module per technology.** Only `core:data` imports Room; only `core:network` imports HTTP
   clients; only `core:ink` imports the Jetpack Ink API; only `core:recognition` imports ML Kit
   Digital Ink; only `core:ai` imports on-device AI APIs such as ML Kit GenAI (Gemini Nano).
4. **Public API lives in an `api` package.** A module's types meant for other modules live in
   `com.chalkmate.<core|feature>.<module>.api`. Everything else is `internal`. A module may import
   another module's code only from its `api` package. `core:model` and `core:designsystem` are
   exempt: their whole surface is public API.
5. **Gradle module graph matches the table above.** A `project(...)` dependency that is not in the
   "May depend on" column fails the build. Test source sets may also depend on `core:testing`.

Rules 1-4 are [Konsist](https://docs.konsist.lemonappdev.com/) tests in `architecture-tests`. Rule 5
is a Gradle check in `build-logic`; test ARCH-006 makes sure every module applies the convention
plugins that add it. All of them run in `./gradlew check`.

## Packages

| Module | Root package |
| --- | --- |
| `app` | `com.chalkmate.app` |
| `core:<name>` | `com.chalkmate.core.<name>` |
| `feature:<name>` | `com.chalkmate.feature.<name>` |
| `baselineprofile` | `com.chalkmate.baselineprofile` |
| `benchmarks` | `com.chalkmate.benchmarks` |
| `e2e` | `com.chalkmate.e2e` |

## Build setup

The Gradle build copies the [Now in Android](https://github.com/android/nowinandroid) layout:

- `build-logic/` holds convention plugins (`chalkmate.android.library`, `chalkmate.android.feature`,
  `chalkmate.jvm.library`, `chalkmate.hilt`, ...). A module's `build.gradle.kts` applies one or two
  of these and lists its dependencies; it never configures SDK levels, Kotlin options or lint itself.
- `gradle/libs.versions.toml` is the only place versions are declared.
- Kotlin warnings, including deprecations, are errors.

## AI and the backend

The app never holds model API keys. Cloud model calls go through `backend/agent-gateway`, which
owns auth, quotas, prompts, safety filters and provider choice (see ADR 0003). The agent reads a
*board snapshot* and can only answer with *tool calls*. `core:ai` validates every tool call against
the schema in `contracts/` and maps it to `CanvasOp`s before anything touches the board.

```mermaid
sequenceDiagram
    participant T as Teacher
    participant VM as BoardViewModel
    participant UC as Use case (core:domain)
    participant AI as core:ai
    participant GW as agent-gateway
    participant Log as Op log (core:data)
    T->>VM: "Explain photosynthesis"
    VM->>UC: generate(board, prompt)
    UC->>AI: AiProvider.run(snapshot, prompt)
    AI->>GW: snapshot + prompt (TLS, user token)
    GW-->>AI: tool calls (streamed)
    AI->>AI: validate against contracts/, map to CanvasOps
    AI-->>UC: CanvasOps (author = ai)
    UC->>Log: append ops
    Log-->>VM: board state updates
```

## Open decisions

These are product-owner decisions from the Day-1 checklist. Until they are recorded in an ADR, the
scaffold uses the defaults below and nothing depends on them yet.

| Decision | Scaffold default | Why |
| --- | --- | --- |
| Minimum SDK | 24 | Compose UI 1.13 (our upgrade target) needs 24; Jetpack Ink needs 23 |
| HTTP client | Ktor client, OkHttp engine (added with the first `core:network` task) | Decided in [ADR 0004](adr/0004-ktor-http-client.md): one coroutine API for requests, SSE and WebSockets, using `kotlinx.serialization` |
| Backend language | Python with FastAPI | Decided in [ADR 0005](adr/0005-python-fastapi-backend.md): the maths solver (SymPy) is Python; the app and backend share only the JSON Schemas in `contracts/` |
| First AI provider and cost cap | None | Needed before `core:ai` work starts |
| Toolchain | AGP 9.5.3, Kotlin 2.5.0, Compose BOM 2026.12.00 | Newest stable toolchain supported by Android Studio 2026.2 (AGP 7.1-9.5, Kotlin 2.5 metadata, compileSdk 37.1 for Compose 1.13) |
| Application ID | `com.advik.whiteboard` | Final Play Store `applicationId` (confirmed 2026-12-24) |
