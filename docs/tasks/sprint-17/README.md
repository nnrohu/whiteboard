# Sprint 17: Autopilot v1 (`v0.9.0`)

Tasks for the approved spec [docs/specs/autopilot-v1.md](../../specs/autopilot-v1.md) and [ADR 0017](../../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md).
Status: **Approved by the product owner, 2026-12-25.**

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1 | `S17-01`: `ADR 0017`, `autopilot-v1` spec, `contracts/agent-tools.schema.json` `1.0` + fixtures + `AgentToolsSchemaTest` | A0 / A4 / A9 | Approved |
| 1 | `S17-00`: E2E menu helper fast-path (eliminate 45 s scroll-before-menu loops in `BoardArrangeMenuE2eHelpers` / `BoardInsertMenuE2eHelpers`) | A7 | Approved |
| 1 | `S17-02`: `core:domain` + `core:testing`: `AiProvider`, `GenerateLessonPlanUseCase`, `AcceptAiDraftUseCase`, `FakeAiProvider` | A0 | S17-01 |
| 2 | `S17-03`: `backend/agent-gateway/` (FastAPI, `google-genai`, beta JWT, rate limit, `$1/day` cap, SSE, contract tests, Docker/Compose, CI job) | A4 / A8 / A9 | S17-01 |
| 2 | `S17-04`: `core:network` (Ktor `3.6.3` OkHttp, TLS guard, `GatewayClient`, `KeystoreTokenStore`, `MockEngine` tests) | A6 / A9 | S17-01 |
| 3 | `S17-05`: `core:ai` (`GatewayAiProvider`, sanitized snapshot, strict tool validation, `Author.Ai` `CanvasOp` mapping) | A4 / A9 | S17-02, S17-04 |
| 3 | `S17-06`: `feature:autopilot` (stateless UI, draft preview, `Accept & apply` / `Discard`, offline state, light/dark Roborazzi + a11y) | A5 / A1 | S17-02 |
| 4 | `S17-07`: `app/` + `feature:board` route wiring + security/Play docs sync (`threat-model.md`, `teacher-beta-checklist.md`, `play-store-listing.md`) | A0 / A5 / A9 | S17-05, S17-06 |
| 5 | `S17-08`: `OfflineV9AutopilotE2eTest`, 3-target matrix (`SM-M526B` + `StartupBenchmark`, `Pixel_Tablet`, `Api24_Tablet`), manifest/secret audit, `sprint-17-review.md` | A7 / A9 | S17-00, S17-03, S17-07 |
| 6 | `S17-09`: `S17-09-results.md` (`PENDING MANUAL`) + bump to `0.9.0` (`versionCode = 8`) + signed GitHub Release `v0.9.0` | A7 / A8 | S17-08 |

## Rules

- Zero cloud API keys or Gemini SDKs inside the Android APK (`ADR 0003`).
- Exact 6 allow-listed release permissions (`ADR 0015` + `ADR 0016`), `android:allowBackup="false"`, `testpdfprovider = 0`.
- `contracts/canvas-ops.schema.json` remains `1.6`; zero Room schema migrations.
- `S12-09`–`S16-08` manual checklists and `#63` hardware checks remain separate and open.
