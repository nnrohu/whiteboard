# Autopilot v2 — Usability & Classroom Safety (`v0.10.0`)

- Status: **Approved by the product owner, 2026-12-26**
- Owner: product owner (drafted by A0 / A5 / A9)
- Sprint: 18 (targeting signed **`v0.10.0`**, `versionCode = 9`)
- Governing ADRs: [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0003](../adr/0003-ai-only-via-backend.md), [ADR 0008](../adr/0008-op-groups-and-canvas-ops-1-1.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md), [ADR 0018](../adr/0018-ai-group-undo-redo-and-attribution.md)
- `canvas-ops` contract: **no change** (`1.6`).
- `agent-tools` contract: **no change** (`1.0`).
- Room schema: **no migrations**.
- Permissions: **no change** (exact 6 allow-listed permissions from ADR 0015 & ADR 0016).

## User goal

Teachers and beta testers can configure Chalkmate's Autopilot gateway URL without recompiling the app (offline-first by default, HTTPS enforced outside explicit debug loopback), clearly see which board elements were added by AI, and undo or redo an entire accepted AI lesson draft in one tap. The backend gateway persists rate limits and daily cost caps across container restarts with structured JSON logging that never logs prompts, tokens, or secrets.

## Detailed requirements

1. **AI group Undo/Redo & attribution (`ADR 0018`, `core:model` + `core:domain` + `core:testing`):**
   - `AcceptAiDraftUseCase` assigns one fresh `groupId` to all ops committed for a single accepted `AiDraft`.
   - `UndoRedoHistory` lets an `Author.Teacher` undo and redo `Author.Ai` groups as one step while keeping `Author.System` non-undoable and disallowing `revertsOpId` on non-teacher ops.
   - `UndoRedoHistory.Snapshot` exposes `aiAuthoredElementIds: Set<ElementId>` derived from op-log `Author.Ai` `AddElement` / `UpdateElement` entries filtered to currently live elements.
2. **Configurable gateway endpoint (`core:domain` + `core:network` + `core:data`):**
   - Pure-Kotlin `GatewayEndpointRepository` (`observeBaseUrl(): Flow<String?>`, `setBaseUrl(url: String?): GatewayUrlResult`) in `core:domain`, plus fake in `core:testing`.
   - DataStore Preferences implementation (`chalkmate_gateway_settings`) persisted locally (excluded from backup via `allowBackup="false"`), defaulting to `null` (offline/unconfigured).
   - Dynamic `GatewayConfig` resolution in `core:network`: enforces `https://` everywhere except explicit `localhost` / `10.0.2.2` when `allowDebugLoopback = true` (bound strictly to `BuildConfig.DEBUG` in `app/`, never `true` in release).
3. **Gateway persistence & structured logs (`backend/agent-gateway/`):**
   - Protocol abstractions for `RateLimiter` and `DailyCostTracker` with `SqliteRateLimiter` and `SqliteDailyCostTracker` backed by `GATEWAY_STATE_DB` (default `:memory:` only in tests, persistent file path in `compose.yaml` volume so limits and the `$1.00/UTC day` cap survive container restarts).
   - Structured JSON logging for request lifecycle (`event`, `method`, `path`, `status`, `provider`, `duration_ms`, `device_id_hash`) with zero logging of prompt text, board snapshots, JWTs, or API keys.
4. **Settings & Autopilot UI (`feature:settings` + `feature:autopilot`):**
   - Settings adds an optional `"Autopilot gateway URL"` editor with Save and Clear controls, inline HTTPS validation error, and polite live-region status feedback (`>= 48 dp` touch targets, light/dark Roborazzi + Compose a11y checks).
   - `AutopilotScreen`'s unconfigured/offline banner offers an `"Open Settings"` action wired through `app/` navigation.
5. **AI attribution marker (`core:designsystem` + `core:ui` + `feature:board`):**
   - Render a subtle, non-intrusive `"AI"` badge overlay on elements in `snapshot.aiAuthoredElementIds` with clear TalkBack attribution (`"Added by AI"` / content description hook) and updated screenshot baselines.
6. **App wiring, docs & verification (`app/`, `docs/`, `e2e/`):**
   - Wire `Autopilot` → `Settings` navigation and `BuildConfig.DEBUG` loopback binding in `app/`.
   - Update `docs/architecture.md` (add missing `ADR 0017` + new `ADR 0018`) and `docs/security/threat-model.md`.
   - Add an E2E test verifying Autopilot draft accept → `"AI"` attribution visible → single-step Undo removes the entire AI group → Redo restores it → persists across force-stop.
   - Pass the 3-target matrix (`SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` on hardware GPU, `Api24_Tablet`), manifest/secret audit, and publish signed `v0.10.0`.

## Acceptance criteria

- [ ] `UndoRedoHistory` tests prove `Author.Ai` groups undo and redo in one step by a teacher, `Author.System` remains non-undoable, non-teacher ops reject `revertsOpId`, and `aiAuthoredElementIds` survives undo → redo.
- [ ] `GatewayEndpointRepository` validates and persists HTTPS URLs (rejects `http://` outside debug loopback), defaults to unconfigured, and `release` sets `allowDebugLoopback = false`.
- [ ] `backend/agent-gateway` passes `ruff`, `mypy`, and `pytest` including SQLite restart-persistence tests for rate limits and daily cost caps plus structured JSON log assertions (zero prompt/token leakage).
- [ ] `feature:settings` and `feature:board` pass unit, Compose a11y, and light/dark Roborazzi tests with visually inspected baselines.
- [ ] Merged release manifest keeps exact 6 allow-listed permissions, `allowBackup="false"`, `testpdfprovider = 0`, `benchmark.seed = 0`, and zero API keys in the APK.
- [ ] 3-target matrix (`SM-M526B` + `StartupBenchmark`, `Pixel_Tablet`, `Api24_Tablet`) passes and signed `v0.10.0` is published on GitHub Releases.

## Out of scope

- `contracts/agent-tools.schema.json` `1.1` multi-page `tempPageId` draft linking (deferred to Sprint 19).
- Live Cloud Run deployment / Secret Manager / teacher OIDC accounts.
- `backend/tools/` SymPy maths solver.
- Destructive AI tools (`remove_element`, `remove_page`) or inline image generation.
- `S12-09`–`S17-09` manual checklists and `#63` hardware checks (remain separate and open).
