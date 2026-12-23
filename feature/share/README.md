# feature:share

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Offline Notes PDF and single-page PNG export screen (`S5-09`, `S6-09`, `PDF2`, `PDF3`, `PNG2`, `X1`): defaults to Notes PDF (`"A4 landscape · light paper"`) and offers a `Notes PDF` / `Page image (PNG)` segmented toggle with a page stepper (`"1600 × 900 · PNG · light paper"`), progress states (`"Preparing PDF…"` / `"Preparing PNG…"`), retryable/non-retryable error cards, and hands generated `ExportedPdf` / `ExportedImage` descriptors to `app` via callbacks so Android's share sheet opens without coupling this module to `core:ink`, `core:data`, or `FileProvider`.

## Public API
Types other modules may use live in `com.chalkmate.feature.share.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `SHARE_BOARD_ID_ARG` | `SavedStateHandle` key (`"boardId"`) identifying the board to export |
| `SHARE_PAGE_ID_ARG` | Optional `SavedStateHandle` key (`"initialPageId"`) preselecting a page in PNG mode |
| `ShareRoute` | Stateful entry binding `ShareViewModel` into `ShareScreen`, forwarding `pendingShare` via `onSharePdf` and `pendingShareImage` via defaulted `onShareImage` once each |
| `ShareScreen` | Stateless Material 3 Compose screen for format selection, PNG page picking, exporting, loading, and error states |
| `ShareUiState`, `ShareFormat`, `SharePageOption`, `ShareErrorKind` | Immutable UI state, output formats (`PDF`, `PNG`), page picker options, and error classification |
| `ShareViewModel` | Hilt-injected `ViewModel` loading board summaries lazily, running `ExportBoardPdfUseCase` / `ExportPageImageUseCase` on `dispatchers.io`, and emitting one-shot share descriptors |

> `ShareHiltModule` binds `BoardPdfExporter` and `BoardImageExporter` with `@BindsOptionalOf` fallbacks so `:app` compiles cleanly before `app` binds concrete exporters.

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility/contrast tests: `./gradlew :feature:share:testDebugUnitTest`
- Verify screenshot baselines (light/dark for ready, exporting, and error states): `./gradlew :feature:share:verifyRoborazziDebug`
- Record updated screenshot baselines (separate Gradle invocation): `./gradlew :feature:share:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
