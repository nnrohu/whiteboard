# Offline Classroom v0.7 (Compact Arrange Menu, Page Thumbnails, Baseline Profile, Release Docs) — Sprint 15 (`v0.7.0`)

- Status: **Approved by the product owner, 2026-12-25** (incl. open-question defaults)
- Owner: product owner (drafted by A0)
- Sprint: 15 (weeks 29–30), targeting signed **`v0.7.0`** (`versionCode = 6`)
- Builds on: [Offline Classroom v0.6 (`v0.6.0`)](offline-classroom-v6.md)
- CanvasOp contract: **no change** (`contracts/canvas-ops.schema.json` remains `1.6`).
- Room schema: **no migrations**.
- New dependencies: **none**.
- Permissions: **no change** (exact 6 allow-listed permissions from [ADR 0015](../adr/0015-mlkit-digital-ink-and-network-allowlist.md) and [ADR 0016](../adr/0016-mlkit-workmanager-transitive-permissions.md)).

## User goal

Teachers using Chalkmate offline daily want to:

1. **Reach Delete/Clear/Arrange cleanly on phones (`LS7`):** on compact widths (`< 600 dp`), keep `Edit`/`Snap`/`Convert`, `Copy`, `Duplicate`, `Delete`, and `Clear` immediately visible on `LassoSelectionBar` by collapsing z-order (`Bring to front`, `Send to back`) and rotation (`-15°`, `+15°`, `90°`, `Reset`) into an accessible `"Arrange"` dropdown menu — and replace U-turn `RotateLeft`/`RotateRight` icons with unmistakable circular rotation arrows.
2. **Identify slides visually in `"Pages"` (`PG1`):** see cached 16:9 mini-thumbnails (with paper-background placeholder fallback, zero op-log decode) inside the Board `"Pages"` jump sheet.
3. **Keep startup snappy (`BP1`):** regenerate `baseline-prof.txt` and `startup-prof.txt` (last generated in Sprint 4 `0878abb`) covering Board, Home, Present, and Share hot paths.
4. **Ship accurate public docs & Play Store readiness (`DOC1`):** sync `CHANGELOG.md` and root `README.md` through `v0.7.0`, and author `docs/release/play-store-listing.md` aligned with [threat-model.md](../security/threat-model.md).

## Detailed requirements

### Compact `"Arrange"` menu & rotation icons (`LS7`, `core:designsystem` + `feature:board`)

- `core:designsystem` (`ChalkmateClassroomIcons.kt`):
  - Redraw `ChalkmateIcons.RotateLeft` and `ChalkmateIcons.RotateRight` as circular rotation arrows visually distinct from `Undo`/`Redo`.
  - Add `ChalkmateIcons.Arrange` (stacked layers / arrange glyph, `24 dp` stroked icon).
- `feature:board`:
  - Add `compactArrangeMenu: Boolean` (`maxWidth < CompactWidthBreakpoint`) to `BoardLayoutConfiguration` (`BoardLayoutSpec.kt`).
  - On compact widths (`compactArrangeMenu == true`), replace inline `Bring to front`, `Send to back`, `-15°`, `+15°`, `90°`, and `Reset` buttons in `LassoSelectionBar` with one `>= 48 × 48 dp` `"Arrange"` icon button (`ChalkmateIcons.Arrange`) opening a `DropdownMenu` listing eligible actions (`Bring to front`, `Send to back`, `Rotate left 15 degrees`, `Rotate right 15 degrees`, `Rotate 90 degrees`, `Reset rotation` — disabled when at `0°`).
  - Expanded tablets (`>= 600 dp`) keep flat inline buttons with zero extra tap.

### Page thumbnail previews in `"Pages"` sheet (`PG1`, `core:domain` + `core:ink` + `app/` + `feature:board`)

- `core:domain`: add `fun interface PageThumbnailProvider { suspend fun getThumbnailPng(boardId: BoardId, pageId: PageId): ByteArray? }` (strictly cache-only; never decodes op logs).
- `core:testing`: add `FakePageThumbnailProvider`.
- `core:ink` + `app/`: implement `PageThumbnailProvider` reusing `cacheDir/dry_pages/<hash>/` (matching Home's `BoardThumbnailProvider`, returning `null` on cache miss or read error, rethrowing `CancellationException`). Bind in `AppModule`.
- `feature:board`: load cached thumbnails asynchronously on `dispatchers.io` when the `"Pages"` sheet opens (or keep `Map<PageId, ByteArray>` in transient sheet state) and show a crisp `16:9` bordered thumbnail (or paper-background placeholder matching `page.background`) next to each page row.

### Baseline Profile refresh (`BP1`, `baselineprofile/` + `app/src/main/generated/baselineProfiles/`)

- Regenerate `baseline-prof.txt` and `startup-prof.txt` covering Board, Home, Present, and Share hot paths (last updated Sprint 4 `0878abb`).
- Re-run `StartupBenchmark` on `SM-M526B` and compare `TTID`/`TTFD` against Sprint 14 (`304–314 ms` / `434–572 ms`).

### Docs & Play Store readiness (`DOC1`, `CHANGELOG.md`, `README.md`, `docs/release/play-store-listing.md`)

- Update `CHANGELOG.md` from Sprint 4 `[Unreleased]` through `v0.6.0` / `v0.7.0` (removing the stale `"no INTERNET permission"` line and referencing `ADR 0015`/`0016` and `threat-model.md`).
- Update root `README.md` with current shipped Offline Classroom features, download link (`Releases`), permission summary, and testing commands.
- Add `docs/release/play-store-listing.md` containing Play Store short/full descriptions, exact Data safety form answers matching `docs/security/threat-model.md` (ML Kit `19.0.0` diagnostic metrics, zero student accounts, zero board uploads), privacy-policy draft, and store-asset checklist.

## Acceptance criteria

- [ ] `RotateLeft`/`RotateRight` are circular rotation arrows distinct from `Undo`/`Redo`, and `ChalkmateIcons.Arrange` exists with token tests.
- [ ] On compact widths (`< 600 dp`), `LassoSelectionBar` collapses z-order + rotation under `"Arrange"` (`>= 48 × 48 dp`), keeping `Delete` and `Clear` reachable without excessive horizontal scrolling; tablets keep flat inline buttons.
- [ ] Opening the `"Pages"` jump sheet displays cached `16:9` thumbnails for visited pages and calm paper placeholders for unvisited pages, with zero op-log decode.
- [ ] `baseline-prof.txt` and `startup-prof.txt` are regenerated and verified via `StartupBenchmark` (`Invalid component registrar: 0`, cached TTFD `< 1,000 ms`).
- [ ] `CHANGELOG.md`, `README.md`, and `docs/release/play-store-listing.md` match the shipped `v0.7.0` codebase and `threat-model.md`.
- [ ] Zero `canvas-ops` bump (`1.6`), zero Room migrations, zero new dependencies, exact 6 allow-listed permissions.
- [ ] `S15-07` passes `OfflineV7E2eTest`, `SM-M526B`, `Pixel_Tablet` (API 36), and `Api24_Tablet` (API 24); `S15-08` commits `PENDING MANUAL` checklist and cuts signed `v0.7.0` (`versionCode = 6`).

## Out of scope

- AI Autopilot (`core:network`, `core:ai`, `feature:autopilot`, `backend/`).
- Live on-the-fly op-log rendering for unvisited `"Pages"` thumbnails (`cache-only` approved).
- `S12-09`/`S13-10`/`S14-09` manual checklists and `#63` hardware checks (tracked separately).

## Open questions (approved defaults)

1. **`LS7` rule:** collapse z-order + rotation under `"Arrange"` on `< 600 dp` phones only; keep flat icons on tablets.
2. **`PG1` scope:** cache-only (zero extra op-log decoding on sheet open; unvisited pages show the page-background colour placeholder).
3. **Release cadence:** bump to `versionName = "0.7.0"`, `versionCode = 6` at `S15-08` and publish signed GitHub Release `v0.7.0`.
