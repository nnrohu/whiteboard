# Offline beta readiness and Home polish

- Status: Approved by the product owner, 2026-12-24, with all open-question defaults
- Owner: product owner (drafted by A0)
- Sprint: 9 (weeks 17–18)
- Builds on: [Boards and fast open](boards-and-fast-open.md),
  [Classroom essentials](classroom-essentials.md),
  [Teaching elements and page ordering](teaching-elements-and-page-order.md), and
  [Offline classroom power tools](offline-classroom-power-tools.md).
- CanvasOp contract: **no change** (`contracts/canvas-ops.schema.json` remains `1.6`). Zero Room
  schema migrations, zero new dependencies, zero new permissions (`INTERNET`,
  `READ_EXTERNAL_STORAGE`, and `READ_MEDIA_IMAGES` remain absent).

## User goal

A teacher preparing Chalkmate for daily offline beta classes wants to:

1. **Recognise boards at a glance:** see cached 16:9 thumbnail previews on each Home board card
   (with a clean paper placeholder when uncached) without slowing down Home scrolling or cold start.
2. **Start lessons faster:** launch a pre-structured multi-page deck (`Blank`, `Ruled lesson`,
   `Grid math`, `Dot notes`) from a compact **Templates** picker while keeping 1-tap **New board**.
3. **Reuse decks across sections:** duplicate an entire board (title `"<title> copy"`, fresh IDs,
   reusing image assets safely) directly from its Home overflow menu or TalkBack custom actions.
4. **Ship a verified offline beta build:** confirm R8/ProGuard release minification, manifest
   least-privilege checks, backup/restore QA, and a repeatable teacher-beta release checklist.

## Screens

No new top-level screen is added; changes stay inside `feature:home` (backed by pure-Kotlin ports
in `core:domain`, a read-only cache helper in `core:ink`, and wiring in `app`), using Material 3
components, `core:designsystem` tokens, and string resources.

### Home screen (`feature:home`)

- **Board card thumbnail (`HT1`):** compact 16:9 preview inside `HomeBoardItemCard` backed by an
  optional `BoardThumbnailProvider` port (`core:domain`). Displays a downscaled cached dry-page
  PNG (`<= 320 x 180`) when present and a themed paper placeholder when absent. Zero op-log decoding
  during Home scroll (`F9`).
- **Starter templates sheet (`TP1`):** `"Templates"` `48 x 48 dp` trigger in the top bar (and empty
  state) opening a Material 3 modal sheet / dialog offering:
  - `Blank` (1 plain page)
  - `Ruled lesson` (3 ruled pages: `"Warm-up"`, `"Lesson"`, `"Practice"`)
  - `Grid math` (2 grid pages: `"Setup"`, `"Worked examples"`)
  - `Dot notes` (2 dotted pages)
- **Duplicate board action (`BD1`):** `"Duplicate"` menu item in `HomeBoardItemCard`'s overflow
  menu and TalkBack custom actions, creating an independent copy with `"<title> copy"` (truncated
  to 80 Unicode code points) and showing a polite confirmation snackbar.

## Acceptance criteria

### Home thumbnails (`HT1`)

- [ ] **`HT1` Cached thumbnails:** `core:ink` exposes a read-only helper resolving the latest cached
      PNG in `cacheDir/dry_pages/<boardHash>/` (reusing `DryPageDiskCache`'s exact hashing). `app`
      serves downscaled `<= 320 x 180` PNG bytes through an LRU-cached `BoardThumbnailProvider`
      bound in Hilt; `feature:home` decodes off the main thread and shows a paper placeholder on
      cache miss. `coldStartupHomeFiftyBoardsProfile` stays `< 1,000 ms`.

### Starter board templates (`TP1`)

- [ ] **`TP1` Templates:** `BoardTemplate` enum and `CreateBoardFromTemplateUseCase` in
      `core:domain` emit `create_page` (`Author.System(SystemReason.TEMPLATE)`) and optional
      `set_board_title` (`1.2`) ops in one atomic `appendAll` call. Tapping a template opens the
      new board directly on page 1 and persists across force-stop.

### Duplicate board (`BD1`)

- [ ] **`BD1` Duplicate board:** `DuplicateBoardUseCase` clones all pages and elements from the
      source board into a fresh `BoardId`, allocating fresh `PageId`s and `ElementId`s while
      reusing existing `AssetId`s safely (undo-safe via `RoomBoardDeleter`'s cross-board check).
      Title becomes `"<title> copy"` (code-point safe `<= 80` code points). Source board is never
      modified.

### Release readiness, security & verification (`RB1`, `S1`, `X1`, `V1`)

- [ ] **`RB1` Minified release & beta checklist:** `:app:assembleRelease`,
      `:app:checkReleaseNoInternetPermission`, and `:app:checkReleaseNoBenchmarkSeedProvider` pass;
      `docs/release/teacher-beta-checklist.md` documents offline sideload, signing setup (zero
      committed secrets), DPDP/no-account verification, and `.chalkmate` backup/restore QA.
- [ ] **`S1` Least privilege:** zero `INTERNET`, `READ_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES`
      permissions; `file_paths.xml` strictly scoped to `cache-path` `exports/`.
- [ ] **`X1` Accessibility:** every new control has `>= 48 x 48 dp` target, TalkBack labels,
      custom accessibility action for `"Duplicate"`, light/dark Roborazzi screenshots, and Compose
      a11y checks.
- [ ] **`V1` Verification:** unit, architecture, screenshot, `SM-M526B` E2E + minified `benchmark`
      smoke + `StartupBenchmark`, and `Pixel_Tablet` / `Api24_Tablet` checks pass; manual TalkBack
      checklist recorded in `docs/tasks/sprint-9/S9-10-results.md` (`PENDING MANUAL`).

## Out of scope

- AI autopilot, backend services, cloud sync, accounts, `core:network`, `core:ai`.
- ML Kit Digital Ink handwriting recognition (`core:recognition`).
- Play Store listing uploads, signing key generation/storage in git, or crash-reporting SDKs.
- Manual TalkBack walkthrough execution (`S8-12` / `S9-10`) and physical stylus check (`#63`).

## Open questions (approved defaults, 2026-12-24)

1. **Thumbnail source.** *Approved:* reuse `cacheDir/dry_pages/` (zero extra disk bloat, zero
   op-log decoding on Home). Unvisited boards show a clean paper placeholder until first opened.
2. **Duplicate board with images.** *Approved:* share existing `AssetId` (identical to Sprint 8's
   approved `PP1` duplicate-page rule; cross-board delete check protects shared PNGs).
3. **Top bar space at 360 dp.** *Approved:* add a `48 x 48 dp` `"Templates"` icon button beside
   `Import backup` / `Settings` (or inside the empty state and overflow if 360 dp wraps — verified
   visually in Roborazzi).
4. **Template titles.** *Approved:* default board title uses the template name (e.g.
   `"Ruled lesson"`), editable immediately via existing Rename dialog.

## References

- [docs/specs/offline-classroom-power-tools.md](offline-classroom-power-tools.md)
- [docs/adr/0009-board-level-ops-and-board-delete.md](../adr/0009-board-level-ops-and-board-delete.md)
- [docs/adr/0014-reorder-elements-and-canvas-ops-1-6.md](../adr/0014-reorder-elements-and-canvas-ops-1-6.md)
- [Android R8 / shrink resources docs](https://developer.android.com/build/shrink-code)
