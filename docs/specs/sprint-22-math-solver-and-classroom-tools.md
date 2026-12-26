# Sprint 22 — Live SymPy Math Solver & Offline Classroom Teaching Tools (`v0.14.0`)

- Status: **Approved by the product owner, 2026-12-26 (`a+c`)**
- Owner: product owner (drafted by A0 / A4 / A5 / A7 / A8 / A9 / A10)
- Sprint: 22 (targeting signed **`v0.14.0`**, `versionCode = 13`)
- Governing ADRs: [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0003](../adr/0003-ai-only-via-backend.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md), [ADR 0020](../adr/0020-sympy-math-solver-and-backend-tools.md), [ADR 0021](../adr/0021-default-beta-gateway-and-health-check.md)
- `canvas-ops` contract: **no change** (`1.6`).
- `agent-tools` contract: **no change** (`1.1`).
- Room schema: **no migrations**.
- Android permissions: **no change** (exact 6 allow-listed permissions from ADR 0015 & ADR 0016).
- New dependencies: **none**.

## User goal

1. **Live SymPy Math Solver (A):** Connect the pure-Kotlin `MathSolver` port to `POST /v1/tools/math/solve` (`https://3.6.120.164.sslip.io` or custom/cleared gateway), add a **`Solve / Simplify`** step-by-step workflow inside the **Equation dialog** inserting undoable `CanvasOp` items, and wire deterministic `chalkmate-tools` verification into `GeminiLlmProvider` (`backend/agent-gateway/`).
2. **Everyday Offline Classroom Tools (C):** Add **100% offline** teaching tools that require zero network:
   - **Math & Science Diagram inserts** (`Coordinate axes`, `Number line`, `3×3 Table`) inserted as editable `CanvasOp` shape/text elements in one undoable batch.
   - **Angle-snap drawing** (`0° / 15° / 45° / 90°` increments) for `LINE` and `ARROW` shapes while dragging.
   - **Page quick-search / filter** inside the `"Pages"` sheet so teachers can jump across large (e.g. 20-page PDF) decks by title or text content.

## Acceptance criteria

- [ ] `KtorMathSolver` (`core:network`) implements `MathSolver` against `POST /v1/tools/math/solve` reusing beta JWT auth, HTTPS enforcement, `10 s` timeout, and clean offline error handling when gateway is cleared; bound in `app`.
- [ ] `GeminiLlmProvider` (`backend/agent-gateway/`) supports deterministic SymPy math verification via `chalkmate-tools` without logging raw math expressions (`ruff`, `mypy` strict, `pytest` green; live Lightsail deploy verified without touching `sarkariai-*`).
- [ ] Equation dialog (`feature:board`) offers **`Solve / Simplify`** with operation selector (`Solve`, `Simplify`, `Evaluate`, `Differentiate`, `Integrate`), deterministic result + step preview, offline error feedback, and one-step undoable insert (`CanvasOp` equation/text elements).
- [ ] `Insert -> Diagrams` (`feature:board` + pure-Kotlin `core:domain` generator) inserts `Coordinate axes`, `Number line`, and `3×3 Table` using existing `add_shape` / `add_text` ops (`canvas-ops` `1.6`), undoable in a single step.
- [ ] `LINE` / `ARROW` drag previews and commits snap cleanly near `0° / 15° / 45° / 90°` multiples with unit tests covering snap hysteresis/angles.
- [ ] `"Pages"` sheet includes a search/filter field matching page number, title, and on-page text/equation content with empty-match state and `>= 48 dp` clear button.
- [ ] New unit tests, light/dark Roborazzi + accessibility tests, `OfflineV13MathSolverAndToolsE2eTest`, 3-target matrices (`Pixel_Tablet`, `SM-M526B`, `Api24_Tablet`), release APK/manifest/secret/SymPy audit, and signed `v0.14.0` (`versionCode = 13`) GitHub Release all pass.

## Out of scope

- Play Store listing, privacy-policy hosting, screenshots/feature graphic, and marketing kit (paused by product owner).
- Changing `canvas-ops` (`1.6`), `agent-tools` (`1.1`), or Room schema.
- Touching `sarkariai-worker.service` / `sarkariai-agy-runner.service` on Lightsail.
- `InkPresentSurfaceTest` sleep cleanup (deferred from Sprint 21; not in `a+c`).
