# Teaching elements and page ordering (offline)

- Status: Approved by the product owner, 2026-12-23, with every open-question proposal
- Owner: product owner (drafted by A0)
- Sprint: 7 (weeks 13–14)
- Builds on: [Board core](board-core.md), [Board essentials v2](board-essentials-v2.md),
  [Boards and fast open](boards-and-fast-open.md),
  [Zoom and fast first open](zoom-and-fast-first-open.md),
  [Classroom essentials](classroom-essentials.md) and
  [Present mode and canvas editing](present-and-canvas-editing.md). Everything there still holds
  unless this spec changes it.
- CanvasOp contract: bumps `contracts/canvas-ops.schema.json` from `1.4` to `1.5` via ADR 0013
  (`S7-01`), adding the undoable board-level `reorder_pages` op. Shapes (`shape`), text (`text`),
  images (`image`, `assetId` + required `alt`), multi-element move/duplicate/delete and resize all
  use the existing `1.0` / `1.1` ops (`add_element`, `update_element`, `remove_element`) with zero
  extra schema bump.

## User goal

A teacher wants to:

1. **Draw clean diagrams:** insert `line`, `arrow`, `rectangle`, `ellipse` and `triangle` shapes
   with theme-resolved stroke/optional fill colours so geometry and flowcharts look sharp.
2. **Add crisp labels:** place and edit typed text blocks (`Hand` or `Print`, `size`, theme colour)
   directly on the board, including Devanagari/Hindi text rendered cleanly via system fonts.
3. **Annotate local diagrams & photos:** import an image from Android's Photo Picker with required
   accessibility `alt` text, stored offline in app-private storage (zero `INTERNET` or broad storage
   permissions).
4. **Edit everything uniformly:** lasso-select across strokes, shapes, text and images together —
   move, resize via corner handles, duplicate or delete in one undoable step.
5. **Reorder slides during prep:** move pages up or down inside the `"Pages"` sheet with single-step
   undo/redo and full persistence across force-stop.

## Screens

No new top-level screen is added; all controls extend `feature:board` using Material 3 components,
`core:designsystem` tokens and string resources. `core:ink` renders the new elements identically
across `InkDrawingSurface`, `InkPresentSurface`, `InkPdfExporter` and `InkPngExporter`.

### Board screen (`feature:board`)

- **Shapes tool:** adds a `Shapes` selectable button in the tool strip (`48 x 48 dp`) opening a
  compact picker (`Line`, `Arrow`, `Rectangle`, `Ellipse`, `Triangle` + `Filled` toggle). Dragging
  on the page previews the shape live in draw phase and commits one `add_element` (`kind = "shape"`)
  op on release.
- **Text tool:** adds a `Text` selectable button (`48 x 48 dp`). Tapping the page opens a Material 3
  text dialog (`Hand` / `Print` toggle, font size stepper, colour token, `1..5000` chars). Tapping
  an existing text element (or choosing `"Edit"` from the selection bar when 1 text element is
  selected) re-opens the dialog to emit `update_element`.
- **Insert image action:** `"Insert image"` button (`48 x 48 dp`, in page bar utility row or tool
  overflow) launches Android's Photo Picker (`ActivityResultContracts.PickVisualMedia`), then opens
  an `alt` text dialog (required `1..1000` chars, `WCAG 2.2 1.1.1`) before committing `add_element`
  (`kind = "image"`).
- **Multi-element Lasso + resize handles:** selection bar keeps `Duplicate`, `Delete`, `Clear`
  (plus `Edit` when a single `Text` element or `Image` alt is selected). Four corner resize handles
  appear on the selection bounding box, scaling strokes/shapes/text/images live in draw phase and
  committing one grouped `update_element` batch on release.
- **Page reordering (`"Pages"` sheet):** each row gains `Move up` and `Move down` icon buttons
  (`48 x 48 dp`, disabled at top/bottom), emitting `reorder_pages` (`1.5`).

## Acceptance criteria

### Shapes, text and local images (`EL1`–`EL4`)

- [ ] **`EL1` Shapes:** `line`, `arrow`, `rectangle`, `ellipse` and `triangle` preview live on drag,
      commit as `add_element` (`kind = "shape"`, `1.0`), support undo/redo and render identically in
      Board, Present, PDF and PNG (using `core:designsystem` colour tokens, light + dark).
- [ ] **`EL2` Text:** typed text commits as `add_element` (`kind = "text"`, `1.0`), edits via
      `update_element`, renders multi-line UTF-8 including Devanagari/Hindi without clipping, and
      scales cleanly when resized or zoomed.
- [ ] **`EL3` Local images (offline, least privilege):** uses `PickVisualMedia` (zero
      `READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES` / `INTERNET` permissions). Stores normalized
      `ARGB_8888` PNGs capped at `1600 x 900` inside app-private `filesDir/assets/<assetId>.png`
      (EXIF orientation applied, atomic `.tmp -> .png`, validated `AssetId` preventing path
      traversal). Never embeds image bytes inside `CanvasOp`. Missing assets render a clean
      placeholder icon/box instead of crashing.
- [ ] **`EL4` Orphan asset cleanup:** unreferenced local asset files are deleted when deleting a
      board (`RoomBoardDeleter`) or during deferred `OrphanDerivedDataCleaner` runs, keeping
      active undo-referenced assets intact until the board is deleted.

### Multi-element lasso & resize (`LS5`–`LS6`)

- [ ] **`LS5` Cross-kind lasso & editing:** `LassoHitTest` selects strokes (point-in-polygon /
      segment intersection) AND shapes/text/images (bounds intersection/enclosure). Moving,
      duplicating and deleting work identically across mixed selections using `1.0` / `1.1` op
      groups with single-step undo/redo.
- [ ] **`LS6` Corner resize handles:** dragging a corner handle previews scaled bounds/strokes/text
      live in draw phase (zero Room writes per frame), preserves minimum `24 x 24` page-unit box,
      clamps inside `[0, 1600] x [0, 900]`, and commits one grouped `update_element` on release.

### Page reordering (`RO1`–`RO2`)

- [ ] **`RO1` `reorder_pages` op (`canvas-ops 1.5`, ADR 0013):** board-level undoable op with
      `schemaVersion = "1.5"`, no `pageId`, no `groupId`, optional `revertsOpId`, and `pageIds`
      (array of `>= 2` unique `PageId`s forming an exact permutation of the board's live pages).
- [ ] **`RO2` UI & persistence:** `Move up` / `Move down` in the `"Pages"` sheet reorders pages
      immediately while keeping the active page selected, supports single-step undo/redo, replays
      identically after force-stop, and requires zero Room schema migration.

### Security, offline & accessibility (`S1`, `X1`)

- [ ] **`S1` Manifest & storage security:** zero `INTERNET`, `READ_EXTERNAL_STORAGE`, or
      `READ_MEDIA_IMAGES` permissions; `AssetId` validated strictly against `^a_[A-Za-z0-9]{1,40}$`;
      `FileProvider` remains strictly scoped to `cacheDir/exports/`; A9 reviews `S7-05` and `S7-09`.
- [ ] **`X1` Accessibility:** every new button, shape picker item, resize handle, text/alt dialog
      and page reorder button has `>= 48 x 48 dp` target, 4.5:1 text / 3:1 icon contrast, TalkBack
      descriptions (`"Move page 2 up"`, `"Resize selection bottom-right"`), light + dark Roborazzi
      screenshots and Compose a11y checks.

### Verification (`V1`)

- [ ] All unit, architecture, contract, screenshot, `SM-M526B` E2E, `StartupBenchmark`, and
      `Api24_Tablet` / `Pixel_Tablet` checks pass. Manual TalkBack checklist recorded in
      `docs/tasks/sprint-7/S7-12-results.md` (`PENDING MANUAL`).

## Before builders start

1. **Product owner approved this spec on 2026-12-23** with all defaults below.
2. **ADR 0013 + `canvas-ops 1.5` (`S7-01`, A0)** and **tokens/icons (`S7-02`, A1)** merge first.
3. **No new libraries:** uses existing Android Photo Picker (`androidx.activity` already in tree),
   `Canvas`/`StaticLayout`/`BitmapFactory`, `ExifInterface` (`androidx.exifinterface`? — avoid new
   dep by checking if already in catalog; otherwise read orientation or skip extra lib and keep
   zero new dependencies!), Material 3 and Jetpack Ink.

## Out of scope

- AI assistant, cloud backend, accounts, sync, `core:recognition`, `core:network`, `core:ai`,
  `feature:autopilot`.
- Free-angle rotation handles or skewing.
- LaTeX `equation` tool UI and rendering (schema stays ready).
- Camera capture directly inside Chalkmate (Photo Picker covers gallery/recent photos cleanly).
- Cropping or filters on imported images.
- Hardware issue `#63` (active-stylus tablet check, projector check, reference devices).

## Open questions (approved defaults, 2026-12-23)

1. **`reorder_pages` contract (`canvas-ops 1.5`).** *Approved:* undoable board-level op (`pageIds`
   permutation of live pages, `minItems = 2`, optional `revertsOpId`, no `pageId`/`groupId`).
2. **Local image storage & cleanup.** *Approved:* `filesDir/assets/<assetId>.png`, max `1600 x 900`,
   atomic write, deleted only when deleting the board (so undo of `remove_element` always restores
   the image cleanly!).
3. **Resize aspect ratio.** *Approved:* free resize for `shape` / `stroke` / `text` with aspect lock
   for `image` so photos never distort.
4. **Shape defaults.** *Approved:* `strokeWidth = 4.0` page units, unfilled by default (optional
   translucent fill toggle using the selected colour token).
5. **Text fonts & size.** *Approved:* `Hand` (cursive/serif-friendly fallback) and `Print`
   (sans-serif) with sizes `24`, `36`, `48`, `64` page units (default `36`).
6. **Page reorder interaction.** *Approved:* explicit `Move up` / `Move down` 48 dp buttons in the
   `"Pages"` sheet (accessible for TalkBack, keyboard, phones and tablets).

## References

- [contracts/canvas-ops.schema.json](../../contracts/canvas-ops.schema.json)
- [Android Photo Picker](https://developer.android.com/training/data-storage/shared/photopicker)
- [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md),
  [ADR 0008](../adr/0008-op-groups-and-canvas-ops-1-1.md),
  [ADR 0009](../adr/0009-board-level-ops-and-board-delete.md),
  [ADR 0011](../adr/0011-set-page-background-and-canvas-ops-1-3.md),
  [ADR 0012](../adr/0012-set-page-title-and-canvas-ops-1-4.md)
