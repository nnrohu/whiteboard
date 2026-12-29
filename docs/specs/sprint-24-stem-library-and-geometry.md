# Sprint 24 — Geometry Box Finish, Offline STEM Library & Hygiene (`v0.16.0`)

- Status: **Approved by the product owner, 2026-12-29**
- Owner: product owner (drafted by A0 / A1 / A2 / A5 / A7 / A8 / A9 / A10)
- Sprint: 24 (targeting signed **`v0.16.0`**, `versionCode = 15`)
- Governing ADRs: [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0003](../adr/0003-ai-only-via-backend.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md), [ADR 0020](../adr/0020-sympy-math-solver-and-backend-tools.md), [ADR 0021](../adr/0021-default-beta-gateway-and-health-check.md)
- `canvas-ops` contract: **no change** (`1.6`).
- `agent-tools` contract: **no change** (`1.1`).
- Room schema: **no migrations**.
- Android permissions: **no change** (exact 6 allow-listed permissions from ADR 0015 & ADR 0016).
- New Android dependencies: **none**.

## User goal

1. **Complete the offline Geometry Box with Set Square (`45°` & `30°–60°`):**
   - Extend the ephemeral Geometry Box (`Ruler`, `Protractor 180°`, `Perigon 360°`, `Compass`) with a **`Set Square`** tool toggle switching between **`45°–45°–90°`** and **`30°–60°–90°`** right-triangle drafts.
   - Drag to move, drag vertex/corner knob to scale & rotate (optional `5°` / canonical angle snap), live side-length (`cm`) and interior-angle readouts, and one-tap **`Stamp triangle`** committing 3 crisp uniform-pressure `Element.Stroke` edges (or closed triangle group) plus optional angle labels in **one undoable `GroupId`** clamped inside `1600×900`.
2. **Lasso Flip (Horizontal & Vertical) under `canvas-ops` `1.6`:**
   - Add **`Flip H`** and **`Flip V`** actions to the contextual selection bar / compact `"Arrange"` menu (single-step undoable `GroupId`).
   - Because `canvas-ops` `1.6` has no `flipX`/`flipY` attribute, Flip operates strictly on existing fields:
     - `Element.Stroke`: mirrors stroke point coordinates across the selection bounding box's center axis (and negates `rotation` if non-zero).
     - Multi-element selection: reflects each element's position across the selection center axis.
     - Single `Element.Text`, `Element.Equation`, or `Element.Image`: keeps glyph/image orientation readable (does **not** mirror pixels or text backwards); Flip is disabled for a lone non-stroke, non-symmetric item with clear TalkBack explanation (true `flipX`/`flipY` requires a future `canvas-ops` `1.7` ADR).
3. **Offline Formula Reference Library (~100–150 curated cards):**
   - Ship a transparent, human-readable, versioned pure-Kotlin catalog of teacher-verified formulas spanning **Mathematics** (algebra, geometry, trig, calculus, stats), **Physics** (mechanics, electricity, waves/optics), and **Chemistry** (stoichiometry, gas laws, atomic/equilibrium basics) — zero opaque/encrypted blobs, zero network, zero ads.
   - Accessible from the board toolbar (`Equation` / `Formulas` entry and compact `"Insert"` menu) via a searchable, category-filtered bottom sheet showing live offline LaTeX preview (`EquationFormatter`).
   - Actions per card:
     - **`Insert formula`**: inserts `Element.Equation` (optionally with short title) as one undoable `CanvasOp` group.
     - **`Solve with SymPy`** *(when the formula has a solvable symbolic form)*: opens the `Equation` dialog pre-filled with the SymPy-compatible expression (**zero auto-send**).
4. **Expanded Offline Classroom Diagram Templates (3 → 15+):**
   - Extend `ClassroomDiagramKind` / `InsertClassroomDiagramUseCase` (keeping every template editable `add_element` ops sharing one undoable `GroupId` under `canvas-ops` `1.6`):
     - Existing: `Coordinate axes`, `Number line`, `3×3 Table`.
     - New: `4-quadrant grid`, `2-circle Venn`, `3-circle Venn`, `Right triangle`, `Labeled circle (r/d)`, `Flowchart starter`, `T-chart`, `Timeline`, `4×4 Table`, `Bar chart frame`, `Bohr atom starter`, `Simple circuit frame`.
   - Organize templates by subject/category inside the `Shapes` / `Diagrams` picker so the toolbar stays uncluttered on phones (`< 600 dp`) and tablets.
5. **Ops, Code & Manual Verification Hygiene:**
   - Replace `sleep 3` in `backend/agent-gateway/deploy/deploy-lightsail.sh` with a bounded `15 s` health probe retry loop for uvicorn cold start.
   - Refactor the 4 `@Suppress("LongParameterList")` annotations (`GeometryToolbox.kt`, `InsertSolvedStepsUseCase.kt`, `GeometryOverlayMath.kt`, `GeometryOverlayRenderer.kt`) into clean parameter objects in a dedicated single-scope PR per module.
   - Run targeted manual + TalkBack verification on USB `SM-M526B` for Sprint 23 Geometry Box + Math Solver v2 + Sprint 24 additions (record real observations only; leave anything untested as `PENDING MANUAL`).

## Acceptance criteria

- [ ] Pure-Kotlin `SetSquareState` (`45°` & `30°–60°` presets), vertex/edge math, and `commitSetSquareTriangle` live in `core:domain` with deterministic unit tests covering clamping inside `1600×900`, snapping, and one-`GroupId` undo.
- [ ] `core:ink` renders the interactive ephemeral **Set Square** overlay scaling 1:1 with `Viewport` zoom/pan, passing outside touches straight through to the board, with move/scale/rotate handle tests.
- [ ] `FlipSelectionUseCase` (`core:domain`) implements horizontal/vertical flip for strokes and multi-element selections in one undoable `GroupId`, leaves lone `Text`/`Equation`/`Image` untouched, and passes unit tests; `feature:board` exposes `Flip H` / `Flip V` in the selection bar & compact `"Arrange"` menu (`>= 48 dp` targets, TalkBack descriptions, light/dark Roborazzi + a11y).
- [ ] Pure-Kotlin offline Formula Library (`core:domain`) ships 100–150 curated Maths/Physics/Chemistry formulas validated by unit tests (non-empty unique IDs, valid `Element.Equation` LaTeX length, optional SymPy expression length `<= 200`); `feature:board` sheet supports search, category chips, `Insert formula`, and `Solve with SymPy` pre-fill (**zero auto-send**), with light/dark Roborazzi + a11y.
- [ ] `InsertClassroomDiagramUseCase` ships `>= 15` editable offline diagrams clamped inside `1600×900`, each committing in one undoable `GroupId` with deterministic unit tests and categorized UI picker tests (light/dark Roborazzi + a11y).
- [ ] `deploy-lightsail.sh` waits up to `15 s` in a bounded retry loop on `/healthz`; the 4 `@Suppress("LongParameterList")` annotations are removed with zero behavior change.
- [ ] All PRs pass `CI/Check`, `CI/Backend`, and **`PR Hygiene`** (single-scope title, required headings, public HTTPS URLs under `References`, `< 400` non-generated lines when practical).
- [ ] `OfflineV15StemLibraryAndSetSquareE2eTest`, multi-target instrumentation matrices (`Pixel_Tablet`, `Api24_Tablet`, and USB `SM-M526B`), release APK/manifest/secret/SymPy audit, updated glossary/module READMEs, `sprint-24-review.md`, and signed `v0.16.0` (`versionCode = 15`) GitHub Release all pass.

## Out of scope

- True `flipX` / `flipY` mirroring of `Element.Image` / `Element.Text` (requires `canvas-ops` `1.7` ADR).
- Interactive function graph plotter with sliders & floating scientific calculator (planned for **Sprint 25**).
- Offline SVG classroom sticker pack, Present-mode Quiz Cards, and Hindi UI localization (planned for **Sprint 26**).
- Live Class multiplayer, screen recording, camera OCR (`CAMERA` permission), and infinite canvas.
- Play Store listing, privacy-policy hosting, screenshots/feature graphic, and marketing kit (paused by product owner).
- Changing `canvas-ops` (`1.6`), `agent-tools` (`1.1`), or Room schema.
- Touching `sarkariai-worker.service` / `sarkariai-agy-runner.service` or user's unstaged `backend/agent-gateway/.env.example`.
