# Autopilot v3 — Multi-page Draft Linking & Per-Item Review (`v0.11.0`)

- Status: **Approved by the product owner, 2026-12-26**
- Owner: product owner (drafted by A0 / A4 / A5 / A9)
- Sprint: 19 (targeting signed **`v0.11.0`**, `versionCode = 10`)
- Governing ADRs: [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0003](../adr/0003-ai-only-via-backend.md), [ADR 0008](../adr/0008-op-groups-and-canvas-ops-1-1.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md), [ADR 0018](../adr/0018-ai-group-undo-redo-and-attribution.md), [ADR 0019](../adr/0019-agent-tools-1-1-temp-page-id-and-draft-selection.md)
- `canvas-ops` contract: **no change** (`1.6`).
- `agent-tools` contract: **`1.1`** (additive, backward-compatible with `1.0`).
- Room schema: **no migrations**.
- Permissions: **no change** (exact 6 allow-listed permissions from ADR 0015 & ADR 0016).

## User goal

Teachers can ask Autopilot to plan a multi-page lesson where newly proposed pages are immediately populated with backgrounds, titles, text, shapes, and equations in the same reviewed draft. On the review screen, proposed changes are grouped by target page (`Page 1`, `"New page: …"`), and teachers can toggle individual pages or items off before tapping **`Accept & apply`**.

## Detailed requirements

1. **`agent-tools` `1.1` contract (`contracts/`):**
   - Update `contracts/agent-tools.schema.json` with `schemaVersion` `"1.0" | "1.1"`, `$defs/tempPageId`, `$defs/pageRef`, and conditional enforcement so `"1.0"` rejects `tempPageId` / `tmp_` refs while `"1.1"` allows them.
   - Add valid and invalid fixtures under `contracts/fixtures/agent-tools/` and cover them in `AgentToolsSchemaTest` and backend `pytest`.
2. **Domain & AI parser (`core:domain` + `core:ai` + `core:testing`):**
   - Add `TempPageId` and `AiPageTarget` (`Existing` / `Temp`) in `core:domain`, preserving strict `PageId` in `core:model`.
   - Extend `AcceptAiDraftUseCase` with optional `selectedToolCallIds: Set<String>? = null`, resolving `TempPageId` → minted `PageId` sequentially inside one atomic `OpLogWriter.appendAll(ops)` call while rejecting duplicate, forward, or dangling references before writing anything.
   - Update `AgentToolCallParser` and `GatewayAiProvider` (`core:ai`) to validate and parse both `1.0` and `1.1` envelopes strictly and reject invalid/forward/duplicate `tempPageId` sequences fail-closed.
3. **Gateway multi-page support & timeout guard (`backend/agent-gateway/`):**
   - Update `MockLlmProvider` to emit a valid multi-page `1.1` draft (e.g. populating an existing page + creating a new `tmp_` page with notes and equation) when prompted for multi-page lessons or by default alongside `1.0` single-page behavior.
   - Update `GeminiLlmProvider` tool declarations and system prompt to document optional `tempPageId` on `create_page` and `tmp_` references, and enforce `GEMINI_REQUEST_TIMEOUT_SECONDS` (default e.g. `45s`) so stalled models emit SSE `error` (`timeout`) promptly instead of hanging.
   - Add cross-call `validate_draft_page_refs` validation in `schema_validator.py` / `app.py` and cover in `tests/test_gateway.py`.
4. **Autopilot grouped review UI (`feature:autopilot`):**
   - Group draft preview cards by target page (existing page label vs `"New page: <title>"` / `"New page (<background>)"`).
   - Add accessible `>= 48 dp` checkboxes to toggle individual tool calls on/off; unchecking a `create_page` automatically unchecks and disables its dependent `tmp_` items; disable **`Accept & apply`** when 0 items are selected.
   - Update `AutopilotScreen` Roborazzi baselines (light + dark), Compose a11y checks, and `AutopilotViewModelTest`.
5. **Release doc sync, security note & E2E (`docs/`, `e2e/`):**
   - Sync `docs/release/teacher-beta-checklist.md` and `docs/release/play-store-listing.md` from `v0.9.0` → `v0.11.0`.
   - Record `agent-tools` `1.1` / `tempPageId` and gateway timeout guard in `docs/security/threat-model.md`.
   - Add `OfflineV11AutopilotMultiPageE2eTest` verifying a multi-page `1.1` loopback SSE mock gateway → grouped preview → uncheck one item → `Accept & apply` → new page created with expected items and excluded item absent → force-stop persistence.
6. **Verification & release (`v0.11.0`, `versionCode = 10`):**
   - Pass 3-target matrix (`SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` hardware GPU, `Api24_Tablet`), release/manifest/secret audit, `sprint-19-review.md`, `S19-08-results.md` (`PENDING MANUAL`), and signed GitHub Release `v0.11.0`.

## Acceptance criteria

- [ ] `contracts/agent-tools.schema.json` `1.1` passes `:contracts:test` with all existing `1.0` fixtures unchanged plus new `1.1` valid/invalid fixtures (including rejecting `tempPageId` inside `1.0`).
- [ ] `AcceptAiDraftUseCase` resolves `tempPageId` to minted `PageId`s in one atomic commit, applies `selectedToolCallIds` filtering, preserves per-page `groupId` Undo/Redo, and fails closed on duplicate/forward/dangling refs.
- [ ] `backend/agent-gateway` passes `ruff`, `mypy`, and `pytest` including multi-page `1.1` validation and timeout-error tests.
- [ ] `feature:autopilot` groups items by target page, cascades `create_page` uncheck to dependent items, updates button count/disabled state, and passes unit, a11y, and light/dark Roborazzi checks.
- [ ] `docs/release/teacher-beta-checklist.md`, `docs/release/play-store-listing.md`, and `docs/security/threat-model.md` match `v0.11.0`.
- [ ] 3-target matrix + `StartupBenchmark` + release/secret/manifest audit pass and signed `v0.11.0` is published on GitHub Releases.

## Out of scope

- Live Cloud Run deployment / Secret Manager / teacher OIDC accounts.
- `backend/tools/` SymPy maths solver.
- Destructive AI tools (`remove_element`, `remove_page`) or inline image generation.
- `S12-09`–`S18-08` manual checklists and `#63` hardware checks (remain separate and open).
