# Offline Classroom v0.6 (Toolbar Insert Menu, Element Rotation, PDF Export Options, Threat Model) — Sprint 14 (`v0.6.0`)

- Status: **Approved by the product owner, 2026-12-25** (incl. open-question defaults)
- Owner: product owner (drafted by A0)
- Sprint: 14 (weeks 27–28), targeting signed **`v0.6.0`** (`versionCode = 5`)
- Builds on: [Offline Classroom v0.5 (`v0.5.0`)](offline-classroom-v5.md) and
  [Offline Classroom v0.3](offline-classroom-v3.md).
- CanvasOp contract: **no change** (`contracts/canvas-ops.schema.json` remains `1.6`; `Element.rotation` already exists).
- Room schema: **no migrations**.
- New dependencies: **none**.
- Permissions: **no change** (exact 6 allow-listed permissions from [ADR 0015](../adr/0015-mlkit-digital-ink-and-network-allowlist.md) and [ADR 0016](../adr/0016-mlkit-workmanager-transitive-permissions.md)).

## User goal

Teachers using Chalkmate offline daily want to:

1. **Reach core board tools without crowding on phones (`TB2`):** keep `Pen`, `Highlighter`, `Eraser`, `Lasso`, `Stylus only`, and `Undo`/`Redo` directly accessible on compact phones by grouping `Shapes`, `Text`, `Equation`, and `Insert image` behind an accessible `"Insert"` menu on compact widths (while expanded tablets keep flat icons).
2. **Rotate elements cleanly (`RT1`):** rotate any selected element (`Stroke`, `Text`, `Shape`, `Equation`, `Image`) via `LassoSelectionBar` (`-15°`, `+15°`, `+90°`, `Reset`) and render rotation identically across Board, Present, Notes PDF, and PNG exports.
3. **Control Notes PDF exports (`PDF4`):** choose **All pages** vs **Current page** and toggle **Board title header** and **Page numbers** in `feature:share`.
4. **Have an accurate security baseline (`SEC1`):** maintain `docs/security/threat-model.md` covering the shipped `v0.5.0`/`v0.6.0` surface (ML Kit `19.0.0`, `ADR 0015`/`0016` permissions, `v1`/`v2` backup validation, streaming PDF import + self-`FileProvider` guard, EXIF-stripped image store, and DPDP/Play Data safety alignment).

## Screens & modules

No new top-level screen is added; changes stay inside `core:designsystem`, `core:model`, `core:domain`, `core:ink`, `core:testing`, `feature:share`, `feature:board`, `app/`, `e2e/`, and `docs/security/`.

### Board toolbar `"Insert"` menu (`TB2`, `core:designsystem` + `feature:board`)

- On compact widths (`compactInsertMenu = true` from `BoardLayoutSpec`), replace the 4 separate `Shapes`, `Text`, `Equation`, and `Insert image` toolbar controls with one accessible `"Insert"` icon button (`ChalkmateIcons.Insert`, `>= 48 × 48 dp`) opening a `DropdownMenu`:
  - `Shapes` (opens existing `Shapes` picker menu cleanly)
  - `Text` (activates Text tool)
  - `Equation` (opens `Add equation` dialog)
  - `Insert image` (launches Photo Picker)
- Expanded tablets keep all 4 controls inline with zero extra tap.
- When `Text` or a `Shape` tool is active on compact width, the `"Insert"` button displays the active selected state clearly for both sight and TalkBack.

### Element rotation (`RT1`, `core:model` + `core:domain` + `core:ink` + `feature:board`)

- Pure-Kotlin `ElementRotation` in `core:model`:
  - Normalizes rotation deltas into `[-180.0, 180.0]` (`0.0` stored as `null` on `Reset` so default unrotated elements stay canonical).
  - Provides `inverseRotatePoint(px, py, bounds, rotationDegrees)` and rotated bounds corner helpers so `LassoHitTest` accurately hits rotated strokes and non-stroke elements.
- `RotateSelectionUseCase` in `core:domain`:
  - Rotates a single selected element via an atomic `remove_element` + `add_element` group (`ADR 0008`, same pattern as `Snap to shape`) rather than `update_element`, because `InverseSpec.kt` forbids inverting `update_element` from `rotation = null` in `canvas-ops 1.0`.
  - Preserves element z-order via `reorder_elements` inside the same group when the element was not already topmost, so single-step `Undo` restores the exact prior rotation and stacking position with **zero** contract bump.
- `core:ink` applies `Canvas.rotate(degrees, cx, cy)` around each element's bounds centre identically across Board, Present, Notes PDF, and single-page PNG rendering (handling both dry strokes and non-stroke elements).
- `LassoSelectionBar` enables `Rotate -15°`, `Rotate +15°`, `Rotate 90°`, and `Reset` (`>= 48 × 48 dp` each with TalkBack labels + polite `"Rotated to <angle>°"` announcement) when a single element is selected.

### Notes PDF export options (`PDF4`, `core:domain` + `core:ink` + `feature:share` + `app/`)

- New domain types in `core:domain` (open/closed; existing `BoardPdfExporter` stays untouched):
  - `PdfExportScope` (`ALL_PAGES`, `CURRENT_PAGE`)
  - `PdfExportOptions(scope = ALL_PAGES, includeTitleHeader = true, includePageNumbers = true, currentPageId = null)`
  - `BoardPdfOptionsExporter` (`suspend fun export(board: Board, options: PdfExportOptions): ExportedPdf`)
  - `ExportBoardPdfWithOptionsUseCase`
- `InkPdfExporter` adds `export(board: Board, options: PdfExportOptions)` (existing `export(board)` delegates with defaults):
  - `CURRENT_PAGE` exports only the matching page (failing gracefully with fallback to all pages only if `currentPageId` is `null`; failing clearly if an explicit `currentPageId` is missing).
  - `includeTitleHeader = true` draws a crisp subtle board-title header inside safe page margin using theme tokens (never clips ink).
  - `includePageNumbers = true` draws `Page X of Y` (or `1 / 1` for single page) in the bottom margin using theme tokens.
- `feature:share` Notes PDF card shows:
  - Scope chips: `All pages` (default) / `Current page` (when `initialPageId` is known)
  - Toggle switches (`>= 48 dp` row targets): `Board title header` (default `ON`), `Page numbers` (default `ON`)
  - Updated page summary text reflecting the selected scope.

### Security threat model (`SEC1`, `docs/security/threat-model.md`)

- Document trust boundaries, assets, threats, mitigations, and residual risks covering:
  - Local Room op log & `cacheDir/exports/` `FileProvider` isolation
  - ML Kit Digital Ink `19.0.0`, `INTERNET` / `ACCESS_NETWORK_STATE`, and WorkManager transitive permissions (`ADR 0015`, `ADR 0016`)
  - Strict `kotlinx.serialization` `v1`/`v2` `.chalkmate` ZIP backup validation & zip-slip/bomb bounds
  - `AppPdfPageImporter` read-only descriptor, 1-page streaming, `20`-page cap, and self-`FileProvider` authority rejection
  - `LocalImageNormalizer` EXIF/GPS stripping and Photo Picker zero-storage-permission flow
  - DPDP Act 2023 & Google Play Data safety mapping (zero student accounts, zero board uploads)

## Acceptance criteria

- [ ] On compact widths, `"Insert"` groups `Shapes`, `Text`, `Equation`, and `Insert image` (`>= 48 × 48 dp`) and keeps `Stylus only` and `Undo`/`Redo` directly accessible; expanded tablets keep flat icons.
- [ ] Any single selected element (`Stroke`, `Text`, `Shape`, `Equation`, `Image`) rotates cleanly via `-15°` / `+15°` / `+90°` / `Reset`, renders identically across Board/Present/PDF/PNG, stays selectable via `LassoHitTest`, preserves z-order, undoes/redoes in one step, and persists across force-stop.
- [ ] `Share` Notes PDF exports respect `All pages` vs `Current page`, `Board title header`, and `Page numbers` (defaults: `All pages`, `ON`, `ON`) offline.
- [ ] `docs/security/threat-model.md` exists and matches the shipped `v0.5.0`/`v0.6.0` code and ADRs.
- [ ] Zero `canvas-ops` bump (`1.6`), zero Room migrations, zero new dependencies, exact 6 allow-listed permissions.
- [ ] Every new control is `>= 48 × 48 dp` with TalkBack labels, Compose a11y checks, and light/dark Roborazzi screenshots.
- [ ] `S14-08` passes `OfflineV6E2eTest`, `SM-M526B` + `StartupBenchmark` (cached TTFD `< 1,000 ms`), `Pixel_Tablet` (API 36), and `Api24_Tablet` (API 24); `S14-09` commits `PENDING MANUAL` checklist and cuts signed `v0.6.0` (`versionCode = 5`).

## Out of scope

- Cloud/AI Autopilot (`core:network`, `core:ai`, `feature:autopilot`, `backend/`).
- Freehand drag-rotate knob on canvas (step buttons in `LassoSelectionBar` cover classroom needs cleanly without gesture conflicts with pinch-zoom/resize handles).
- Multi-element group rotation around a shared centroid.
- `S12-09`/`S13-10` manual checklists and `#63` hardware checks (tracked separately).

## Open questions (approved defaults)

1. **`TB2` toolbar:** collapse `Shapes` / `Text` / `Equation` / `Insert image` into `"Insert"` on compact widths only; keep flat icons on expanded tablets.
2. **`RT1` rotation ops:** atomic `remove_element` + `add_element` (+ optional `reorder_elements` to preserve z-order) group (`ADR 0008`, zero contract bump) with `LassoSelectionBar` step buttons (`-15°`, `+15°`, `90°`, `Reset`).
3. **`PDF4` defaults:** `All pages`, `Board title header = ON`, `Page numbers = ON`.
4. **Release cadence:** bump to `versionName = "0.6.0"`, `versionCode = 5` at `S14-09` and publish signed GitHub Release `v0.6.0`.
