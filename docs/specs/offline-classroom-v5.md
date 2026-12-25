# Offline Classroom v0.5 (Equation blocks, Backup Tags, ML Kit & PDF Hardening) — Sprint 13 (`v0.5.0`)

- Status: **Approved by the product owner, 2026-12-25** (incl. open-question defaults)
- Owner: product owner (drafted by A0)
- Sprint: 13 (weeks 25–26), targeting signed **`v0.5.0`** (`versionCode = 4`)
- Builds on: [On-device Handwriting-to-Text (`v0.4.0`)](handwriting-recognition-v1.md) and
  [Offline classroom v0.3](offline-classroom-v3.md).
- CanvasOp contract: **no change** (`contracts/canvas-ops.schema.json` remains `1.6`; `Element.Equation` already exists).
- Room schema: **no migrations**.
- New dependencies: **none** (pure-Kotlin equation formatter & Android `StaticLayout`/`Canvas`; JDK `java.util.zip` + existing `kotlinx.serialization`).
- Permissions: **no change** (exact 6 allow-listed permissions from [ADR 0015](../adr/0015-mlkit-digital-ink-and-network-allowlist.md) and [ADR 0016](../adr/0016-mlkit-workmanager-transitive-permissions.md)).

## User goal

Teachers running Chalkmate offline in classrooms want to:

1. **Insert and edit maths equations offline (`EQ1`):** place crisp, editable `Element.Equation` blocks (fractions, square roots, superscripts/subscripts, Greek symbols, common operators) directly on a board page without needing any backend, API keys, or WebView.
2. **Keep Home tags when backing up/restoring boards (`TB1`):** export and import `.chalkmate` ZIP backups preserving up to 5 board tags while staying 100% compatible with legacy `v1` backups.
3. **Get honest feedback on first handwriting model lookup (`HR3`):** see `"Checking…"` / `"Checking language model…"` during cold ML Kit MDD initialization (`> 5 s` on mid-range phones), cache verified status in memory, and never silently swallow checked `MlKitException` errors.
4. **Harden PDF page imports (`PI2`):** close both low-severity A9 hardening notes from PR `#226` by streaming PDF pages one at a time into `LocalImageAssetStore` (avoiding buffering up to 20 PNGs in RAM) and rejecting Chalkmate's own `FileProvider` authority.

## Screens & modules

No new top-level screen is added; changes stay inside `core:designsystem`, `core:domain`, `core:ink`, `core:recognition`, `core:data`, `core:testing`, `feature:settings`, `feature:board`, `app/`, and `e2e/`.

### Equation blocks (`EQ1`, `core:ink` + `feature:board`)

- Uses existing `Element.Equation(id, bounds, latex, style)` (`latex` `1..5000` chars, `TextStyle`).
- **Offline formatter & renderer (`core:model` + `core:ink`):** pure-Kotlin `EquationFormatter` in `core:model` (shared by `core:ink` Canvas rendering and `feature:board` live preview with zero dependency changes; `core:ink` depends only on `core:model`) + `NonStrokeElementRenderer` in `core:ink` render classroom LaTeX offline across Board, Present, PDF, and PNG exports identically:
  - Supported subset: `\frac{a}{b}`, `\sqrt{x}`, superscripts (`^2`, `^{10}`), subscripts (`_i`, `_{n+1}`), Greek letters (`\pi`, `\alpha`, `\beta`, `\gamma`, `\theta`, `\Delta`, `\Sigma`, `\lambda`, `\mu`, `\sigma`, `\omega`), and operators (`\times`, `\div`, `\pm`, `\leq`, `\geq`, `\neq`, `\approx`, `\infty`, `\rightarrow`, `\sum`, `\int`, `\degree`).
  - Nested simple expressions and graceful fallback to raw LaTeX text for unsupported commands (never drops user input or crashes).
- **Toolbar & editor dialog (`feature:board`):**
  - `"Equation"` button (`ChalkmateIcons.Equation`, `>= 48 × 48 dp`) in `BoardToolbar`.
  - Accessible modal dialog with `LaTeX` input (`1..5000` chars + counter), live formatted preview, quick-insert chip row (`\frac{}{}`, `\sqrt{}`, `^2`, `_i`, `\pi`, `\times`, `\pm`, `\leq`, `\geq`, `\theta`), colour palette, and text size selector.
  - Existing `LassoSelectionBar` enables `"Edit"` for a single selected `Element.Equation`, and supports move, resize, z-order, copy/paste, duplicate, delete, and single-step `Undo`/`Redo`.

### Home tags in `.chalkmate` backups (`TB1`, `core:data`)

- Upgrade `manifest.json` parser in `BoardBackupHelpers.kt` from regex to strict `kotlinx.serialization` (`BackupManifest(format, version, tags = emptyList())`, `ignoreUnknownKeys = false`):
  - **Version `1` (legacy):** imports cleanly with `tags = emptyList()`. Exports stay `version = 1` (no `"tags"` key) when a board has no tags, preserving backwards compatibility for older builds.
  - **Version `2`:** exports `"tags": [...]` (normalized via `BoardTags`) when the board has `>= 1` tag. On import, validates every tag against `BoardTags` rules (max `5` tags, max `24` chars, rejecting malformed/oversized entries) and saves them onto the newly remapped `BoardId`.

### Cold ML Kit MDD check & error hardening (`HR3`, `core:domain`, `core:recognition`, `feature:settings`, `feature:board`)

- Add `HandwritingModelState.Checking` so `SettingsHandwritingSection` shows `"Checking…"` with a subtle progress indicator while ML Kit's initial MDD lookup runs.
- Cache verified `isModelDownloaded` boolean per language in memory inside `MlKitHandwritingModelManager` (invalidated on `downloadModel` and `deleteModel`) so repeat `"Convert to text"` taps are instant.
- Change `RecognizeStrokesToTextUseCase.convertWhenReady` to catch `Exception` (still rethrowing `CancellationException`) so checked `MlKitException` errors degrade cleanly to `ModelNotDownloaded` instead of disappearing.
- Show a polite `"Checking language model…"` pill in `feature:board` when a conversion lookup runs longer than `300 ms`.
- Add `core:recognition/src/androidTest/kotlin/com/chalkmate/core/recognition/MlKitRecognitionInstrumentedTest.kt` verifying real Android runtime initialization without auto-downloading models.

### `AppPdfPageImporter` A9 hardening (`PI2`, `core:domain`, `app/`)

- Add `PdfPageStreamImporter` port in `core:domain` plus streaming `ImportPdfPagesUseCase` overload/constructor (keeping existing non-streaming constructor working via open/closed adapter).
- Implement `PdfPageStreamImporter` in `AppPdfPageImporter` so each rendered page PNG is passed to `LocalImageAssetStore.putPng(...)` and released before rendering the next page (peak memory drops from up to `20 × 16 MiB` to `1 × 16 MiB`).
- Reject Chalkmate's own `FileProvider` authority (`${context.packageName}.fileprovider`) via `isAllowedExternalPdfUri(scheme, authority, selfAuthority)` in production `AppPdfPageImporter`.

## Acceptance criteria

- [ ] `Element.Equation` inserts, previews, renders identically across Board/Present/PDF/PNG, edits, moves, resizes, copies/pastes, duplicates, deletes, and undoes/redoes in one step; unsupported LaTeX falls back cleanly to raw text.
- [ ] `.chalkmate` ZIP backups preserve tags (`v2`) when present, stay `v1` when untagged, still import legacy `v1` backups, and reject malformed/oversized tag arrays.
- [ ] Cold ML Kit check shows `"Checking…"` in Settings and `"Checking language model…"` on Board (`> 300 ms`), caches verified download status in memory, catches checked `MlKitException` cleanly, and passes `core:recognition` instrumented test on device.
- [ ] `AppPdfPageImporter` rejects self `FileProvider` authority and streams pages one at a time into `LocalImageAssetStore` (zero 20-page RAM buffering).
- [ ] Zero `canvas-ops` bump (`1.6`), zero Room migrations, zero new dependencies, exact 6 allow-listed permissions.
- [ ] Every new control is `>= 48 × 48 dp` with TalkBack labels, Compose a11y checks, and light/dark Roborazzi screenshots.
- [ ] `S13-09` passes `OfflineV5E2eTest`, `SM-M526B` + `StartupBenchmark` (cached TTFD `< 1,000 ms`), `core:recognition` androidTest, `Pixel_Tablet` (API 36), and `Api24_Tablet` (API 24); `S13-10` commits `PENDING MANUAL` checklist and cuts signed `v0.5.0` (`versionCode = 4`).

## Out of scope

- Cloud/AI Autopilot (`core:network`, `core:ai`, `feature:autopilot`, `backend/`).
- Symbolic math solving / SymPy evaluation (lives in future `backend/tools`).
- Full TeX engine (matrices, TikZ, commutative diagrams, custom macros) or WebView KaTeX/MathJax rendering.
- Additional handwriting languages beyond `en` and `hi` or multi-stroke shape recognition.
- `S12-09` manual TalkBack/handwriting walkthrough and `#63` hardware checks (tracked separately).

## Open questions (proposed defaults)

1. **Backup manifest versioning for tags:** *Default:* keep `version = 1` when exporting untagged boards and emit `version = 2` with `"tags": [...]` only when tags exist, while accepting both `1` and `2` on import.
2. **Equation rendering approach:** *Default:* zero-dependency pure-Kotlin formatter + native `Canvas`/`StaticLayout` (no WebView, zero APK bloat, offline-safe).
3. **Equation placement:** *Default:* insert centered near the visible page center (or tapped point if placed via Equation tool), default size `48`, colour inheriting the active pen colour.
4. **Release cadence:** *Default:* bump to `versionName = "0.5.0"`, `versionCode = 4` at `S13-10` and publish signed GitHub Release `v0.5.0`.
