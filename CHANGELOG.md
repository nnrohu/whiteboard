# Changelog

All notable changes to Chalkmate are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project intends to adhere to [Semantic Versioning](https://semver.org/spec/v2.0.0.html) once `1.0.0` is tagged.

## [Unreleased]

### Added
- Sprint 15 (`Offline Classroom v0.7`, targeting `v0.7.0` / `versionCode = 6`): circular `RotateLeft`/`RotateRight` icons, `Arrange` icon, `PageThumbnailProvider` port/fake, and Play Store listing draft (`docs/release/play-store-listing.md`).

### Changed
- Synced `CHANGELOG.md` and `README.md` with shipped `v0.1.0`–`v0.6.0` releases, exact 6 allow-listed permissions (`ADR 0015` + `ADR 0016`), and `docs/security/threat-model.md`.

## [0.6.0] - 2026-12-25

### Added
- Compact Board `"Insert"` dropdown menu (`TB2`) on widths `< 600 dp`, keeping `Stylus only` and `Undo`/`Redo` directly accessible while expanded tablets keep flat inline icons.
- Single-element rotation (`RT1`) via `-15°`, `+15°`, `90°`, and `Reset` in `LassoSelectionBar` with polite angle announcements, rotated `LassoHitTest`, consistent Board/Present/PDF/PNG rendering, and single-step Undo/Redo (zero `canvas-ops` bump).
- Offline Notes PDF export options (`PDF4`) in `Share`: **All pages** vs **Current page**, **Board title header**, and **Page numbers**.
- Shipped MASVS and DPDP threat model baseline in `docs/security/threat-model.md` (`SEC1`).

## [0.5.0] - 2026-12-25

### Added
- Offline LaTeX `Equation` blocks (`EQ1`) with live serif preview, quick-insert chips, size/colour pickers, lasso edit, and consistent Board/Present/PDF/PNG rendering.
- Home tag persistence in `.chalkmate` ZIP backups (`TB1`) validated via strict `kotlinx.serialization` `v1`/`v2` manifests.
- Immediate cold-start ML Kit `"Checking…"` state and delayed polite `"Checking language model…"` pill (`HR3`).
- Single-page streaming PDF import (`PI2`) and case-insensitive self-`FileProvider` authority rejection.

## [0.4.0] - 2026-12-25

### Added
- Opt-in on-device English and Hindi handwriting recognition (`HR1`, `HR2`) via ML Kit Digital Ink `19.0.0`, with explicit teacher-triggered pack downloads (`~20 MB` each) in `Settings`.
- Exact 6 allow-listed release permissions documented in [ADR 0015](docs/adr/0015-mlkit-digital-ink-and-network-allowlist.md) and [ADR 0016](docs/adr/0016-mlkit-workmanager-transitive-permissions.md), plus signed GitHub Releases pipeline (`.github/workflows/release.yml`).
- Geometric Ink-to-Shape snapping (`IS1`), Present focus tools (`spotlight`, `curtain`, `quick markup`), and Home board tags (`HT2`).

## [0.2.0] - 2026-12-24

### Added
- Bounded offline PDF page import/annotation (`PI1`, 20-page cap), cross-page in-memory Copy/Paste (`CP1`), and Present lesson timer.

## [0.1.0] - 2026-12-24

### Added
- Multi-module Clean Architecture Android whiteboard (`app`, `core/*`, `feature/*`, `build-logic`, `contracts`, `architecture-tests`).
- Jetpack Ink drawing (`Pen`, `Highlighter`, `Eraser`, `Stylus only`, thickness presets, light/dark themes), multi-page management (`Add`, `Delete`, `Duplicate`, `Clear`, `Reorder`, `Jump`, `Title`, backgrounds), shapes, text (incl. Devanagari), Photo Picker EXIF-stripped images with required `alt`, lasso editing/resize/z-order, Present mode (laser pointer), Settings, Notes PDF & single-page PNG share, Home thumbnails/templates/search/sort/duplicate, and `.chalkmate` backup export/import.
- Append-only Room op log (`contracts/canvas-ops.schema.json` `1.6`), dry-page PNG caching, Navigation 3 routing, Baseline Profile, Macrobenchmarks, Roborazzi screenshot tests, and UI Automator E2E tests.
