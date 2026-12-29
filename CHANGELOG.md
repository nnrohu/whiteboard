# Changelog

All notable changes to Chalkmate are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project intends to adhere to [Semantic Versioning](https://semver.org/spec/v2.0.0.html) once `1.0.0` is tagged.

## [Unreleased]

## [0.16.0] - 2026-12-29

### Added
- **Set Square in offline Geometry Box (`S24-04`–`S24-06`):**
  - Pure-Kotlin `SetSquarePreset` (`45°–45°–90°` & `30°–60°–90°`), `SetSquareState`, `SetSquareMath`, and `CommitGeometryUseCase.commitSetSquareTriangle` (3 edges + 3 angle labels in one undoable `GroupId` clamped inside `1600×900`).
  - Interactive `SetSquareOverlayMath` / `drawSetSquareOverlay` wired into `InkGeometryOverlay`, `app/BoardInkSurfaceMapping.kt`, and `BoardGeometryBox` (`Set Square`, `45°`, `30°–60°`, `Stamp triangle`, `>= 48 dp`).
- **Lasso Flip Horizontal & Vertical (`S24-07`):**
  - Pure-Kotlin `FlipAxis`, `canFlipSelection`, and `FlipSelectionUseCase` mirroring `Element.Stroke` points or reflecting multi-element positions in one undoable `GroupId` under `canvas-ops` `1.6` without mirroring lone `Text`/`Equation`/`Image`/`Shape`.
  - Wired into wide tablet lasso bars (`Flip H` / `Flip V`) and compact phone `Arrange` dropdown menu (`Flip horizontally` / `Flip vertically`) with TalkBack `stateDescription` when disabled.
- **Offline Formula Reference Library (`S24-08`–`S24-09`):**
  - Curated pure-Kotlin `FormulaLibrary` catalog of **110** cards (`47` Mathematics, `33` Physics, `30` Chemistry) validated against `backend/tools/` SymPy allow-listed symbols and functions.
  - Searchable, subject-filtered `FormulaLibraryDialog` launched from `EquationElementDialog` (`Formulas`) with serif `EquationFormatter` preview, `Insert formula`, and non-auto-sending `Solve with SymPy` pre-fill.
- **Expanded Offline Classroom Diagrams (`S24-10`–`S24-11`):**
  - Expanded `ClassroomDiagramKind` from 3 to **15** editable templates across `MATH`, `ORGANIZERS`, and `SCIENCE` (adding `4-quadrant grid`, `2-circle Venn`, `3-circle Venn`, `Right triangle`, `Labeled circle (r/d)`, `Flowchart starter`, `T-chart`, `Timeline`, `4×4 Table`, `Bar chart frame`, `Bohr atom starter`, `Simple circuit frame`).
  - Kept the 3 quick favorites directly in `Shapes` and added categorized `ClassroomDiagramsDialog` via `"More diagrams…"`.
- **`OfflineV15StemLibraryAndSetSquareE2eTest` (`S24-12`)** covering `Set Square` stamp/undo, Lasso `Flip H`/`Flip V` undo, loopback `FormulaLibrary` pre-fill (zero `/v1/tools/math/solve` auto-send) + insert/undo, and `More diagrams…` `Science` filter (`Bohr atom starter`) + undo.

### Changed
- **Ops & code hygiene (`S24-02`, `S24-03`):** bounded `15 s` `/healthz` retry loop in `backend/agent-gateway/deploy/deploy-lightsail.sh`; removed `@Suppress("LongParameterList")` annotations in `core:domain` and `core:ink` using parameter objects (`ArcSamplingSpec`, `SolvedStepsInsertRequest`, `GeometryDragSample`, `AngleTicksSpec`).
- **Verification (`S24-12`):** `SM-M526B` (USB Android 13: `:core:data` `16/16`, `:core:ink` `49/49`, `:core:recognition` `1/1`, `:app` `18/18`, `OfflineV15` `1/1`), `Pixel_Tablet` (API 36: `16/16`, `49/49`, `1/1`, `18/18`, `1/1`), `Api24_Tablet` (API 24: `16/16`, `48/48`, `1/1`, `18/18`, `1/1`). Release APK: **`38,962,820 B` (`37.16 MiB`)**, exact 6 allow-listed permissions, `allowBackup="false"`, zero secrets/`mpmath`/`.py` files (`2` lowercase `sympy` DEX hits are `FormulaCard.toString()` field names).

## [0.15.0] - 2026-12-29

### Added
- **Interactive Geometry Toolbox (`S23-01`–`S23-04`, 100% offline):**
  - Pure-Kotlin models, snapping, and grouped commit use case (`GeometryToolbox.kt`, `CommitGeometryUseCase.kt` in `core:domain`) + viewport-scaled native overlay (`InkGeometryOverlay` in `core:ink`) with live metric readouts (`100 page units = 1.0 cm`):
    - **Ruler:** drag/rotate straightedge with metric ticks, gentle snap (`0°/15°/45°/90°`), live `L = cm · °` readout, and **`Draw edge`** (`Element.Stroke`).
    - **Protractor (`180°`) & Perigon (`360°`):** drag pivot & angle arm with live `θ = ° · rad · r = cm` readout and **`Stamp angle`** committing 2 rays + arc + degree label (`Element.Text`) in one undoable `GroupId`.
    - **Compass:** drag needle pivot & pencil arm with quick sweep presets (`90°`/`180°`/`360°`), live `r = cm · d = cm · C = cm` (or `r = cm · θ = ° · s = cm` for arcs) readout, committing crisp `ShapeKind.ELLIPSE` (`>= 359.5°`) or sampled arc stroke in one undoable `GroupId`.
  - Floating **Geometry Box** tray wired from `Shapes` (and compact `"Insert"` menu) via `app/BoardInkSurfaceMapping.kt` (`ADR 0007` preserved; zero `core:ink` dependency in `feature:board`).
- **Math Solver v2 & Autopilot Handoff (`S23-05`–`S23-06`):**
  - AST-whitelisted **`factor`** (`sympy.factor`) and **`expand`** (`sympy.expand`) operations added to `backend/tools/` (`chalkmate-tools`), `backend/agent-gateway/` (`POST /v1/tools/math/solve` + server-only `verify_math`, deployed live to `https://3.6.120.164.sslip.io` with zero raw expression logging), and `core:domain` `MathOperation`.
  - **`Factor`** and **`Expand`** chips in the Equation dialog, **`Use as input`** (chains results back into the LaTeX field and clears stale feedback), and **`Ask Autopilot to explain`** navigating to `ChalkmateRoute.Autopilot(boardId, pageId, initialPrompt)` with a pre-filled prompt and **zero auto-send**.
- **`OfflineV14GeometryToolboxE2eTest` (`S23-08`)** covering `Ruler`, `Perigon 360°`, `Compass` single-step undo, horizontal tray scroll `Close`, loopback `Factor`, `Use as input`, and `Ask Autopilot to explain` (asserting 0 `/v1/agent/runs` calls).

### Changed
- **Test reliability (`S23-07`):** replaced fixed `100 ms`/`80 ms` pixel-check sleeps in `InkPresentSurfaceTest` with bounded `awaitCondition` polling; extended `MainActivityUiConfigurationTest.awaitRecreation` to `20 s` with `runCatching` configuration guard for slower OEM theme switches.
- **Verification (`S23-08`):** `SM-M526B` (USB Android 13: **`142/142`** — `:core:data` `16/16`, `:core:ink` `49/49`, `:core:recognition` `1/1`, `:app` `18/18`, `:e2e` `58/58`), `Pixel_Tablet` (API 36: **`142/142`** — `16/16`, `49/49`, `1/1`, `18/18`, `58/58`), `Api24_Tablet` (API 24: `16/16`, `48/48`, `1/1`, `18/18`, `55/58` + `1/1` solo, `2` known `am kill` skips, `OfflineV14` `59.740 s`). Release APK: **`38,931,828 B`** (`+40,700 B` vs `v0.14.0`), exact 6 allow-listed permissions (`status: OK`), `allowBackup="false"`, `FORBIDDEN_HITS = {}`.

## [0.14.0] - 2026-12-29

### Added
- **Live SymPy math solver end-to-end (`S22-02`–`S22-04`, [ADR 0020](docs/adr/0020-sympy-math-solver-and-backend-tools.md)):**
  - `KtorGatewayMathClient` (`core:network`) + Hilt `MathSolver` adapter (`app`) calling `POST /v1/tools/math/solve` with beta JWT auth, single HTTP `401` refresh retry, `10 s` timeout, FastAPI `detail` error parsing, and zero HTTP when cleared.
  - Bounded 1-turn server-side `verify_math` tool loop inside `GeminiLlmProvider` (`backend/agent-gateway/`, `MAX_VERIFY_MATH_CALLS = 4`, never forwarded to clients, zero raw expression logging), deployed live to `https://3.6.120.164.sslip.io` without touching `sarkariai-*`.
  - **`Solve / Simplify`** section in the **Equation dialog** (`feature:board`, `InsertSolvedStepsUseCase` in `core:domain`) supporting `Solve`, `Simplify`, `Evaluate`, `Differentiate`, and `Integrate` with numbered-steps preview, offline feedback, and atomic single-`GroupId` undoable insert.
- **Offline classroom teaching tools (`S22-05`–`S22-06`, `canvas-ops` `1.6`):**
  - **Diagram presets** (`Coordinate axes`, `Number line`, `3×3 Table`) inside `Shapes`, inserted as editable `add_shape`/`add_text` ops sharing one undoable `GroupId` (`InsertClassroomDiagramUseCase`).
  - **`LINE` / `ARROW` angle snapping** (`ShapeAngleSnap` in `core:ink`) snapping drag previews and commits within `±5.5°` of `0°/±15°/±45°/±90°/±135°/±165°/±180°` (length `>= 6.0`).
  - **Expandable `"Pages"` quick-search** (`BoardPageSearch` in `feature:board`) matching 1-based page number, `"page N"`, title, `Element.Text.text`, and `Element.Equation.latex`, with empty-match state, `>= 48 dp` clear button, and calm tap-to-expand trigger preventing API 24 autofocus / `Back`-swallow (`#342`).
- **`OfflineV13MathSolverAndToolsE2eTest`** covering loopback SymPy solve + single-step undo, `Coordinate axes` insert + single-step undo, and `"Pages"` quick-search/clear.

### Fixed
- **`Pages` sheet API 24 Back-press regression (`#342`):** replaced the always-mounted `OutlinedTextField` with a calm clickable `"Search pages"` trigger (`PageSearchTrigger` using `ChalkmateIcons.Search`) that expands on tap and collapses on `Clear page search`, fixing `TeachingElementsE2eTest#reorderPagesPersistsAcrossForceStopAndSupportsUndo` on Android 7.0.

### Changed
- **Verification (`S22-07`):** `Pixel_Tablet` (API 36: `16/16`, `49/49`, `1/1`, `18/18`, `57/57` + `#342` targeted `2/2`), `Api24_Tablet` (API 24: `16/16`, `48/48`, `1/1`, `18/18`, `54/57` with `2` known `am kill` skips + `#342` fix targeted `2/2`), `vivo I2404` (wireless Android 16: live 4G `Solve with SymPy` `2*x+5=17` -> `Result: x = 6` in **`2 s`**, `:core:data` `16/16`, `:core:ink` `49/49`, `:app` `17/18`; `:core:recognition` GMS stall & `:e2e` wireless drop recorded honestly in `sprint-22-review.md`). Release APK: **`38,891,128 B`** (`+23,504 B` vs `v0.13.0`), exact 6 allow-listed permissions (`status: OK`), `allowBackup="false"`, zero secret/GenAI/SymPy hits.

## [0.13.0] - 2026-12-26

### Added
- **Built-in beta Autopilot gateway default with persistent opt-out** ([ADR 0021](docs/adr/0021-default-beta-gateway-and-health-check.md)): pre-configures `https://3.6.120.164.sslip.io` (AWS Lightsail `ap-south-1`, Caddy Let's Encrypt HTTPS) via `GatewayDefaultEndpoint` (`core:network` + `app`), with **zero auto-send** on launch/draw/browse and an empty-string sentinel (`""`) in `DataStoreGatewayEndpointRepository` so tapping **`Clear`** stays offline across restarts.
- **`Test connection` health check in `Settings -> Autopilot AI`:** added `GatewayHealthChecker` (`core:domain`), `FakeGatewayHealthChecker` (`core:testing`), `KtorGatewayHealthClient` (`core:network`, `GET /healthz`, `10 s` timeout, HTTPS enforced), and `FlowRow` action row (`Save URL`, `Test connection`, `Clear`, `>= 48 dp` targets, polite live-region status `"Connected · <provider> · v<schemaVersion>"`, unit/a11y/light+dark Roborazzi tests).
- **Lightsail ops hardening (`backend/agent-gateway/deploy/`):** committed `Caddyfile.lightsail` (HSTS, `nosniff`, `-Server`, unbuffered SSE, `404` scanner blocks for `/.env*`, `/.ssh*`, `/.git*`, `*.php`, `*.sql`), `chalkmate-gateway.service`, `backup-gateway-state.sh` (daily `03:17 UTC` online SQLite WAL backups, 14-day retention, `0700`/`0600`), `healthcheck.sh`, and `deploy-lightsail.sh` (co-hosted cleanly without touching `sarkariai-*`).
- **`docs/release/play-v1-readiness-checklist.md`** capturing custom domain migration off `sslip.io`, dedicated host/rate-limit scaling, backup restore drill, Play Console assets/forms, and manual/hardware gates.

### Changed
- **E2E tests (`OfflineV9`–`V12`):** `OfflineV9` verifies the built-in default URL pre-fills and persistent `Clear` returns `Autopilot` to offline mode across force-stop; `OfflineV10`–`V12` open `Settings` via the board toolbar and clear before entering loopback mock URLs.
- **Security & release docs synced to `v0.13.0`:** updated `docs/security/threat-model.md`, `docs/release/play-store-listing.md`, `docs/release/teacher-beta-checklist.md`, `docs/release/play-internal-testing-guide.md`, and `docs/release/play-store-assets.md`.
- **Verification (`S21-06`):** `Pixel_Tablet` (`16/16`, `49/49`, `1/1`, `18/18`, `56/56`), `SM-M526B` (`16/16`, `49/49`, `1/1`, `18/18`, `56/56` + live `Test connection` -> `Connected · gemini · v1.1`), `Api24_Tablet` (`16/16`, `47/48` + solo `1/1`, `1/1`, `18/18`, `53/56` + solo `1/1`). Release APK: **`38,867,624 B`** (`+1,344 B` vs `v0.12.0`), exact 6 allow-listed permissions (`status: OK`), `allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider = none`, zero secret/GenAI/SymPy hits.

## [0.12.0] - 2026-12-26

### Added
- **`backend/tools/` (`chalkmate-tools`) deterministic SymPy math solver** ([ADR 0020](docs/adr/0020-sympy-math-solver-and-backend-tools.md)): AST-whitelisted parser (zero `eval()` / `sympy.sympify()`, `MAX_EXPRESSION_LENGTH = 200`, `MAX_AST_NODES = 64`, `MAX_EXPONENT = 12`) using `sympy==1.14.0` (BSD-3-Clause) supporting `evaluate`, `simplify`, `solve`, `differentiate`, and `integrate` with LaTeX and step strings (`pytest` `20/20`, `ruff` 0 errors, `mypy` strict 0 issues), wired into `CI/Backend`.
- **Gateway math endpoint (`backend/agent-gateway/`):** JWT-protected, rate-limited `POST /v1/tools/math/solve` with a `5 s` timeout and zero raw math expression logging, plus SymPy-verified practice equations in `MockLlmProvider` (`pytest` `15/15`, `ruff` 0 errors, `mypy` strict 0 issues) and `Dockerfile` update.
- **Pure-Kotlin `MathSolver` port (`core:domain`) + `FakeMathSolver` (`core:testing`)** matching `docs/architecture.md` and `POST /v1/tools/math/solve`.
- **Autopilot v4 teacher UX polish (`feature:autopilot` + `app`):** human-readable labels for non-active existing pages via optional `BoardReader` (`Page N` / `Page N: <title>` instead of raw `p_...`), one-tap **`Quick starters`** chips (`Concept explainer`, `Exit quiz`, `Math example`, pre-fill only), **`Regenerate`** beside **`Discard`** below a full-width **`Accept & apply`**, **`Retry`** inside error banners, and atomic jump straight to the first newly created page after `Accept & apply` (zero flash of Home).
- **`OfflineV12AutopilotPolishE2eTest`** verifying starter chip pre-fill without auto-send, `Regenerate` run count = 2, and direct jump to `Page 2 of 2`, plus updated `OfflineV11AutopilotMultiPageE2eTest` for the new-page jump.
- **Branded Chalkmate launcher & Play Store icon:** replaced the Android Studio green robot template with Chalkmate slate/chalk/amber-spark adaptive vectors (`ic_launcher_background.xml`, `ic_launcher_foreground.xml` inside `66dp` safe zone), Android 13+ themed `ic_launcher_monochrome.xml`, API 24–25 square/round WebP mipmaps, and matching `docs/release/chalkmate-icon-512.png`.
- **Play Internal Testing docs:** `docs/release/play-internal-testing-guide.md`, updated `play-store-assets.md`, `play-store-listing.md`, `teacher-beta-checklist.md`, and `docs/security/threat-model.md` (`T12`: SymPy AST-only parsing & zero raw expression logging).

### Changed
- **Baseline & Startup Profiles refreshed on `SM-M526B`** (now covering `Autopilot` → `Math example` → `Back`): `baseline-prof.txt` **`33,418`** rules (`+1,559` / `-1,014` vs `32,873`), `startup-prof.txt` **`24,180`** rules (`+266` / `-191` vs `24,105`).
- Release APK size: **`38,866,280 B`** (`+5,420 B` / `+5.3 KB` vs `v0.11.0`), exact 6 allow-listed permissions (`status: OK`), `allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider = none`, release `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`, zero secret/GenAI/SymPy hits.
- `StartupBenchmark` on `SM-M526B` (`9/9`, `36.5 °C` end temp): Home50 TTFD **`367.8 ms`** (`-86.9 ms` vs `None`), Empty `577.4 ms`, Seeded `581.9 ms` (`-63.4 ms` vs `None`), NoPageCache `1,172.8 ms` (`-72.6 ms` vs `None`), TTI `1,173.0 ms`.

## [0.11.0] - 2026-12-26

### Added
- Multi-page Autopilot v3 draft linking & per-item review ([ADR 0019](docs/adr/0019-agent-tools-1-1-temp-page-id-and-draft-selection.md), [autopilot-v3.md](docs/specs/autopilot-v3.md)): additive `contracts/agent-tools.schema.json` `1.1` introducing `tempPageId` (`^tmp_[A-Za-z0-9]{1,36}$`) and `pageRef` while keeping `1.0` backward-compatible and strictly forbidding `tempPageId`/`tmp_` in `1.0` (`canvas-ops` stays `1.6`, zero Room migrations, `core:model` `PageId` unchanged).
- `core:domain` + `core:ai`: `TempPageId`, `AiPageTarget`, optional `tempPageId` on `CreatePage`, `AcceptAiDraftUseCase(draft, selectedToolCallIds)` sequential `TempPageId` → minted `PageId` resolution with fail-closed duplicate/forward/dangling rejection, strict `1.0`/`1.1` parsing in `AgentToolCallParser`, and SSE `"timeout"` → `AiErrorKind.TIMEOUT` mapping in `GatewayAiProvider`.
- `backend/agent-gateway/`: `1.1` multi-page `MockLlmProvider` + `GeminiLlmProvider` declarations/prompt, `validate_page_ref_order`, `GEMINI_REQUEST_TIMEOUT_SECONDS` (`45.0 s` default) timeout guard, and `/healthz` `schemaVersion: "1.1"` (`pytest` `11/11`, `ruff` 0 errors, `mypy` strict 0 issues).
- `feature:autopilot`: page-grouped preview `Surface` cards (`Current page` / `New page: <title>`), `>= 48 dp` `Role.Checkbox` per-item toggles with `create_page` cascade (blocking child re-check while parent is unchecked), `<plurals>` `"Proposed changes (%1$d of %2$d selected)"` subset header, selected-count `Accept & apply`, and light/dark Roborazzi + accessibility tests.
- `OfflineV11AutopilotMultiPageE2eTest` verifying a loopback `1.1` multi-page SSE draft → grouped preview → unchecking an item (`3 of 4 selected`) → `Accept & apply` → 2 pages with `"Added by AI"` badges → force-stop persistence, plus vertical `E2eSettleHelpers.scrollDownToTextContaining` fixing API 24 landscape `Settings` scrolling in `OfflineV8E2eTest`.

### Changed
- Synced `docs/release/teacher-beta-checklist.md`, `docs/release/play-store-listing.md`, `docs/security/threat-model.md` (`T11`), `docs/adr/README.md` (`ADR 0018` + `ADR 0019`), `docs/architecture.md`, and module READMEs (`contracts`, `core:domain`, `core:ai`, `feature:autopilot`, `backend/agent-gateway`).
- Release APK size: `38,860,860 B` (`+1,824 B` / `+1.8 KB` vs `v0.10.0`), exact 6 allow-listed permissions (`status: OK`), `allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider = none`, release `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`, zero secrets or GenAI SDKs in APK.
- `StartupBenchmark` on `SM-M526B` (wireless ADB, `9/9`): Home50 TTFD **`365.2 ms`** (`-41.9 ms` vs `v0.10.0`), Empty `541.5 ms` (`-1.8 ms`), Seeded `547.2 ms` (`+13.0 ms`), NoPageCache `1,115.0 ms` (`-6.5 ms`), TTI `1,129.1 ms` (`-3.4 ms`).

## [0.10.0] - 2026-12-26

### Added
- Grouped `Author.Ai` Undo/Redo and derived element attribution ([ADR 0018](docs/adr/0018-ai-group-undo-redo-and-attribution.md), [autopilot-v2.md](docs/specs/autopilot-v2.md)): `groupContiguousAiElementAdds` assigns a shared `groupId` (`canvas-ops` `1.1`) to contiguous AI `AddElement` runs so one **Undo** / **Redo** reverts or restores an entire AI batch, while `UndoRedoHistory.Snapshot.aiAuthoredElementIds` survives undo/redo and force-stop with zero Room or contract migrations.
- Shared `AiAttributionBadge` (`core:ui`, `"AI"` / TalkBack `"Added by AI"`) rendered via non-blocking `BoardAiBadgesOverlay` (`feature:board`) over live AI-authored elements in page-to-screen coordinates.
- Optional teacher-configurable **`Autopilot AI`** gateway URL editor in `Settings` (`DataStoreGatewayEndpointRepository` + `GatewayConfigProvider` enforcing HTTPS outside debug loopback, clearing cached JWT on URL change/clear, polite live-region feedback, light/dark Roborazzi + a11y checks) and **`Open Settings`** button on `Autopilot`'s offline banner wired in `app`.
- Debug-only `app/src/debug/res/xml/network_security_config.xml` (cleartext allowed strictly for `localhost`, `127.0.0.1`, `10.0.2.2`) and `GatewayLoopbackPolicy` bound strictly to `ApplicationInfo.FLAG_DEBUGGABLE` (`false` in `release` and `benchmark`; `buildConfig = false` preserved).
- SQLite WAL–backed `SqliteRateLimiter` and `SqliteDailyCostTracker` (`GATEWAY_STATE_DB` + Compose named volume `gateway-state`) and structured single-line JSON logs with hashed device IDs (zero prompts, snapshots, raw device IDs, JWTs, or keys) in `backend/agent-gateway/` (`pytest` `9/9`).
- `OfflineV10AutopilotUndoE2eTest` verifying HTTPS rejection (`"Gateway requires HTTPS"`) and an IPv4 `127.0.0.1` loopback SSE mock gateway → draft → `Accept & apply` → `"Added by AI"` badge → single-step Undo/Redo → force-stop persistence, plus `E2eSettleHelpers.clickTextWhenSettled` for API 24 Compose `verticalScroll` stability.

### Changed
- Synced `docs/security/threat-model.md` (`T5`, `T11`, DPDP note), `docs/architecture.md` (added `ADR 0017` + `ADR 0018` links), and module READMEs (`core:domain`, `core:testing`, `core:network`, `core:data`, `core:ui`, `feature:settings`, `feature:autopilot`, `feature:board`, `app`).
- Release APK size: `38,859,036 B` (`+54,284 B` vs `v0.9.0`), exact 6 allow-listed permissions (`status: OK`), `allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider = none`, release `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`, zero secrets or GenAI SDKs in APK.
- `StartupBenchmark` on `SM-M526B` (`9/9`): Home50 TTFD `407.1 ms` (`+29.8 ms`), Empty `543.3 ms` (`+38.2 ms`), Seeded `534.2 ms` (`+40.2 ms`), NoPageCache `1,121.5 ms` (`+42.0 ms`), TTI `1,132.5 ms` (`+55.0 ms`).

## [0.9.0] - 2026-12-25

### Added
- `contracts/agent-tools.schema.json` `1.0` (Draft 2020-12 strict schema covering `create_page`, `set_page_background`, `set_page_title`, `add_text`, `add_shape`, and `add_equation` bounded to `1600×900` page units and design-token colors; zero destructive tools or raw image bytes), with 6 valid + 7 invalid shared fixtures, `AgentToolsSchemaTest`, [ADR 0017](docs/adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md), and [autopilot-v1.md](docs/specs/autopilot-v1.md).
- Pure-Kotlin Autopilot ports & use cases in `core:domain` (`AiProvider`, `AiRunRequest`, `AiBoardSnapshot`, `Board.toAiSnapshot()`, `AiToolCall`, `AiStreamEvent`, `AiErrorKind`, `AiDraft`, `GenerateLessonPlanUseCase`, `AcceptAiDraftUseCase`) and `FakeAiProvider` in `core:testing`.
- `backend/agent-gateway/` (FastAPI, Python `>=3.12` via `uv`, non-root read-only `Dockerfile` + `compose.yaml`): `GET /healthz`, `POST /v1/auth/beta-token` (short-lived HS256 JWT + sliding-window rate limit), `POST /v1/agent/run` (native FastAPI `EventSourceResponse` SSE with pre-stream auth/rate-limit/`$1.00/device/UTC day` cost cap dependency), deterministic `MockLlmProvider` (default), `GeminiLlmProvider` (`google-genai`, manual function calling), server-side Draft 2020-12 validation, and a dedicated `CI/Backend` GitHub Actions job (`ruff`, `mypy`, `pytest`).
- `core:network` Ktor `3.6.3` OkHttp client (`GatewayClient`, `GatewayConfig` enforcing HTTPS outside explicit debug loopback, single 401 refresh retry, SSE parser via `ByteReadChannel.readLine()`) and `KeystoreTokenStore` (Android Keystore AES-256-GCM + DataStore Preferences, zero deprecated `EncryptedSharedPreferences`).
- `core:ai` `GatewayAiProvider` serializing sanitized text/bounds snapshots (zero raw image bytes/asset IDs) and strictly re-validating every streamed `tool_call` before surfacing it.
- `feature:autopilot` stateless review screen (`AutopilotRoute`, `AutopilotScreen`, `AutopilotViewModel`), wired from Board's new `ChalkmateIcons.Autopilot` sparkle button via `ChalkmateRoute.Autopilot(boardId, pageId)` — calm offline/unconfigured banner by default (`baseUrl = null`), zero unreviewed board writes before explicit **`Accept & apply`**.
- `OfflineV9AutopilotE2eTest` verifying unconfigured offline UX, privacy note, disabled `Draft lesson`, and stroke preservation.

### Changed
- `S17-00` E2E menu helper fast-path (`BoardInsertMenuE2eHelpers`, `BoardArrangeMenuE2eHelpers`) eliminated ~45 s wasted container scroll loops on compact phones (`< 600 dp`) and added a 3-retry `By.desc` + `waitForIdle()` stale guard for API 24, cutting `:e2e` on `SM-M526B` from **`2,022.2 s` (`33.7 min`, 50 tests)** to **`1,182.2 s` (`19.7 min`, 52 tests)** (`-41.5%`).
- Synced `docs/security/threat-model.md` (`T11`), `docs/release/teacher-beta-checklist.md`, and `docs/release/play-store-listing.md` to `v0.9.0`.
- Release APK size: `38,804,752 B` (`+187 KB` vs `v0.8.0`), exact 6 allow-listed permissions (`status: OK`), `allowBackup="false"`, `testpdfprovider = 0`, zero secrets in APK DEX/properties.

## [0.8.0] - 2026-12-25

### Added
- Shared off-main-thread `CachedThumbnailPreview` and `LocalThumbnailDecodeDispatcher` in `core:ui`, unifying `16:9` bordered dry-page previews across Home, Board `"Pages"`, and Present `"Pages"` with zero op-log decode (`PG2`).
- Present keyboard and slide-clicker navigation (`PR4`): `ArrowRight`/`PageDown`/`Space`/`Enter` step next, `ArrowLeft`/`PageUp` step previous, `L` toggles the laser pointer, and `Escape` dismisses the `"Pages"` sheet when open or exits Present mode (without hijacking `Space`/`Enter` on focused HUD buttons).
- `Settings` `"Storage"` card displaying dry-page preview cache size (`0 B`, `KB`, `MB`) and a `>= 48 dp` `"Clear preview cache"` button (`ST4`, clearing only `cacheDir/dry_pages/` + in-memory thumbnail LRUs with polite `"Preview cache cleared"` announcement and zero board loss), plus `"Version 0.8.0 (7)"` inside `"About and privacy"` (`buildConfig = false`).
- Play Store asset inventory in `docs/release/play-store-assets.md` (`DOC2`).

### Fixed
- `PresentPageListSheet` now intercepts `Key.Escape` inside its `ModalBottomSheet` dialog window so `Escape` dismisses the open `"Pages"` sheet cleanly on API 24–36.
- `DryPageBitmapCache` now persists already-rendered `activeBitmap`s asynchronously on `ReuseCached` when `targetImageKey` arrives after `appendSync` or a `pageRevision == null` frame, so first strokes immediately populate `cacheDir/dry_pages/` without waiting for a restart.

### Changed
- Disabled Android Auto Backup (`android:allowBackup="false"`) with explicit `<exclude>` rules in `data_extraction_rules.xml` and `backup_rules.xml`, enforced by `AppManifestSecurityTest`, so boards leave the device only via explicit `.chalkmate` export (`DOC2`).
- Synced `docs/security/threat-model.md` (incl. `T10` backup hardening) and `docs/release/teacher-beta-checklist.md` to `v0.8.0` (`DOC2`).
- Profiled cold startups improved across the board on `SM-M526B`: `HomeFiftyBoardsProfile` **`356.6 ms`** (`-12.6 ms`), `EmptyBoardProfile` **`499.0 ms`** (`-66.7 ms`), `SeededBoardProfile` **`508.2 ms`** (`-74.1 ms`), `NoPageCacheProfile` **`1,079.7 ms`** (`-99.4 ms`), `TimeToInteractive` **`1,092.7 ms`** (`-62.9 ms`).

## [0.7.0] - 2026-12-25

### Added
- Compact Board `"Arrange"` dropdown menu (`LS7`) on widths `< 600 dp`, collapsing z-order (`Bring to front`, `Send to back`) and rotation (`-15°`, `+15°`, `90°`, `Reset`) behind a `>= 48 x 48 dp` layers button while keeping `Delete`/`Clear` quickly reachable (tablets keep flat inline buttons).
- Cache-only `16:9` bordered page mini-thumbnails (`PG1`) inside the `"Pages"` jump sheet via `PageThumbnailProvider` and opaque per-page dry-page cache keys (`pg_<16-hex>_`), with calm paper-background placeholders and zero op-log decode.
- Play Store listing and Data safety draft in `docs/release/play-store-listing.md` (`DOC1`).

### Changed
- Redrew `ChalkmateIcons.RotateLeft`/`RotateRight` as circular arrows with centered mini-square, visually distinct from `Undo`/`Redo` (`LS7`).
- Regenerated `baseline-prof.txt` (`32,873` rules) and `startup-prof.txt` (`24,105` rules) covering Board, `"Pages"`, Present, Share, and Home hot paths (`BP1`, dropping `coldStartupHomeFiftyBoardsProfile` TTFD to `369.2 ms` on `SM-M526B`).
- Synced `CHANGELOG.md` and `README.md` with shipped releases, exact 6 allow-listed permissions (`ADR 0015` + `ADR 0016`), and `docs/security/threat-model.md`.

## [0.6.0] - 2026-12-25

### Added
- Compact Board `"Insert"` dropdown menu (`TB2`) on widths `< 600 dp`, keeping `Stylus only` and `Undo`/`Redo` directly accessible while expanded tablets keep flat inline icons.
- Single-element rotation (`RT1`) via `-15°`, `+15°`, `90°`, and `Reset` in `LassoSelectionBar` with polite angle announcements, rotated `LassoHitTest`, consistent Board/Present/PDF/PNG rendering, and single-step Undo/Redo (zero `canvas-ops` bump).
- Offline Notes PDF export options (`PDF4`) in `Share`: **All pages** vs **Current page**, **Board title header**, and **Page numbers**.
- Shipped MASVS and DPDP threat model baseline in `docs/security/threat-model.md` (`SEC1`).

## [0.5.0] - 2026-12-25

### Added
- Offline LaTeX `Equation` blocks (`EQ1`) with live serif preview, quick-insert chips, size/colour pickers, lasso edit, and consistent Board/Present/PDF/PNG rendering.
- Home tag persistence in `.chalkmate` ZIP backups (`TB1`) validated via strict `kotlinx.serialization` `v1`/`v2` manifests.
- Immediate cold-start ML Kit `"Checking…"` state and delayed polite `"Checking language model…"` pill (`HR3`).
- Single-page streaming PDF import (`PI2`) and case-insensitive self-`FileProvider` authority rejection.

## [0.4.0] - 2026-12-25

### Added
- Opt-in on-device English and Hindi handwriting recognition (`HR1`, `HR2`) via ML Kit Digital Ink `19.0.0`, with explicit teacher-triggered pack downloads (`~20 MB` each) in `Settings`.
- Exact 6 allow-listed release permissions documented in [ADR 0015](docs/adr/0015-mlkit-digital-ink-and-network-allowlist.md) and [ADR 0016](docs/adr/0016-mlkit-workmanager-transitive-permissions.md), plus signed GitHub Releases pipeline (`.github/workflows/release.yml`).
- Geometric Ink-to-Shape snapping (`IS1`), Present focus tools (`spotlight`, `curtain`, `quick markup`), and Home board tags (`HT2`).

## [0.2.0] - 2026-12-24

### Added
- Bounded offline PDF page import/annotation (`PI1`, 20-page cap), cross-page in-memory Copy/Paste (`CP1`), and Present lesson timer.

## [0.1.0] - 2026-12-24

### Added
- Multi-module Clean Architecture Android whiteboard (`app`, `core/*`, `feature/*`, `build-logic`, `contracts`, `architecture-tests`).
- Jetpack Ink drawing (`Pen`, `Highlighter`, `Eraser`, `Stylus only`, thickness presets, light/dark themes), multi-page management (`Add`, `Delete`, `Duplicate`, `Clear`, `Reorder`, `Jump`, `Title`, backgrounds), shapes, text (incl. Devanagari), Photo Picker EXIF-stripped images with required `alt`, lasso editing/resize/z-order, Present mode (laser pointer), Settings, Notes PDF & single-page PNG share, Home thumbnails/templates/search/sort/duplicate, and `.chalkmate` backup export/import.
- Append-only Room op log (`contracts/canvas-ops.schema.json` `1.6`), dry-page PNG caching, Navigation 3 routing, Baseline Profile, Macrobenchmarks, Roborazzi screenshot tests, and UI Automator E2E tests.
