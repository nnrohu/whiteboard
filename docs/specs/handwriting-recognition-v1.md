# On-device Handwriting-to-Text (`EN` / `HI`) — Sprint 12 (`v0.4.0`)

- Status: **Approved by the product owner, 2026-12-24** (incl. ML Kit `19.0.0` licence/maintenance waiver, `ADR 0015`, and open-question defaults)
- Owner: product owner (drafted by A0)
- Sprint: 12 (weeks 23–24), targeting a single signed **`v0.4.0`** release (including Sprint 11 + Sprint 12)
- Builds on: [Offline classroom v0.3](offline-classroom-v3.md) and
  [Teaching elements and page ordering](teaching-elements-and-page-order.md).
- ADR: [ADR 0015: ML Kit Digital Ink and release network permission allow-list](../adr/0015-mlkit-digital-ink-and-network-allowlist.md) (**Proposed**).
- CanvasOp contract: **no change** (`contracts/canvas-ops.schema.json` remains `1.6`). Zero Room schema migrations.
- **Permissions change (supersedes `S4` zero-`INTERNET` rule under ADR 0015):** adds `android.permission.INTERNET` and
  `android.permission.ACCESS_NETWORK_STATE` in `core/recognition/src/main/AndroidManifest.xml` solely for on-demand
  ML Kit language-model downloads (`~20 MB` per pack). `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `CAMERA`,
  `RECORD_AUDIO`, and location permissions remain banned.
- **Dependency proposal (requires A0 + A9 + PO approval):** `com.google.mlkit:digital-ink-recognition:19.0.0` (see
  section below).

## User goal

A teacher writing English or Hindi (Devanagari) notes with a finger or stylus wants to:

1. **Choose and manage language packs explicitly (`HR1`):** pick `English` (`en`) or `Hindi (Devanagari)` (`hi`) in
   Settings, explicitly download (`~20 MB`) or delete each model, and see a clear privacy notice stating recognition
   runs on-device while ML Kit collects SDK diagnostic metrics.
2. **Convert lasso-selected handwriting into editable text (`HR2`):** select one or more freehand strokes and tap
   `"Convert to text"` to replace them atomically with a single `Element.Text` (undoable in one step via ADR 0008),
   while keeping the app fully usable offline after a model is downloaded.

## Screens

No new top-level screen is added; changes stay inside `build-logic/`, `app/`, `core:designsystem`, `core:domain`,
`core:data`, `core:testing`, `core:recognition`, `feature:settings`, and `feature:board`.

### Settings screen (`feature:settings`)

- **Handwriting recognition section (`HR1`):**
  - Default recognition language selector: `English` (`en`) and `Hindi (Devanagari)` (`hi`), persisted in
    `SessionSettings.handwritingLanguage` (`SettingsDataStore`, key `handwriting_language_v1`).
  - Per-language model rows (`English — ~20 MB`, `Hindi (Devanagari) — ~20 MB`) showing state
    (`Not downloaded`, `Downloading…`, `Ready offline`, `Download failed — retry`) with explicit `Download` /
    `Delete` actions (`>= 48 × 48 dp`, zero auto-download on launch or selection).
  - Compact privacy disclosure explaining: strokes are recognized **on-device** and never uploaded; ML Kit SDK sends
    diagnostic/performance metrics (device, OS, app version, error codes, model-download events) to Google.

### Board screen (`feature:board`)

- **Convert to text (`HR2`):** `"Convert to text"` action (`48 × 48 dp`, `ChalkmateIcons.HandwritingToText`) inside
  `LassoSelectionBar`, shown only when the selection contains `>= 1` element and **every** selected element is an
  `Element.Stroke` (hidden for mixed or non-stroke selections).
- Runs `RecognizeStrokesToTextUseCase`:
  - Checks model availability via `HandwritingModelManager`. If the active language pack is not downloaded, leaves
    strokes untouched and shows a polite prompt (`"Download <language> model in Settings"`) with a quick `"Settings"`
    action routing to `feature:settings` via `app`.
  - When ready, converts strokes (preserving per-stroke timestamps and coordinates) into `Ink` and runs
    `StrokeRecognizer.recognize(strokes, language)`.
  - On non-blank result (trimmed, clamped to `1..5000` chars per `canvas-ops` `text` schema): replaces all selected
    strokes with one `Element.Text` (union bounds padded and clamped to `1600 × 900`, inheriting the first stroke's
    color token, `TextFont.HAND`, font size fitted from stroke height and clamped to `(0, 400]`) via `remove_element`
    ops + one `add_element` op sharing one page-scoped `groupId` (`ADR 0008`), selects the new text element, and
    announces `"Converted to text"` politely. Single-step `Undo` restores the exact original strokes.
  - On blank / unrecognized / error result: leaves strokes untouched and announces `"Couldn't recognize handwriting"`
    politely.

## Dependency proposal (`com.google.mlkit:digital-ink-recognition:19.0.0`)

| Check | Result |
| --- | --- |
| Library and version | `com.google.mlkit:digital-ink-recognition:19.0.0` (Maven Central / Google Maven) |
| Alternatives checked | Android/Jetpack has no built-in offline handwriting-to-text API; Tesseract/OCR is raster-based and weaker for live Devanagari ink. |
| Licence | **Google APIs / ML Kit Terms of Service (proprietary binary SDK)** — *exception to Apache-2.0/MIT/BSD rule; requires A0 + A9 + PO approval.* |
| Last release | **August 29, 2025** (`19.0.0`, 16 KB memory page-size support) — *`> 6 months` old as of `2026-12-24` with no 2026 release notes; requires A0 + A9 waiver.* |
| Adoption | Google's official on-device Digital Ink SDK supporting 300+ languages incl. `en` and `hi` (Devanagari). |
| Min SDK / Kotlin / Compose | `minSdk 23` (ours is `24`), Play Services / Tasks API (wrapped with `CancellationException`-safe coroutines in `core:recognition`). |
| Open high-severity advisories | None known from official release notes; verify via Gradle/dependency scan during `S12-05`. |
| Size & privacy impact | `~20 MB` dynamic model per language pack (not bundled in APK); verify release APK/AAB delta in `S12-08`. **On-device inference; sends SDK diagnostic metrics to Google** (must be disclosed in Play Data safety & Settings). |

## Acceptance criteria

### Guardrails & recognition core (`S1`, `HR0`)

- [ ] `ADR 0015` approved and merged; `checkReleaseAllowedPermissions` replaces `checkReleaseNoInternetPermission` and
      allows **only** `INTERNET`, `ACCESS_NETWORK_STATE`, and `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` in the release
      merged manifest (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `CAMERA`, `RECORD_AUDIO`, location still fail).
- [ ] Only `core:recognition` imports `com.google.mlkit.vision.digitalink.*` (`ARCH-003` passes).
- [ ] Zero automatic model downloads; models download/delete strictly on explicit user tap.

### Settings & Board flows (`HR1`, `HR2`, `X1`)

- [ ] `Settings` persists default language (`en` / `hi`), displays accurate model state, triggers explicit download/delete,
      and displays the on-device + ML Kit metrics privacy notice.
- [ ] `LassoSelectionBar` shows `"Convert to text"` only for pure-stroke selections (`>= 1` stroke); missing model shows
      polite prompt + Settings navigation; success replaces strokes atomically under one ADR 0008 `groupId`; single
      `Undo` restores exact strokes.
- [ ] Every new control is `>= 48 × 48 dp` with TalkBack labels, polite announcements, Compose a11y checks, and light/dark
      Roborazzi screenshots.

### Verification & release (`V1`, `RB2`)

- [ ] `S12-08` runs `HandwritingE2eTest`, `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` / `Api24_Tablet` matrix, R8 /
      APK size & 16 KB page-size check, Play Data safety note, and closes out **PR `#226` A9 review** (`AppPdfPageImporter`).
- [ ] `S12-09` records `docs/tasks/sprint-12/S12-09-results.md` (`PENDING MANUAL`, incl. real EN/HI handwriting & offline
      post-download checks).
- [ ] `S12-10` bumps `app/build.gradle.kts` to `versionName = "0.4.0"`, `versionCode = 3` and cuts signed GitHub release
      `v0.4.0` (shipping Sprint 11 + Sprint 12 together).

## Out of scope

- Cloud/AI Autopilot (`core:network`, `core:ai`, `feature:autopilot`, `backend/`).
- Languages beyond English (`en`) and Hindi (`hi`) in v1.
- Automatic background model downloads or handwriting recognition while typing/drawing live.
- Equations / LaTeX typesetting (`insert_equation`) and multi-stroke shape recognition.
- Persisting Home tags inside `.chalkmate` ZIP backups (future sprint).

## Open questions (proposed defaults)

1. **Default language:** *Default:* `en` (English), selectable between `en` and `hi` (Devanagari) in Settings.
2. **Font on converted text:** *Default:* `TextFont.HAND`, inheriting the first selected stroke's color token; teacher can edit via existing `"Edit selection"` text dialog afterward.
3. **Model download UX:** *Default:* explicit tap only in Settings (no auto-download, no cellular-blocking dialog unless Play/Android blocks, surfaces clear `~20 MB` label and offline error/retry).
4. **Release cadence:** *Confirmed 2026-12-24:* hold `v0.3.0` and cut a single signed **`v0.4.0`** release at the end of Sprint 12.

## References

- [ML Kit Digital Ink Recognition — Android guide](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android)
- [ML Kit Digital Ink Recognition — Supported languages (`en`, `hi`)](https://developers.google.com/ml-kit/vision/digital-ink-recognition/base-models)
- [ML Kit Release Notes (`digital-ink-recognition:19.0.0`, Aug 29, 2025)](https://developers.google.com/ml-kit/release-notes)
- [ML Kit Terms & Data Disclosure](https://developers.google.com/ml-kit/terms)
- [docs/adr/0008-op-groups-and-canvas-ops-1-1.md](../adr/0008-op-groups-and-canvas-ops-1-1.md)
