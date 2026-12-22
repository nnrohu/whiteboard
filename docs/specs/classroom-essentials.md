# Classroom essentials (offline)

- Status: Approved by the product owner, 2026-12-22, with every open-question proposal (see
  [Open questions](#open-questions))
- Owner: product owner (drafted by A0)
- Sprint: 5 (weeks 9-10)
- Builds on: [Board core](board-core.md), [Board essentials v2](board-essentials-v2.md),
  [Boards and fast open](boards-and-fast-open.md) and
  [Zoom and fast first open](zoom-and-fast-first-open.md). Everything there still holds unless
  this spec changes it.
- CanvasOp contract: bumps `contracts/canvas-ops.schema.json` from `1.2` to `1.3` via
  [ADR 0011](../adr/0011-set-page-background-and-canvas-ops-1-3.md), adding the undoable page-level
  `set_page_background` op (`plain`, `ruled`, `grid`, `dots`). Existing ops stay at `1.0`, `1.1`
  and `1.2`.

## User goal

A teacher wants to:

1. **Write on familiar paper:** choose `plain`, `ruled`, `grid` or `dots` backgrounds per page
   (board-core open question 4) so handwriting stays straight, maths graphs line up and new pages
   can start on the teacher's preferred paper.
2. **Jump straight to any page:** open a page list by tapping `"Page n of m"` (board-core open
   question 11) instead of tapping Next/Previous ten times during a lesson.
3. **Hand out notes offline:** export the current board as a multi-page Notes PDF and share it
   through Android's share sheet, with zero internet connection and no new library.
4. **Set personal defaults:** pick theme mode (`System`, `Light`, `Dark`), default background for
   new pages and default stylus-only input in a dedicated Settings screen.
5. **Close Sprint 4 carry-overs:** finish the deferred emulator matrix (`S4-17`), manual TalkBack
   walkthroughs (`S4-18`) and remaining shared-icon cleanup (`HomeIcons.kt`, `BoardIcons.kt`).

## Screens

The design export in [docs/design/](../design/README.md) is a reference only:
`share-phone-light.png` / `share-phone-dark.png` show an after-class screen including AI outputs
that are out of scope here, and Settings has no mockup yet. Screens use Material 3 components,
`core:designsystem` tokens and string resources.

### Board screen (`feature:board`)

- **Page background control:** a `"Page background"` button in the page bar (48 x 48 dp target)
  opens a picker offering `Plain`, `Ruled`, `Grid` and `Dots`, showing which one is active.
- **Direct page jump:** `"Page n of m"` becomes a clickable button (48 dp minimum height) opening
  a page list sheet listing every page (`Page 1` ... `Page m`, optional title, background name and
  item count; current page marked). Tapping a page jumps there, keeps the zoom level at top-left
  ([ADR 0010](../adr/0010-viewport-is-view-state.md)) and closes the sheet.
- **Share entry:** a `"Share PDF"` icon button in the page bar opens `feature:share` for the
  current board (see open question 7).
- **Settings entry:** proposed in the page bar alongside `"All boards"` / `"Share PDF"` (see open
  question 7).
- **The page:** renders the active `PageBackground` in page units (`1600 x 900`) behind dry and wet
  ink at fit zoom and while zoomed in, in both light and dark themes.

### Home screen (`feature:home`)

- **Settings entry:** a `"Settings"` icon button in the top app bar opens `feature:settings`.
- **Share entry (proposed):** a `"Share PDF"` custom action / overflow item on each board row opens
  `feature:share` for that board (see open question 7).

### Share screen (`feature:share`)

- Shows the board title (or fallback timestamp title), page count and paper summary (`A4 landscape`,
  light paper for printing; see open question 5).
- Primary action: **"Export & share PDF"** generates the PDF offline on a background dispatcher,
  shows progress while rendering, then opens Android's share sheet (`Intent.ACTION_SEND`,
  `application/pdf`).
- Clear error state with retry if PDF generation fails (e.g. out of storage, corrupt op log).
- Back button returns to the previous screen (`Board` or `Home`).

### Settings screen (`feature:settings`)

- **Appearance — Theme:** `System` (default), `Light` or `Dark`. Takes effect immediately across
  the whole app without restarting.
- **New pages — Default background:** `Plain` (default), `Ruled`, `Grid` or `Dots` (used by
  `create_page` when adding a new page or creating a new board; see open question 3).
- **Input — Stylus only:** switch synced with the board's stylus-only setting (single source of
  truth in `SessionSettings`; see open question 6).
- **About / Privacy note:** concise offline statement ("Boards stay on this device").
- Back button returns to the previous screen (`Home` or `Board`).

## Acceptance criteria

### Page backgrounds

- [ ] **Four backgrounds:** `plain`, `ruled`, `grid` and `dots` render identically in page units
      (`1600 x 900`) on the fit-zoom page, when zoomed in (100%-400%), in saved page images and in
      exported PDFs (open question 8).
- [ ] **Light and dark themes:** pattern colours come from `core:designsystem` tokens
      (`board.patternLine`, `board.patternDot`) in both themes, subtle enough not to obscure ink or
      highlighters. Highlighter compositing ([ADR 0007](../adr/0007-board-ink-route-and-highlighter-compositing.md))
      remains unchanged.
- [ ] **Changing an existing page (if Q1 = a):** writes a validated `set_page_background` op
      (`canvas-ops 1.3`, ADR 0011) through the single op-log write path
      ([ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md)). Undo restores the previous
      background and redo reapplies it (open question 2). Replaying the log reproduces the exact
      background after process death.
- [ ] **Saved page cache invalidation:** `PageBackground` is folded into `DryPageImageKey`,
      `computeDryPageFingerprint` and `DryPageCacheKey` (and zoomed tile keys), so switching a
      page's background never flashes a stale image from the previous background.
- [ ] **New pages and new boards:** default to `defaultPageBackground` from Settings (`plain` out
      of the box; open question 3).
- [ ] **No room migration:** `canvas_ops` already stores JSON payloads indexed by `page_id`, so
      `PageOpReader` and `PageRevisionReader` include `set_page_background` with no database schema
      change.

### Direct page jump

- [ ] Tapping `"Page n of m"` opens a modal sheet listing all pages in board order (open question
      4).
- [ ] Each row shows page number (and title if set), background label, item count and selected
      state for the current page, with a minimum 48 dp touch target.
- [ ] Selecting a page switches to it, preserves zoom level at top-left (ADR 0010), closes the
      sheet and announces `"Page n of m, k items"`.
- [ ] Disabled while the board is loading or corrupt.
- [ ] Opening the page list never decodes or renders thumbnails for off-screen pages (keeps memory
      and frame timing low).

### Offline Notes PDF export

- [ ] **Offline & zero new libraries:** uses Android's `android.graphics.pdf.PdfDocument`
      (API 19+, within `minSdk = 24`) inside `core:ink` so PDF strokes use the exact
      `CanvasStrokeRenderer` + `InkStrokeMapper` + `PageBackground` renderer used on screen.
      Adds **no** `INTERNET` permission and **no** third-party dependency.
- [ ] **Module boundaries:** `core:domain` defines pure-Kotlin `BoardPdfExporter` and `ExportedPdf`
      (no `android.net.Uri`). `core:ink` exposes `InkPdfExporter` writing to a `File`. `app` binds
      `BoardPdfExporter`, writes to `cacheDir/exports/`, serves the file via `FileProvider`
      (`${applicationId}.fileprovider`) and launches `Intent.ACTION_SEND` (`application/pdf`,
      `FLAG_GRANT_READ_URI_PERMISSION`). `feature:share` never imports `core:ink`, `core:data` or
      another feature.
- [ ] **Fidelity:** exports every page in board order using light paper for printing (open question
      5), preserving stroke colour tokens, width, pressure, highlighter compositing and page
      background.
- [ ] **No cold-start or cache leak:** export runs on an injected IO/Default dispatcher. Previous
      exported PDFs in `cacheDir/exports/` are pruned on export and covered by app-private cache
      cleanup (auto-excluded from Auto Backup).
- [ ] **Corrupt board handling:** shows a clear error state and never shares a partial or empty
      PDF.

### Settings

- [ ] **Persistence:** `themeMode` (`SYSTEM`, `LIGHT`, `DARK`), `defaultPageBackground`
      (`PLAIN`, `RULED`, `GRID`, `DOTS`) and `stylusOnly` persist across rotation and process death
      in the existing `SessionSettings` DataStore (`chalkmate_session_settings`; open question 6)
      on the injected `@ApplicationScope`.
- [ ] **Backwards compatible:** missing preference keys decode to `SYSTEM`, `PLAIN` and `false`
      without clearing existing session data.
- [ ] **Immediate theme update:** changing Theme updates `ChalkmateTheme(darkTheme = ...)` on the
      next frame across Home, Board, Share and Settings, without losing the back stack or viewport.
- [ ] **Cold start speed:** first frame does not block on DataStore reads; startup benchmarks
      (`coldStartupEmptyBoard`, `coldStartupHomeFiftyBoards`, `coldStartupSeededBoard`) stay under
      `1,000 ms` on `SM-M526B`.

### Saving and offline

- [ ] Every feature in this spec works completely offline with zero network permissions.
- [ ] Killing the app mid-session loses no saved background change or setting.

### Accessibility

- [ ] Every new icon button, picker item, page-list row and settings toggle has a 48 x 48 dp minimum
      target, clear content/state description and TalkBack support (`selected` / `checked` roles).
- [ ] Text meets 4.5:1 and interactive icons meet 3:1 contrast in both light and dark themes.
- [ ] **Tests:** Compose screenshot tests (light + dark) and accessibility checks for:
      - `feature:board` background picker and page-jump sheet;
      - `feature:share` ready, exporting and error states;
      - `feature:settings` screen.
- [ ] Manual TalkBack walkthrough covers Sprint 4 carry-overs (`C1`, `X6`) plus Sprint 5 flows
      (background change, page jump, PDF export trigger and Settings).

### Sprint 4 carry-overs and icon cleanup

- [ ] **`S4-17` emulator matrix:** `:app`, `:e2e` and `:core:ink` run on `Pixel_Tablet` (API 36),
      `Api24_Tablet` (API 24) and `Pixel_10` (phone emulator) **only when PO authorizes booting
      emulators**, with results recorded in `docs/tasks/sprint-4/S4-17-results.md`.
- [ ] **`S4-18` TalkBack walkthroughs:** `C1` (boards & navigation) and `X6` (zoom & pan) completed
      on a physical device and recorded with model and Android version.
- [ ] **Shared icon cleanup:** remove hard-coded size/colour from `HomeIcons.kt` and move
      remaining shared vectors from `BoardIcons.kt` into `ChalkmateIcons` in `core:designsystem`.

## Before builders start

These merge before the tasks that need them (plan, section 5: contract first).

1. **Product owner approves this spec and Open questions 1-9.**
2. **ADR 0011 + `canvas-ops 1.3` (A0, if Q1 = a):** define `set_page_background`, add valid and
   invalid JSON fixtures in `contracts/fixtures/canvas-ops/`, and verify `:contracts:test`.
3. **Domain contracts (A0):** add `ThemeMode`, extend `SessionSettings` with `themeMode` and
   `defaultPageBackground`, add `SetPageBackgroundUseCase` (if Q1 = a), `BoardPdfExporter` /
   `ExportedPdf` and Settings use cases in `core:domain`.
4. **Tokens and shared icons (A1):** add `board.patternLine`, `board.patternDot` tokens (light +
   dark), sheet dimension tokens and shared icons (`Settings`, `Share`, `PageList`, backgrounds,
   migrated `HomeIcons` / `BoardIcons` vectors) in `core:designsystem`.
5. **No new libraries:** `PdfDocument`, `FileProvider`, Material 3 and DataStore already exist in
   the project toolchain and `gradle/libs.versions.toml`.

## Out of scope

- Any AI assistant, backend gateway, cloud sync, accounts or login.
- Shapes, text tool, equations, image insertion or handwriting recognition.
- Reordering pages or editing page titles in the page list.
- Live thumbnail previews inside the page-jump sheet (revisit later if teachers ask for them).
- Exporting a subset of pages, exporting PNG images, dark-theme PDF toggle, or direct WhatsApp /
  Classroom SDK integrations (Android's share sheet handles destination apps).
- Present mode (`feature:present`) and Autopilot (`feature:autopilot`).
- Hardware issue `#63` (physical active-stylus tablet check, optional projector check and
  board-core Open Question 2 reference device models).
- Encryption at rest for `cacheDir/exports/` or `cacheDir/dry_pages/` (tracked with `#91` follow-up
  when accounts land).

## Open questions

Each had a proposal. On 2026-12-22 the product owner approved the spec and accepted every proposal;
the decisions are below.

1. **`canvas-ops 1.3` (`set_page_background`) vs create-only backgrounds.**
   *Proposal: **(a)** add page-level `set_page_background` in `canvas-ops 1.3` (via ADR 0011).*
   Existing ops stay at `1.0` / `1.1` / `1.2` (writers use the lowest version describing the op),
   and only `set_page_background` emits `1.3`. Teachers expect to switch a blank page to ruled or
   grid mid-lesson without deleting and recreating it. Alternative (b): choose background only inside
   `create_page` (no schema change, much weaker UX).
2. **Is `set_page_background` undoable (and groupable)?**
   *Proposal: undoable (`revertsOpId` allowed; inverse restores previous `background`), single
   ungrouped op.* Matches `create_page` and keeps every accidental tap reversible with Undo.
   Alternative: non-undoable like `set_board_title` (ADR 0009).
3. **Default new-page background.**
   *Proposal: `plain`.* Matches Sprints 1-4 and existing tests; teachers can switch it to `ruled`,
   `grid` or `dots` in Settings.
4. **Page-jump sheet: text list vs rendered thumbnails.**
   *Proposal: text list (page number, optional title, background label, item count).* Instant open,
   zero off-screen op decoding or bitmap memory, works cleanly on 20+ page boards on API 24 and
   `SM-M526B`. Thumbnails can be a follow-up if needed.
5. **PDF page size, margins and theme.**
   *Proposal: A4 landscape (`842 x 595 pt`) with `24 pt` margin, scaling `1600 x 900` to fit
   centered, always rendered with light paper (`LightChalkmateColors`).* Prints cleanly on standard
   school printers without dark ink waste or clipped edges. Alternative: borderless `16:9` PDF
   (`842 x 474 pt`) or matching the current light/dark theme.
6. **Where Settings live in storage (and cold-start theme flash).**
   *Proposal: extend existing `SessionSettings` (`chalkmate_session_settings` DataStore) with
   `themeMode` and `defaultPageBackground`, keeping `stylusOnly` as the single source of truth.*
   Avoids a third DataStore file on cold start; first frame uses system theme until DataStore emits
   so TTFD does not regress. Alternative: separate `AppSettingsRepository` DataStore file.
7. **Where Settings and Share buttons appear.**
   *Proposal: `Settings` in `Home` top app bar AND `Board` page bar; `Share PDF` in `Board` page
   bar AND as an action/overflow item on `Home` board rows.* Lets teachers reach both screens from
   either place with one tap. Alternative: `Settings` on `Home` only, `Share PDF` on `Board` only.
8. **Page background pattern spacing.**
   *Proposal: fixed page-unit spacing (`1600 x 900`): `ruled` = horizontal lines every `60` units
   (optional subtle margin line excluded for now), `grid` = `50 x 50` units, `dots` = `50 x 50`
   grid of dots (`radius = 2` units).* Scales cleanly across phones, tablets, zoom levels and PDFs.
9. **PDF export page scope and share cache.**
   *Proposal: export all pages of the board to `cacheDir/exports/` via `FileProvider` and prune old
   exports on the next export / startup cleanup.* Keeps the Share UI one-tap simple; no page-range
   picker in Sprint 5.

## References

- [Android `PdfDocument`](https://developer.android.com/reference/android/graphics/pdf/PdfDocument)
- [Android `FileProvider`](https://developer.android.com/reference/androidx/core/content/FileProvider)
- [Sharing a file](https://developer.android.com/training/secure-sharing-with-intent/share-file)
- [Send simple data to other apps (`ACTION_SEND`)](https://developer.android.com/training/sharing/send)
- [Preferences DataStore](https://developer.android.com/topic/libraries/architecture/datastore)
- [Board core spec](board-core.md) (open questions 4 and 11)
- [Sprint 4 review and carry-overs](../tasks/sprint-4/sprint-4-review.md)
- [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md),
  [ADR 0007](../adr/0007-board-ink-route-and-highlighter-compositing.md),
  [ADR 0008](../adr/0008-op-groups-and-canvas-ops-1-1.md),
  [ADR 0009](../adr/0009-board-level-ops-and-board-delete.md),
  [ADR 0010](../adr/0010-viewport-is-view-state.md)
