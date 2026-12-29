# Sprint 23 — Interactive Geometry Toolbox, Math Solver v2 & Reliability (`v0.15.0`)

- Status: **Approved by the product owner, 2026-12-29 (`G+B+C`)**
- Owner: product owner (drafted by A0 / A4 / A5 / A7 / A8 / A9 / A10)
- Sprint: 23 (targeting signed **`v0.15.0`**, `versionCode = 14`)
- Governing ADRs: [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0003](../adr/0003-ai-only-via-backend.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md), [ADR 0020](../adr/0020-sympy-math-solver-and-backend-tools.md), [ADR 0021](../adr/0021-default-beta-gateway-and-health-check.md)
- `canvas-ops` contract: **no change** (`1.6`).
- `agent-tools` contract: **no change** (`1.1`).
- Room schema: **no migrations**.
- Android permissions: **no change** (exact 6 allow-listed permissions from ADR 0015 & ADR 0016).
- New Android dependencies: **none**.

## User goal

1. **Interactive Geometry Toolbox (G — 100% offline):** Give teachers physical-style drafting tools that float over the `1600×900` board (scaling cleanly with zoom/pan) and commit every drawn mark as ordinary undoable `CanvasOp` items (`AddStroke`, `Element.Shape`, `Element.Text`):
   - **Ruler:** drag to move, rotate handle (gentle snap near `0° / 15° / 45° / 90°`), live metric tick marks, and one-tap **`Draw edge`** committing a crisp `ShapeKind.LINE`.
   - **Protractor (`180°`) & Perigon (`360°`):** toggle half-circle (`0°–180°`) vs full-circle (`0°–360°`), drag pivot onto any vertex, drag angle arm with live degree readout (`1°` resolution, optional `5°` snap), and **`Stamp angle`** committing 2 rays (`LINE`) + arc stroke + degree label (`Element.Text`, e.g. `"60°"`) in **one undoable `GroupId`**.
   - **Compass:** drag needle pivot to center, drag pencil arm to adjust radius (live readout) and start angle, sweep knob to draw partial arc (`AddStroke`) or full `360°` circle (`ShapeKind.ELLIPSE`), clamped inside `1600×900`.
2. **Math Solver v2 & Autopilot Handoff (B):**
   - Add AST-whitelisted **`factor`** and **`expand`** operations to `backend/tools/` (`chalkmate-tools`) and expose them in `POST /v1/tools/math/solve` + `Equation` dialog chips (`ruff`, `mypy` strict, `pytest` green; deployed live to `https://3.6.120.164.sslip.io` without touching `sarkariai-*`).
   - Add **`Use as input`** (replaces the Equation input with the solved result so teachers can chain `Simplify -> Factor -> Solve`) and **`Ask Autopilot to explain`** (navigates to `Autopilot` with a pre-filled explanation prompt — **zero auto-send**).
3. **Reliability & Test Stability (C):**
   - Replace fixed `100 ms` sleeps in `InkPresentSurfaceTest.kt` (`quickMarkup...` / `laserTrail...`) with bounded polling to eliminate API 24 cold-frame flakes.
   - Harden `MainActivityUiConfigurationTest` OEM theme-switch recreation wait (seen timing out at `10 s` on `vivo I2404`, Android 16).

## Acceptance criteria

- [ ] Pure-Kotlin geometry models & math helpers in `core:domain` cover ruler endpoints/snap, protractor `0°–180°` / perigon `0°–360°` angle delta & arc sampling, compass partial-arc sampling & full-circle `Bounds` clamping (`1600×900`), with deterministic unit tests.
- [ ] `core:ink` renders interactive ephemeral **Ruler**, **Protractor (`180°`)**, **Perigon (`360°`)**, and **Compass** overlays transforming accurately with `Viewport` zoom/pan, supporting move/rotate/radius/sweep handles without writing ops while adjusting tools.
- [ ] `feature:board` exposes a **"Geometry Box"** toggle inside `Shapes` (and compact `"Insert"` menu) opening a floating tray (`Ruler`, `Protractor 180°`, `Perigon 360°`, `Compass`, `Snap 5°`, tool action button, `Close`; `>= 48 dp` touch targets, theme tokens, TalkBack descriptions), committing marks in **one undoable `GroupId`**.
- [ ] `backend/tools/` (`chalkmate-tools`) and `backend/agent-gateway/` support `factor` and `expand` safely via AST whitelist (zero `eval()`/`sympify()`, zero raw math expression logging); deployed live to Lightsail cleanly.
- [ ] `Equation` dialog supports `Factor` & `Expand` chips, **`Use as input`**, and **`Ask Autopilot to explain`** (pre-fills `Autopilot` prompt without sending).
- [ ] `InkPresentSurfaceTest` contains zero fixed `100 ms` sleeps for pixel assertions; `MainActivityUiConfigurationTest` reliably handles slower OEM theme-switch recreation.
- [ ] Light/dark Roborazzi + accessibility tests, `OfflineV14GeometryToolboxE2eTest`, multi-target instrumentation matrices (`Pixel_Tablet`, `Api24_Tablet`, + physical device if attached), release APK/manifest/secret/SymPy audit, and signed `v0.15.0` (`versionCode = 14`) GitHub Release all pass.

## Out of scope

- Set Square (`45°/30°–60°`) — kept for a future follow-up so v1 stays focused and clean.
- Play Store listing, privacy-policy hosting, screenshots/feature graphic, and marketing kit (paused by product owner).
- Changing `canvas-ops` (`1.6`), `agent-tools` (`1.1`), or Room schema.
- Touching `sarkariai-worker.service` / `sarkariai-agy-runner.service` on Lightsail.
