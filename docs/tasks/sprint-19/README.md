# Sprint 19: Autopilot v3 (`v0.11.0`)

Tasks for the approved spec [docs/specs/autopilot-v3.md](../../specs/autopilot-v3.md) and [ADR 0019](../../adr/0019-agent-tools-1-1-temp-page-id-and-draft-selection.md).
Status: **Approved by the product owner, 2026-12-26.**

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1 | `S19-01`: `ADR 0019`, `autopilot-v3` spec, `docs/tasks/sprint-19/README.md`, update `docs/adr/README.md` (`ADR 0018` + `ADR 0019`) and `docs/architecture.md` | A0 / A9 | Approved |
| 2 | `S19-02`: `contracts/agent-tools.schema.json` `1.1` (`tempPageId`, `pageRef`, `1.0` strictness) + valid/invalid fixtures + `AgentToolsSchemaTest` + `contracts/README.md` | A0 / A4 | S19-01 |
| 3 | `S19-03`: `core:domain` + `core:ai` + `core:testing`: `TempPageId`, `AiPageTarget`, `selectedToolCallIds` & `tempPageId` resolution in `AcceptAiDraftUseCase`, `1.1` parsing/validation in `AgentToolCallParser` + `GatewayAiProvider` | A0 / A4 | S19-02 |
| 3 | `S19-04`: `backend/agent-gateway/`: `1.1` multi-page `MockLlmProvider` + `GeminiLlmProvider` tool schema/prompt, `validate_draft_page_refs`, `GEMINI_REQUEST_TIMEOUT_SECONDS` guard, `ruff`/`mypy`/`pytest` | A4 / A9 | S19-02 |
| 4 | `S19-05`: `feature:autopilot`: page-grouped preview cards, per-item selection checkboxes with `create_page` cascade, selected-count `Accept & apply`, light/dark Roborazzi + a11y | A5 / A1 | S19-03 |
| 5 | `S19-06`: Sync `teacher-beta-checklist.md`, `play-store-listing.md`, `threat-model.md`, and add `OfflineV11AutopilotMultiPageE2eTest` | A7 / A9 / A10 | S19-04, S19-05 |
| 6 | `S19-07`: 3-target matrix (`SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` hardware GPU, `Api24_Tablet`), release/manifest/secret audit, `sprint-19-review.md` | A0 / A7 / A9 | S19-06 |
| 7 | `S19-08`: `S19-08-results.md` (`PENDING MANUAL`), bump to `0.11.0` (`versionCode = 10`), signed GitHub Release `v0.11.0` | A7 / A8 | S19-07 |

## Rules

- `contracts/canvas-ops.schema.json` remains `1.6`; `contracts/agent-tools.schema.json` bumps additively to `1.1`; zero Room schema migrations.
- Exact 6 allow-listed release permissions (`ADR 0015` + `ADR 0016`), `android:allowBackup="false"`, `testpdfprovider = 0`, zero API keys or GenAI SDKs in the APK.
- `S12-09`–`S18-08` manual checklists and `#63` hardware checks remain separate and open.
