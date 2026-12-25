# Autopilot v1 (Vertical Slice 1) — Sprint 17 (`v0.9.0`)

- Status: **Approved by the product owner, 2026-12-25**
- Owner: product owner (drafted by A0 / A4 / A9)
- Sprint: 17 (targeting signed **`v0.9.0`**, `versionCode = 8`)
- Governing ADRs: [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0003](../adr/0003-ai-only-via-backend.md), [ADR 0004](../adr/0004-ktor-http-client.md), [ADR 0005](../adr/0005-python-fastapi-backend.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md)
- `canvas-ops` contract: **no change** (`1.6`).
- New contract: `contracts/agent-tools.schema.json` **`1.0`**.
- Room schema: **no migrations**.
- Permissions: **no change** (exact 6 allow-listed permissions from ADR 0015 & ADR 0016).

## User goal

Teachers can ask Chalkmate's AI assistant to draft a structured lesson onto the active board — routed solely through our FastAPI gateway (`Google Gemini` behind `LlmProvider`, `$1/teacher/day` cap, short-lived beta JWT) — review every proposed page/element as a draft preview, and either **`Accept & apply`** (writing `Author.Ai(runId)` `CanvasOp`s via `OpLogWriter`) or **`Discard`** with zero unreviewed board mutations. Offline classrooms continue working seamlessly with zero login requirement.

## Detailed requirements

1. **Contract (`contracts/agent-tools.schema.json` `1.0`):** strict Draft 2020-12 envelope (`schemaVersion`, `toolCallId`, `tool`, `args`) covering `create_page`, `set_page_background`, `set_page_title`, `add_text`, `add_shape`, and `add_equation` bounded to `1600 × 900` page units and design-token colors.
2. **Domain (`core:domain` + `core:testing`):** pure-Kotlin `AiProvider`, `AiRunRequest`, `AiBoardSnapshot`, `AiToolCall`, `AiStreamEvent`, `AiErrorKind`, `AiDraft`, `GenerateLessonPlanUseCase`, `AcceptAiDraftUseCase`, and `FakeAiProvider`.
3. **Gateway (`backend/agent-gateway/`):**
   - `GET /healthz`
   - `POST /v1/auth/beta-token` -> short-lived HS256 JWT scoped to anonymous device ID, per-device rate limit
   - `POST /v1/agent/run` -> native FastAPI `EventSourceResponse` SSE stream (`run_started`, `status`, `tool_call`, `completed`, `error`)
   - `LlmProvider` interface with `GeminiLlmProvider` (`google-genai`) and deterministic `MockLlmProvider` (default when `LLM_PROVIDER=mock`)
   - Server-side `jsonschema` Draft 2020-12 validation against `contracts/agent-tools.schema.json` before emitting any `tool_call`
   - Per-device daily cost cap (`DAILY_COST_CAP_USD`, default `1.00`) and bounded prompt/snapshot size
   - `Dockerfile`, `compose.yaml`, `.env.example`, `ruff` + `mypy` + `pytest` CI job
4. **Network (`core:network`):** Ktor `3.6.3` (`OkHttp` engine, `ContentNegotiation`, `SSE`, `WebSockets`, `MockEngine` tests), TLS-only enforcement (debug loopback `localhost`/`10.0.2.2` only), `GatewayClient`, and `KeystoreTokenStore` (Android Keystore AES-GCM + DataStore).
5. **AI client (`core:ai`):** `GatewayAiProvider` (`AiProvider`) serializing a sanitized payload-bounded board snapshot (never raw image bytes/EXIF), streaming SSE events, strictly validating every tool call before converting to `CanvasOp` (`Author.Ai(runId)`).
6. **Autopilot UI (`feature:autopilot`):** stateless `AutopilotScreen` + `AutopilotViewModel` (`StateFlow<AutopilotUiState>`) with prompt input, calm offline/unconfigured banner, streaming status + Cancel, draft preview list of proposed changes, `>= 48 dp` **`Accept & apply`** and **`Discard`** buttons, light/dark Roborazzi screenshots, and Compose a11y checks.
7. **App wiring & security docs (`app/`, `feature:board`, `docs/`):** `ChalkmateRoute.Autopilot(boardId, pageId)`, `"Autopilot"` entry action in Board, updated `threat-model.md`, `teacher-beta-checklist.md`, and `play-store-listing.md`.
8. **E2E runtime optimization (`S17-00`):** fix `BoardArrangeMenuE2eHelpers` and `BoardInsertMenuE2eHelpers` to probe visible menu/inline buttons before scrolling every container (slashing `:e2e` runtime from `33.7 min` on `SM-M526B` / `~20 min` on emulators by avoiding 45-second missed-scroll loops).

## Acceptance criteria

- [ ] `contracts/agent-tools.schema.json` validates all valid fixtures and rejects all invalid fixtures in both `:contracts:test` (Kotlin) and `backend/agent-gateway` `pytest` (Python).
- [ ] `backend/agent-gateway` passes `ruff`, `mypy`, and `pytest` (auth, rate limit, cost cap, SSE stream, schema validation, mock provider) and runs via Docker/uvicorn with zero committed secrets.
- [ ] `core:network` uses Ktor `3.6.3` OkHttp engine, enforces TLS outside debug loopback, stores JWT via Android Keystore AES-GCM + DataStore, and passes `MockEngine` tests.
- [ ] `core:ai` validates untrusted gateway tool calls strictly, never leaks image bytes, and produces schema-valid `Author.Ai(runId)` `CanvasOp`s.
- [ ] `feature:autopilot` passes unit, Compose a11y, and light/dark Roborazzi tests; zero unreviewed board writes occur before **`Accept & apply`**.
- [ ] Merged release manifest keeps exact 6 allow-listed permissions, `allowBackup="false"`, `testpdfprovider = 0`, and zero API keys in the APK.
- [ ] `S17-00` substantially reduces `:e2e` runtime; `S17-08` passes `OfflineV9AutopilotE2eTest` and the 3-target matrix (`SM-M526B` + `StartupBenchmark`, `Pixel_Tablet`, `Api24_Tablet`); `S17-09` publishes signed `v0.9.0`.

## Out of scope

- Live cloud deployment (Cloud Run / TLS ingress) and billing integration.
- Full teacher accounts / Google Sign-In / OIDC.
- `backend/tools` SymPy maths solver (scheduled for a later sprint).
- Destructive AI tools (`remove_element`, `remove_page`) or inline image generation.
- `S12-09`–`S16-08` manual checklists and `#63` hardware checks (remain separate and open).
