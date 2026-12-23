# Present mode and canvas editing (offline)

- Status: Approved by the product owner, 2026-12-23, with every open-question proposal (see
  [Open questions](#open-questions))
- Owner: product owner (drafted by A0)
- Sprint: 6 (weeks 11–12)
- Builds on: [Board core](board-core.md), [Board essentials v2](board-essentials-v2.md),
  [Boards and fast open](boards-and-fast-open.md),
  [Zoom and fast first open](zoom-and-fast-first-open.md) and
  [Classroom essentials](classroom-essentials.md). Everything there still holds unless this spec
  changes it.
- CanvasOp contract: bumps `contracts/canvas-ops.schema.json` from `1.3` to `1.4` via
  [ADR 0012](../adr/0012-set-page-title-and-canvas-ops-1-4.md), adding the undoable page-level
  `set_page_title` op. Lasso move uses
  the existing `update_element` op (`1.0`, or `1.1` with `groupId`), duplicate uses `add_element`
  (`1.1` group), and delete uses `remove_element` (`1.1` group). Existing ops keep their lowest
  valid `schemaVersion`.

## User goal

A teacher wants to:

1. **Present cleanly to the class:** open any board in full-screen, distraction-free Present mode
   (`feature:present`) with the screen kept awake, simple page navigation and a temporary laser
   pointer that never alters saved ink.
2. **Rearrange ink without redrawing:** lasso-select one or more strokes, drag them to a new spot,
   duplicate them or delete them in a single undoable step.
3. **Label pages in a lesson:** edit or clear a page's title from the page-jump sheet so multi-page
   boards are easy to navigate during class.
4. **Share a single slide quickly:** export a single page as a crisp light-paper PNG from
   `feature:share` alongside the existing multi-page Notes PDF export.
5. **Close Sprint 4/5 verification carry-overs:** run the PO-authorized emulator matrix
   (`Pixel_Tablet` API 36, `Api24_Tablet` API 24, `Pixel_10`) to close `S4-17` / `S5-12`, and carry
   over manual TalkBack checklists (`S4-18` / `S5-13` + Sprint 6 flows). `#63` remains separate.

## Screens

The design export in [docs/design/](../design/README.md) is a reference only:
`present-tv-light.png` / `present-tv-dark.png` show an AI voice pill that is out of scope here, and
lasso/page-title dialogs have no mockup yet. Screens use Material 3 components, `core:designsystem`
tokens and string resources.

### Present screen (`feature:present`)

- **Entry points:** `"Present"` icon button in the `Board` page bar (and optional `"Present"`
  action in the `Home` board row overflow menu; see open question 5).
- **Canvas:** full-screen read-only board rendered via `core:ink` slot supplied by `app` (same route
  pattern as [ADR 0007](../adr/0007-board-ink-route-and-highlighter-compositing.md)). Fits the active
  page in page units (`1600 x 900`) with its `PageBackground` and current theme (`Light`/`Dark`).
- **Keep screen awake:** keeps the display on while Present mode is active (`FLAG_KEEP_SCREEN_ON`,
  cleared automatically when leaving).
- **Immersive chrome:** minimal floating pill overlay with `Previous page`, `"Page n of m"`,
  `Next page`, `Laser pointer` toggle and `Exit`. Tapping empty canvas toggles chrome visibility
  and system bars (see open question 4).
- **Laser pointer:** ephemeral glowing trail rendered as view state only (never written to the op
  log, never saved, cleared on page change or exit; same rule as
  [ADR 0010](../adr/0010-viewport-is-view-state.md)). Fades out after ~1.5 s (see open question 3).
- **Page navigation:** supports `Previous`/`Next`, keyboard arrow keys (`Left`/`Right`, `Escape` to
  exit) and opening a lightweight read-only page list when tapping `"Page n of m"`.

### Board screen (`feature:board`)

- **Lasso tool:** added to the tool strip alongside `Pen`, `Highlighter` and `Eraser` (single
  selectable group, 48 x 48 dp target).
  - Drawing a freehand loop selects every stroke intersecting or enclosed by the loop (see open
    question 1).
  - Dragging inside the selection bounding box previews the translated strokes smoothly in view
    state (zero Room writes per move frame) and commits one grouped `update_element` op batch on
    release.
  - Contextual selection bar (floating pill, 48 dp buttons) offers `Duplicate`, `Delete` and
    `Clear selection`.
  - Tapping outside the selection, switching tools, switching pages or zooming clears the selection.
- **Editable page title:** each row in the `"Pages"` jump sheet gains an `"Edit title"` action
  (48 x 48 dp target) opening a single-line dialog (`Save` / `Clear` / `Cancel`, max 80 chars; see
  open question 2).

### Share screen (`feature:share`)

- **Format selector:** segmented toggle with `Notes PDF` (default, existing Sprint 5 behavior) and
  `Page image (PNG)`.
- **Page picker (PNG mode):** when `Page image (PNG)` is selected, shows a simple page dropdown or
  stepper (`Page 1` … `Page m`, defaulting to the page the teacher came from, or page 1 from Home)
  and summary (`1600 x 900 · PNG · light paper`).
- **Primary action:** `"Export & share PDF"` or `"Export & share PNG"`, launching Android's
  `ACTION_SEND` chooser (`application/pdf` or `image/png`) via the existing scoped `FileProvider`.

## Acceptance criteria

### Present mode (`PR1`–`PR4`)

- [ ] **`PR1` Read-only & offline:** `feature:present` never writes ops, never imports `core:ink`,
      `core:data` or sibling features, and requires zero `INTERNET` permission or new dependencies.
- [ ] **`PR2` Full-screen & keep-screen-on:** hides editing tools, enables keep-screen-on only while
      active, toggles floating HUD + system bars cleanly on tap, and supports `Previous`/`Next`,
      page-list jump, hardware arrow keys (`Left`/`Right`) and `Escape`/`Back` exit.
- [ ] **`PR3` Ephemeral laser pointer:** dragging while `Laser pointer` is active draws a fading
      view-state trail (`~1.5 s` decay) visible in both light and dark themes; produces zero
      `CanvasOp`s, zero disk writes and clears on page change or exit.
- [ ] **`PR4` Theme & background fidelity:** renders `plain`, `ruled`, `grid` and `dots` backgrounds
      and highlighter compositing (`Modulate` light / `Screen` dark) identically to `feature:board`.

### Lasso selection & editing (`LS1`–`LS4`)

- [ ] **`LS1` Hit-test & selection box:** pure-Kotlin polygon/bounds hit-testing in `core:model`
      selects strokes whose sampled points lie inside or intersect the lasso loop (open question 1).
      Selection box displays clear non-color-only dashed outline + fill token from
      `core:designsystem`.
- [ ] **`LS2` Move via existing `update_element`:** dragging the selection translates preview pixels
      at 60 fps in view state and commits one `update_element` op group (`groupId`, `schemaVersion`
      `"1.1"`, or `"1.0"` for a single stroke) on release. Translates both `bounds` and `points`,
      clamped within the `1600 x 900` page (or see open question 7).
- [ ] **`LS3` Duplicate & delete:** `Duplicate` emits one `add_element` group (`schemaVersion`
      `"1.1"`, fresh `ElementId`s, small page-unit offset `+24, +24` clamped to page bounds) and
      selects the copies. `Delete` emits one `remove_element` group (`schemaVersion` `"1.1"`) and
      clears the selection.
- [ ] **`LS4` Single-step undo/redo & cache invalidation:** one Undo reverts the entire move,
      duplicate or delete group cleanly, preserving original stacking order on undo of delete;
      replay reproduces identical state after force-stop. Invalidates dry-page caches cleanly.

### Editable page titles (`PT1`–`PT2`)

- [ ] **`PT1` `set_page_title` op (`canvas-ops 1.4`, ADR 0012):** validated page-level undoable op
      with `pageId`, nullable `title` (null clears title; non-null trimmed single line, 1–80 code
      points, no control chars or line/paragraph separators — matching `ADR 0009` board title rules;
      open question 2), optional `revertsOpId`, no `groupId`. Pre-1.4 ops keep their lowest version.
- [ ] **`PT2` UI & persistence:** editing or clearing a page title from the `"Pages"` sheet updates
      the row immediately, supports Undo/Redo, persists across force-stop with no Room migration, and
      skips emitting an op when the normalized title is unchanged.

### Single-page PNG share (`PNG1`–`PNG2`)

- [ ] **`PNG1` Offline rasterizer & boundaries:** `core:domain` defines pure-Kotlin
      `BoardImageExporter` / `ExportedImage` (`image/png`). `core:ink` adds `InkPngExporter`
      rendering one `1600 x 900` light-paper page (`ARGB_8888`, exact same renderer as PDF/screen)
      atomically via `.tmp → .png`. `app` writes to `cacheDir/exports/` with SHA-256 filenames,
      stale pruning, `FileProvider` (`image/png`) and `FLAG_GRANT_READ_URI_PERMISSION`.
- [ ] **`PNG2` UI & error handling:** `feature:share` offers `Notes PDF` / `Page image (PNG)` with
      page selector defaulting to the caller's active page (open question 6), progress state,
      corrupt/missing board error cards and retry. Zero new libraries and zero `INTERNET` permission.

### Accessibility (`X1`)

- [ ] Every new button, lasso action, dialog field, format toggle and Present control meets
      48 x 48 dp minimum target, 4.5:1 text contrast, 3:1 icon/selection contrast and TalkBack
      semantics (`heading`, `selected`, `stateDescription`, `liveRegion` for selection count like
      `"3 strokes selected"`).
- [ ] Light + dark Roborazzi screenshot tests and Compose accessibility checks for:
      - `feature:present` (HUD shown, laser active, page list sheet);
      - `feature:board` (lasso selection bar, page-title edit dialog);
      - `feature:share` (PNG mode ready, exporting, error).

### Verification & carry-overs (`V1`–`V3`)

- [ ] **`V1` `SM-M526B` E2E & benchmarks:** new E2E suite covers Present mode navigation/laser/exit,
      lasso move/duplicate/delete + undo/redo + force-stop, edit/clear page title + force-stop, and
      PNG share sheet. All cached `StartupBenchmark` medians remain `< 1,000 ms` with no meaningful
      regression in `NoPageCacheProfile`.
- [ ] **`V2` Emulator matrix (`S4-17` / `S5-12` carry-over):** PO authorized booting `Pixel_Tablet`
      (API 36), `Api24_Tablet` (API 24) and `Pixel_10` during Sprint 6 to run `:app`, `:e2e` and
      `:core:ink`, record exact pass/fail counts in `docs/tasks/sprint-4/S4-17-results.md` (with
      Sprint 6 addendum) and shut down every emulator afterwards.
- [ ] **`V3` Manual TalkBack walkthroughs (`S4-18` / `S5-13` + Sprint 6):** checklist updated in
      `docs/tasks/sprint-6/S6-13-results.md` (`PENDING MANUAL` until a human tester completes it).

## Before builders start

1. **Product owner approves this spec and Open questions 1–8.**
2. **ADR 0012 + `canvas-ops 1.4` (`S6-01`, A0):** define `set_page_title`, add valid/invalid
   fixtures, update `contracts/README.md`, `docs/adr/README.md`, `docs/architecture.md` and
   `docs/glossary.md`, and verify `:contracts:test`.
3. **Domain contracts (`S6-02`, A0):** add `SetPageTitleUseCase`, `MoveElementsUseCase`,
   `DuplicateElementsUseCase`, `DeleteElementsUseCase`, `BoardImageExporter` / `ExportedImage` and
   `ExportPageImageUseCase`.
4. **Tokens & shared icons (`S6-03`, A1):** add laser pointer, lasso outline/fill and Present HUD
   tokens (light + dark) plus shared icons in `core:designsystem`.
5. **No new libraries:** uses existing Jetpack Ink, Compose, Material 3, `Bitmap.compress(PNG)`,
   `FileProvider` and `WindowInsetsControllerCompat`.

## Out of scope

- Any AI assistant, backend gateway, cloud sync, accounts, login or `INTERNET` permission.
- Shapes, text tool, equations, image insertion or handwriting recognition (`core:recognition`).
- Rotating or resizing lasso selections (move, duplicate and delete only in Sprint 6).
- Multi-page PDF page ranges, page reordering, or exporting dark-theme PDFs/PNGs.
- Casting / Chromecast / secondary-display presentation APIs (screen mirroring handles projectors).
- Hardware issue `#63` (physical active-stylus tablet check, optional projector check and reference
  device models) — tracked separately.

## Open questions

Each had a proposal. On 2026-12-23 the product owner approved the spec and accepted every proposal;
the decisions are below.

1. **Lasso hit-test rule.**
   *Proposal: any stroke with at least one sampled point inside the closed lasso polygon OR whose
   polyline segment intersects the polygon boundary.* Easier than requiring 100% enclosure when
   circling cursive writing quickly. Alternative: strict 100% enclosed points only.
2. **Page title contract (`set_page_title` in `canvas-ops 1.4`).**
   *Proposal: undoable page-level op with `title: string | null` (`null` clears title), non-null
   trimmed single-line, 1–80 Unicode code points (same sanitisation rules as ADR 0009 board titles),
   optional `revertsOpId`, no `groupId`.* Alternative: allow up to 200 chars matching `create_page`.
3. **Laser pointer lifetime and appearance.**
   *Proposal: fading ~1.5 s glowing trail rendered in `core:designsystem` laser token (`board.laser`)
   with a subtle core dot, cleared immediately on page switch or exit.* Alternative: non-fading dot
   only while finger/stylus is down.
4. **Present mode chrome & system bars.**
   *Proposal: floating pill visible on entry, tap empty canvas toggles chrome and system bars via
   `WindowInsetsControllerCompat` (transient swipe to reveal).* Keeps controls discoverable on
   first open. Alternative: auto-hide after 3 s.
5. **`Present` entry point on `Home`.**
   *Proposal: `Present` icon button in `Board` page bar AND overflow/custom action on `Home` board
   rows (mirroring `Share PDF`).* Alternative: `Board` page bar only.
6. **PNG share default page when opened from `Home`.**
   *Proposal: pass optional `initialPageId` route arg from `Board` (defaulting to the active page)
   and default to page 1 when opened from `Home`, with a page stepper/picker inside `Share`.*
   Alternative: only allow PNG export from `Board`.
7. **Moving a lasso selection near page edges.**
   *Proposal: clamp the combined selection translation `(dx, dy)` so the selection's bounding box
   stays inside `[0, 1600] x [0, 900]` (no stroke gets clipped off-page).* Alternative: allow free
   translation past page edges.
8. **Present mode orientation & screen zoom.**
   *Proposal: keep the device's current orientation (no forced landscape lock so phones/tablets stay
   flexible) and fit the page at `100%` (no pinch-zoom editing inside Present mode in Sprint 6).*
   Alternative: force landscape on entry or reuse Sprint 4 pinch-zoom in Present mode.

## References

- [ADR 0002: Canvas operations are the single write path](../adr/0002-canvas-ops-as-single-write-path.md)
- [ADR 0007: Board drawing surface route and highlighter compositing](../adr/0007-board-ink-route-and-highlighter-compositing.md)
- [ADR 0008: Op groups, group-level undo and canvas-ops 1.1](../adr/0008-op-groups-and-canvas-ops-1-1.md)
- [ADR 0009: Board-level ops, canvas-ops 1.2 and deleting a board](../adr/0009-board-level-ops-and-board-delete.md)
- [ADR 0010: The viewport (zoom and pan) is view state](../adr/0010-viewport-is-view-state.md)
- [ADR 0011: `set_page_background` and `canvas-ops` 1.3](../adr/0011-set-page-background-and-canvas-ops-1-3.md)
- [Android `FileProvider`](https://developer.android.com/reference/androidx/core/content/FileProvider)
- [Android Keep the device awake](https://developer.android.com/develop/background-work/background-tasks/awake/screen-on)
- [Android Hide system bars for immersive mode](https://developer.android.com/develop/ui/views/layout/immersive)
- [Sprint 5 review](../tasks/sprint-5/sprint-5-review.md)
