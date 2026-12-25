# Sprint 18: Autopilot v2 (`v0.10.0`)

Tasks for the approved spec [docs/specs/autopilot-v2.md](../../specs/autopilot-v2.md) and [ADR 0018](../../adr/0018-ai-group-undo-redo-and-attribution.md).
Status: **Approved by the product owner, 2026-12-26.**

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1 | `S18-01`: `ADR 0018`, `autopilot-v2` spec, `docs/tasks/sprint-18/README.md`, add `ADR 0017` + `ADR 0018` links to `docs/architecture.md` | A0 / A9 | Approved |
| 2 | `S18-02`: `core:model` + `core:domain` + `core:testing`: grouped `Author.Ai` Undo/Redo, derived `aiAuthoredElementIds` in `UndoRedoHistory.Snapshot`, `groupId` in `AcceptAiDraftUseCase`, `GatewayEndpointRepository` port + fake | A0 | S18-01 |
| 2 | `S18-03`: `core:network` + `core:data`: DataStore-backed `GatewayEndpointRepository` + dynamic `GatewayConfig` resolution (HTTPS enforced outside debug loopback) | A6 / A9 | S18-01 |
| 2 | `S18-04`: `backend/agent-gateway/`: SQLite-backed `RateLimiter` & `DailyCostTracker` (`GATEWAY_STATE_DB` + Compose volume), structured JSON logs (no prompts/tokens/keys), tests | A4 / A8 / A9 | S18-01 |
| 3 | `S18-05`: `feature:settings` + `feature:autopilot`: optional `"Autopilot gateway URL"` editor + clear button in Settings (HTTPS validation, light/dark Roborazzi + a11y) + `"Open Settings"` action on Autopilot offline banner | A5 / A1 | S18-02, S18-03 |
| 3 | `S18-06`: `core:designsystem` / `core:ui` / `feature:board`: subtle `"AI"` attribution badge + TalkBack label on elements in `aiAuthoredElementIds` + unit/a11y/Roborazzi baselines | A5 / A1 | S18-02 |
| 4 | `S18-07`: `app/` wiring (`Autopilot` → `Settings`, `BuildConfig.DEBUG` loopback binding), `threat-model.md` sync, AI Undo/Redo + badge E2E test, 3-target matrix (`SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` hardware GPU, `Api24_Tablet`), manifest/secret audit, `sprint-18-review.md` | A0 / A7 / A9 | S18-04, S18-05, S18-06 |
| 5 | `S18-08`: `S18-08-results.md` (`PENDING MANUAL`), bump to `0.10.0` (`versionCode = 9`), signed GitHub Release `v0.10.0` | A7 / A8 | S18-07 |

## Rules

- `contracts/canvas-ops.schema.json` remains `1.6`; `contracts/agent-tools.schema.json` remains `1.0`; zero Room schema migrations.
- Exact 6 allow-listed release permissions (`ADR 0015` + `ADR 0016`), `android:allowBackup="false"`, `testpdfprovider = 0`, zero API keys or Gemini SDKs in the APK.
- `allowDebugLoopback` is strictly bound to `BuildConfig.DEBUG` (`false` in release).
- `S12-09`–`S17-09` manual checklists and `#63` hardware checks remain separate and open.
