# Offline classroom v0.2: PDF import, copy/paste, and Present timer

- Status: Approved by the product owner, 2026-12-24, with all open-question defaults
- Owner: product owner (drafted by A0)
- Sprint: 10 (weeks 19–20)
- Builds on: [Teaching elements and page ordering](teaching-elements-and-page-order.md),
  [Present and canvas editing](present-and-canvas-editing.md),
  [Offline classroom power tools](offline-classroom-power-tools.md), and
  [Offline beta readiness and Home polish](beta-readiness-and-home-polish.md).
- CanvasOp contract: **no change** (`contracts/canvas-ops.schema.json` remains `1.6`). Zero Room
  schema migrations, zero new permissions (`INTERNET`, `READ_EXTERNAL_STORAGE`, and
  `READ_MEDIA_IMAGES` remain absent).
- Dependency note: **zero new dependencies proposed** — Android's built-in
  `android.graphics.pdf.PdfRenderer` (API 21+, `minSdk = 24`), `ActivityResultContracts.OpenDocument`,
  and existing Kotlin coroutines cover all three features without adding APK bloat.

## User goal

A teacher running daily offline classes wants to:

1. **Annotate worksheets and slide decks (`PI1`):** import a local PDF (up to 20 pages) via the
   Android document picker as crisp light-paper pages (`<= 1600 × 900` PNG assets) and draw,
   highlight, or label directly over them offline.
2. **Reuse drawn work across pages (`CP1`):** copy selected strokes, shapes, text, or images from
   the lasso bar and paste them onto another page (or the same page with a slight offset) as one
   undoable batch.
3. **Pace lessons during Present mode (`PT1`):** toggle a compact, non-intrusive lesson timer
   (count-up stopwatch or `5 / 10 / 15 / 30 min` countdown with start, pause, and reset) inside the
   Present HUD without leaving full screen or modifying the board.

## Screens

No new top-level screen is added; changes stay inside `feature:board`, `feature:present`,
`core:domain`, `core:testing`, `core:designsystem`, and `app` wiring, using Material 3 components,
`core:designsystem` tokens, and string resources.

### Board screen (`feature:board`)

- **Import PDF (`PI1`):** `"Import PDF"` action inside the existing `"Pages"` sheet header (and/or
  overflow menu) launching `ActivityResultContracts.OpenDocument` (`application/pdf`). Renders up
  to `20` pages off the main thread via built-in `PdfRenderer`, saves each page PNG via
  `LocalImageAssetStore`, and appends new `1600 × 900` `create_page` + `add_element` (`image`,
  required `alt = "Imported PDF page <n>"`) ops in one atomic undoable batch. Shows polite progress
  and completion/error feedback (e.g. corrupt/password-protected PDF or `> 20` pages truncated with
  notice).
- **Copy / Paste across pages (`CP1`):**
  - `"Copy"` button (`ChalkmateIcons.Copy` or existing `Duplicate`? Dedicated `ContentCopy` icon in
    `core:designsystem`) inside `LassoSelectionBar` storing the selected elements inside an
    in-memory singleton `ElementClipboard` port (`core:domain`).
  - `"Paste"` action shown whenever `ElementClipboard` holds elements (inside the board overflow
    menu / toolbar action and TalkBack accessible), pasting cloned elements with fresh `ElementId`s
    (sharing `AssetId` safely via `RoomBoardDeleter`), centered/offset inside `1600 × 900` page
    bounds so pasted items never clip off-page, committed as one atomic undoable batch (`1.0` single
    or `1.1` grouped).

### Present screen (`feature:present`)

- **Lesson timer HUD (`PT1`):** compact `"Timer"` toggle chip (`48 × 48 dp` target) in the floating
  Present pill HUD opening a lightweight timer strip/popover with:
  - Modes: `Stopwatch` (count-up from `00:00`) and countdown presets `5m`, `10m`, `15m`, `30m`.
  - Controls: `Start` / `Pause`, `Reset`, and `Hide timer` (collapsing the chip back to the running
    `MM:SS` readout while keeping the timer ticking!).
  - Reaching `00:00` switches to an accessible `"Time's up"` indicator (gentle color token + polite
    live-region announcement, **zero** sound/vibration permissions required).
  - Strictly ephemeral `PresentViewModel` state: zero `OpLogWriter`, zero `CanvasOp`s, cleared when
    exiting Present mode.

## Acceptance criteria

### PDF import (`PI1`)

- [ ] **`PI1` Built-in `PdfRenderer` import:** `PdfPageImporter` port in `core:domain` plus
      `ImportPdfPagesUseCase` enforcing `MAX_IMPORT_PDF_PAGES = 20`, validating `pageCount >= 1`,
      cleaning up newly written `AssetId`s on op-log failure, and appending `create_page` +
      `add_element` (`image`) ops in one atomic batch.
- [ ] **`PI1` `app` adapter:** `AppPdfPageImporter` rejects non-`content://` URIs, checks authority,
      opens read-only `ParcelFileDescriptor`, uses `PdfRenderer` on `dispatchers.io`, renders white
      background + `<= 1600 × 900` aspect-preserving PNG (zero `INTERNET`/storage permissions), and
      closes `Page`/`PdfRenderer`/`ParcelFileDescriptor` strictly in `finally`. Password-protected,
      corrupt, and empty PDFs fail cleanly without crashing or leaving partial assets.

### Copy / paste across pages (`CP1`)

- [ ] **`CP1` Clipboard & paste:** `ElementClipboard` interface + `InMemoryElementClipboard` +
      `PasteElementsUseCase` in `core:domain`, reusing `cloneElementWithNewId`. Translates pasted
      elements by a small clamped page-unit offset (`+24, +24` when pasting onto the source page,
      clamped inside `1600 × 900`; `(0, 0)` when pasting onto another page) so elements stay
      visible on-canvas. Single-step undo removes the pasted group cleanly without affecting the
      source page or shared `AssetId`s.

### Present-mode lesson timer (`PT1`)

- [ ] **`PT1` Ephemeral timer:** `PresentTimerState` / `PresentTimerMode` driven inside
      `PresentViewModel` via injected monotonic clock / tick dispatcher (zero `OpLogWriter` usage,
      zero wake-lock permission). `5m`, `10m`, `15m`, `30m`, and `Stopwatch` modes support
      Start/Pause/Reset/Hide and announce `"Time's up"` politely when countdown reaches zero.

### Accessibility, security & verification (`S1`, `X1`, `V1`)

- [ ] **`S1` Least privilege:** zero `INTERNET`, `READ_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES`
      permissions; `file_paths.xml` strictly scoped to `cache-path` `exports/`.
- [ ] **`X1` Accessibility:** every new control has `>= 48 × 48 dp` target, TalkBack labels,
      polite live-region announcements (`"Copied n items"`, `"Pasted n items"`, `"Imported n PDF
      pages"`, `"Time's up"`), light/dark Roborazzi screenshots, and Compose a11y checks.
- [ ] **`V1` Verification:** unit, architecture, screenshot, `SM-M526B` E2E + `StartupBenchmark`,
      `Pixel_Tablet` / `Api24_Tablet` matrix, and `docs/tasks/sprint-10/S10-09-results.md`
      (`PENDING MANUAL`).

## Out of scope

- Multi-page PDF text extraction / editable PDF vector conversion.
- Password-prompt dialog for encrypted PDFs (show clean error message instead).
- Persistent cross-restart clipboard or Android system clipboard PNG/rich-text paste.
- Timer alarm audio, vibration permissions, or background notifications.
- AI autopilot, `core:network`, `core:ai`, and `core:recognition` (candidates for Sprint 11+).

## Open questions (approved defaults, 2026-12-24)

1. **PDF page cap.** *Approved:* `20` pages per import; PDFs with `> 20` pages import the first 20
   and show a polite notice `"Imported first 20 of <total> pages"`.
2. **Where pasted elements land.** *Approved:* same page -> `(+24, +24)` page-unit offset clamped
   inside `1600 × 900`; different page -> exact original coordinates `(0, 0)` offset.
3. **Timer presets & expiry cue.** *Approved:* `Stopwatch`, `5m`, `10m`, `15m`, `30m`; visual +
   TalkBack `"Time's up"` indicator with zero audio/vibration permissions.
4. **Where `"Import PDF"` sits in `feature:board`.** *Approved:* inside the `"Pages"` sheet header
   beside `Duplicate page` / `Clear page` (avoids crowding the primary drawing toolbar at 360 dp).

## References

- [Android `PdfRenderer` API reference](https://developer.android.com/reference/android/graphics/pdf/PdfRenderer)
- [docs/specs/teaching-elements-and-page-order.md](teaching-elements-and-page-order.md)
- [docs/specs/present-and-canvas-editing.md](present-and-canvas-editing.md)
- [docs/specs/offline-classroom-power-tools.md](offline-classroom-power-tools.md)
