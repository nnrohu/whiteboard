# Offline classroom power tools

- Status: Approved by the product owner, 2026-12-24, with all open-question defaults
- Owner: product owner (drafted by A0)
- Sprint: 8 (weeks 15–16)
- Builds on: [Board core](board-core.md), [Board essentials v2](board-essentials-v2.md),
  [Boards and fast open](boards-and-fast-open.md),
  [Zoom and fast first open](zoom-and-fast-first-open.md),
  [Classroom essentials](classroom-essentials.md),
  [Present mode and canvas editing](present-and-canvas-editing.md), and
  [Teaching elements and page ordering](teaching-elements-and-page-order.md).
- CanvasOp contract: bumps `contracts/canvas-ops.schema.json` from `1.5` to `1.6` via ADR 0014
  (`S8-01`), adding the undoable page-level `reorder_elements` op. Duplicate page, clear page,
  thickness presets, Home search/sort, and `.chalkmate` backup/import require zero extra schema
  bump and zero Room schema migration.

## User goal

A teacher running daily offline classes wants to:

1. **Reuse and reset slides quickly:** duplicate the active page (keeping its background and
   elements) or clear every element on a page in one undoable step.
2. **Control stroke thickness:** pick `Fine` / `Medium` / `Bold` for Pen and `Narrow` / `Medium` /
   `Wide` for Highlighter without widening the compact 360 dp phone toolbar.
3. **Layer annotations cleanly:** send a diagram/image to the back or bring a label/stroke to the
   front with single-step undo/redo.
4. **Find boards fast:** search boards by title and sort by `Recently edited`, `Title (A–Z)`, or
   `Most pages` on the Home screen.
5. **Back up and move boards offline:** export any board (its full op log plus image assets) as a
   `.chalkmate` ZIP archive and import it safely onto another device with zero `INTERNET` or broad
   storage permissions.

## Screens

No new top-level screen is added; all controls extend `feature:board`, `feature:home`, and
`feature:share` using Material 3 components, `core:designsystem` tokens, and string resources.

### Board screen (`feature:board`)

- **Duplicate page & Clear page:** inside the `"Pages"` sheet (plus `"Clear page"` button / menu
  action with confirmation dialog `"Clear all k items on page n?"`). Both emit a single undoable
  `1.1` op group.
- **Thickness presets:** compact `Fine`/`Medium`/`Bold` (Pen) or `Narrow`/`Medium`/`Wide`
  (Highlighter) selector inside the palette popup (and beside inline palette swatches when space
  allows), persisted in `SessionSettings`.
- **Element z-order:** `"Bring to front"` and `"Send to back"` `48 x 48 dp` buttons in
  `LassoSelectionBar` when a selection is active and the page has `>= 2` elements, emitting
  `reorder_elements` (`1.6`).

### Home screen (`feature:home`)

- **Search & sort bar:** case-insensitive title search field with `Clear` icon button (`>= 48 dp`),
  empty-search message (`"No boards match '…'"`), and sort menu (`Recently edited`, `Title (A–Z)`,
  `Most pages`).
- **Import backup action:** `"Import backup"` `48 x 48 dp` button launching Android's Storage
  Access Framework `ActivityResultContracts.OpenDocument` (zero `READ_EXTERNAL_STORAGE` /
  `READ_MEDIA_IMAGES` permissions).

### Share screen (`feature:share`)

- **Board backup (`.chalkmate`) option:** third format option alongside `"Notes PDF"` and
  `"Page image (PNG)"`, writing `cacheDir/exports/board_<hash>.chalkmate` and opening the system
  share chooser via least-privilege `FileProvider`.

## Acceptance criteria

### Page actions & thickness (`PP1`–`PP3`)

- [ ] **`PP1` Duplicate page:** clones the active page immediately after it (matching background,
      optional `"<title> copy"` truncated to 80 code points, cloned elements with fresh
      `ElementId`s reusing existing `AssetId`s) in one undoable `1.1` group; switches active page to
      the duplicate.
- [ ] **`PP2` Clear page:** asks confirmation before removing every element on the active page
      top-down in one undoable `1.1` `remove_element` group; disabled when the page is empty.
- [ ] **`PP3` Stroke thickness presets:** `Pen` (`2.5`, `4.5`, `9.0`) and `Highlighter` (`16.0`,
      `28.0`, `44.0`) widths persist independently in `SessionSettings` (`DataStore`) and apply to
      new wet and dry strokes without altering existing strokes.

### Element z-order (`ZO1`–`ZO2`)

- [ ] **`ZO1` `reorder_elements` (`canvas-ops` `1.6`, ADR 0014):** undoable page-level op with
      `schemaVersion = "1.6"`, required `pageId`, no `groupId`, optional `revertsOpId`, and
      `elementIds` (exact permutation of the page's live elements, `minItems = 2`,
      `uniqueItems = true`).
- [ ] **`ZO2` Layering UX:** `"Bring to front"` / `"Send to back"` preserve relative order of
      selected elements, skip no-op writes, undo/redo in one step, and render identically in Board,
      Present, PDF, and PNG.

### Home search & sort (`HS1`)

- [ ] **`HS1` Search & sort:** case-insensitive title substring filter with clear button and
      empty-match state; sorts by `Recently edited` (default), `Title (A–Z)`, or `Most pages`.

### Offline `.chalkmate` backup & import (`BK1`–`BK2`, `S1`)

- [ ] **`BK1` Export:** writes a ZIP archive containing `manifest.json` (`format =
      "chalkmate-board"`, `version = 1`), `ops.jsonl` (canonical `CanvasOpJson`), and
      `assets/<assetId>.png` into `cacheDir/exports/board_<hash>.chalkmate`, shared via existing
      `FileProvider` (`cache-path` `exports/`).
- [ ] **`BK2` Safe import (mandatory A9 security review):** rejects path traversal / zip-slip,
      unknown entry names, `> 200` entries, `> 50 MB` total uncompressed bytes, `> 16 MB` per PNG,
      invalid PNG headers, `> 50,000` ops, and invalid op logs (validated via `UndoRedoHistory`
      before any Room write). Always remaps to fresh `BoardId` / `PageId` / `ElementId` / `OpId` /
      `AssetId` values so imports never overwrite existing boards.

### Accessibility, offline & verification (`S1`, `X1`, `V1`)

- [ ] **`S1` Least privilege:** zero `INTERNET`, `READ_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES`
      permissions; `file_paths.xml` strictly scoped to `cacheDir/exports/`.
- [ ] **`X1` Accessibility:** every new control has `>= 48 x 48 dp` target, TalkBack labels,
      light/dark Roborazzi screenshots, and Compose a11y checks.
- [ ] **`V1` Verification:** unit, contract, architecture, screenshot, `SM-M526B` E2E,
      `StartupBenchmark`, and `Pixel_Tablet` / `Api24_Tablet` checks pass; manual TalkBack
      checklist recorded in `docs/tasks/sprint-8/S8-12-results.md` (`PENDING MANUAL`).

## Out of scope

- AI autopilot, cloud backend, accounts, sync, `core:recognition`, `core:network`, `core:ai`.
- Manual TalkBack walkthrough (`S7-12` / `S8-12`) and active-stylus hardware check (`#63`).
- Backup encryption / passwords (device storage encryption + user-selected share target handle
  storage protection offline; can be revisited in a future sprint).

## Open questions (approved defaults, 2026-12-24)

1. **`reorder_elements` contract (`1.6`).** *Approved:* undoable page-level op with exact
   `elementIds` permutation (`minItems = 2`, no `groupId`), mirroring ADR 0013.
2. **Duplicate page with images.** *Approved:* share existing `AssetId` (undo-safe via
   `RoomBoardDeleter`'s cross-board reference check).
3. **`.chalkmate` import title collision.** *Approved:* keep exact board title while remapping all
   IDs (`BoardId`, `PageId`, `ElementId`, `OpId`, `AssetId`) so existing boards are never
   overwritten.
4. **Thickness presets.** *Approved:* persist last-used preset per tool (`pen` / `highlighter`) in
   `SessionSettings` (`DataStore`), leaving existing strokes untouched.

## References

- [contracts/canvas-ops.schema.json](../../contracts/canvas-ops.schema.json)
- [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md),
  [ADR 0008](../adr/0008-op-groups-and-canvas-ops-1-1.md),
  [ADR 0013](../adr/0013-reorder-pages-and-canvas-ops-1-5.md)
- [Android Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files)
