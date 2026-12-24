# Offline classroom v0.3: Ink-to-Shape snap, Present focus/markup tools, and Home tags

- Status: Approved by the product owner, 2026-12-24, with all open-question defaults
- Owner: product owner (drafted by A0)
- Sprint: 11 (weeks 21–22)
- Builds on: [Teaching elements and page ordering](teaching-elements-and-page-order.md),
  [Present and canvas editing](present-and-canvas-editing.md),
  [Offline classroom power tools](offline-classroom-power-tools.md),
  [Offline beta readiness and Home polish](beta-readiness-and-home-polish.md), and
  [Offline classroom v0.2](offline-classroom-v2.md).
- CanvasOp contract: **no change** (`contracts/canvas-ops.schema.json` remains `1.6`). Zero Room
  schema migrations, zero new permissions (`INTERNET`, `READ_EXTERNAL_STORAGE`, and
  `READ_MEDIA_IMAGES` remain absent).
- Dependency note: **zero new dependencies proposed** — pure-Kotlin geometry, Compose canvas/gesture
  overlays, and existing `SettingsDataStore` cover all three features.

## User goal

A teacher running daily offline classes wants to:

1. **Clean up rough diagrams quickly (`IS1`):** lasso a hand-drawn stroke and snap it into a crisp
   `Line`, `Arrow`, `Rectangle`, `Ellipse`, or `Triangle` in one undoable step.
2. **Focus student attention and mark up slides temporarily (`PT2`):** use a draggable circular
   Spotlight, a draggable Screen Curtain shade, or ephemeral Quick Markup ink inside Present mode
   without altering the underlying board.
3. **Organize growing lesson libraries (`HT2`):** tag boards (e.g. `"Math"`, `"Grade 8"`, `"Revision"`)
   on Home and filter by tag alongside search and sort.

## Screens

No new top-level screen is added; changes stay inside `core:designsystem`, `core:domain`,
`core:data`, `core:testing`, `core:ink`, `feature:board`, `feature:present`, and `feature:home`,
using Material 3 components, `core:designsystem` tokens, and string resources.

### Board screen (`feature:board`)

- **Snap to shape (`IS1`):** `"Snap to shape"` action (`48 × 48 dp` target, `ChalkmateIcons.ShapeSnap`)
  inside `LassoSelectionBar`, enabled when a single `Element.Stroke` is selected. Runs
  `SnapSelectionToShapeUseCase`:
  - Classifies the stroke via `InkShapeRecognizer` (`DefaultInkShapeRecognizer`) into `LINE`,
    `ARROW`, `RECTANGLE`, `ELLIPSE`, or `TRIANGLE`.
  - When recognized, replaces the stroke with `Element.Shape` (inheriting color token and clamped
    stroke width) via `remove_element` + `add_element` under one page-scoped `groupId` (`ADR 0008`),
    selects the new shape, and announces `"Snapped to <shape>"` politely. Single-step `Undo`
    restores the exact original freehand stroke.
  - When ambiguous, leaves the stroke untouched and announces `"Couldn't recognize a shape"` politely.

### Present screen (`feature:present`)

- **Focus & quick markup tools (`PT2`):** compact `"Tools"` chip (`48 × 48 dp`,
  `ChalkmateIcons.PresentTools`) inside `PresentHudPill` opening a compact `FlowRow` panel above the
  pill (zero clipping on `360 dp` phones):
  - **Spotlight:** toggles a dimmed slide overlay with a draggable circular cutout (`180` page-unit
    radius).
  - **Screen curtain:** toggles a draggable opaque/dim shade (`top` edge cover pulled vertically to
    reveal worksheets gradually).
  - **Quick markup:** toggles ephemeral freehand ink over the slide using `colors.board.laser`
    (`Clear markup` button wipes temporary strokes).
  - All state is strictly ephemeral inside `PresentViewModel` / `InkPresentSurface` (zero
    `OpLogWriter`, zero `CanvasOp`s, zero permissions). Quick markup clears automatically on page
    change, toggle off, or exit.

### Home screen (`feature:home`)

- **Board tags / folders (`HT2`):**
  - Horizontal filter chip strip (`All`, plus sorted distinct tags across boards) under the search
    field whenever at least one board has a tag; composes cleanly with search and sort.
  - `"Manage tags"` action in each board card's overflow menu and TalkBack custom actions opening a
    compact modal dialog with existing tags as toggleable `FilterChip`s and an `"Add tag"` field.
  - Compact tag chips rendered on each board card (max `2` visible chips plus `+n` overflow).
  - Persisted in `SessionSettings.boardTags: Map<BoardId, Set<String>>` via `SettingsDataStore`
    (same pattern as `lastPageByBoard`, zero Room migration / zero contract bump). Deleting a board
    prunes its entry via `SessionSettings.withoutBoard`; duplicating a board copies its tags.

## Acceptance criteria

### Ink-to-Shape snap (`IS1`)

- [ ] Pure-Kotlin `InkShapeRecognizer`, `DefaultInkShapeRecognizer`, and `SnapSelectionToShapeUseCase`
      in `core:domain` accurately recognize canonical `Line`, `Arrow`, `Rectangle`, `Ellipse`, and
      `Triangle` strokes and return `null` on ambiguous scribbles or tiny dots.
- [ ] Atomic `remove_element` + `add_element` share one page-scoped `groupId` (`ADR 0008`); single
      `Undo` restores the exact original stroke.

### Present spotlight, curtain & ephemeral markup (`PT2`)

- [ ] `InkPresentSurface` renders Spotlight cutout, draggable top-down Screen Curtain, and
      ephemeral Quick Markup ink without writing ops or degrading idle frame scheduling.
- [ ] `PresentViewModel` tracks spotlight/curtain/markup state with zero `OpLogWriter` usage;
      page change clears quick markup cleanly.

### Home tags (`HT2`)

- [ ] `SetBoardTagsUseCase` enforces max `5` tags/board, max `24` chars/tag, single-line trimmed
      validation, and case-insensitive deduplication preserving display case.
- [ ] `SettingsDataStore` round-trips `boardTags` cleanly across process restarts; deleting a board
      removes its tags; duplicating a board copies its tags.
- [ ] Tag filtering composes cleanly with Home search and sort on compact phones and tablets.

### Accessibility, security & verification (`S1`, `X1`, `V1`)

- [ ] **`S1` Least privilege:** zero `INTERNET`, `READ_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES`
      permissions; `file_paths.xml` strictly scoped to `cache-path` `exports/`.
- [ ] **`X1` Accessibility:** every new control has `>= 48 × 48 dp` target, TalkBack labels,
      polite announcements, light/dark Roborazzi screenshots, and Compose a11y checks.
- [ ] **`V1` Verification:** unit, architecture, screenshot, `SM-M526B` E2E + `StartupBenchmark`,
      `Pixel_Tablet` / `Api24_Tablet` matrix, and `docs/tasks/sprint-11/S11-09-results.md`
      (`PENDING MANUAL`).

## Out of scope

- Multi-stroke sketch recognition or cloud/ML Kit handwriting recognition (`core:recognition`).
- AI autopilot, `core:network`, `core:ai`, and `feature:autopilot`.
- Persisting tags inside `canvas-ops` or `.chalkmate` ZIP backups (future contract bump if needed).
- Saving Present quick-markup annotations onto the permanent board.

## Open questions (approved defaults, 2026-12-24)

1. **Tag storage.** *Approved:* store in `SettingsDataStore` (`SessionSettings.boardTags`) instead of
   bumping `canvas-ops` to `1.7` (pruned on delete, copied on duplicate).
2. **Tag limits.** *Approved:* max `5` tags per board, max `24` chars each, single-line trimmed,
   case-insensitive dedupe preserving display case; max `2` chips on cards (`+n` overflow).
3. **Spotlight & quick markup.** *Approved:* fixed `180` page-unit spotlight radius; single
   high-contrast ink color (`colors.board.laser`); quick markup clears on page switch or exit.
4. **Shape snap scope.** *Approved:* single selected `Element.Stroke` only; returns
   `"Couldn't recognize a shape"` politely on ambiguous strokes.

## References

- [docs/specs/teaching-elements-and-page-order.md](teaching-elements-and-page-order.md)
- [docs/specs/present-and-canvas-editing.md](present-and-canvas-editing.md)
- [docs/specs/offline-classroom-v2.md](offline-classroom-v2.md)
- [docs/adr/0008-op-groups-and-canvas-ops-1-1.md](../adr/0008-op-groups-and-canvas-ops-1-1.md)
