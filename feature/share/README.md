# feature:share

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Offline Notes PDF export screen (`S5-09`, `PDF2`, `PDF3`, `X1`): shows board title (or creation-time fallback), page count, paper summary (`"A4 landscape · light paper"`), export progress (`"Preparing PDF…"`), retryable/non-retryable error cards, and hands the generated `ExportedPdf` descriptor to `app` via callback so Android's share sheet opens without coupling this module to `core:ink`, `core:data`, or `FileProvider`.

## Public API
Types other modules may use live in `com.chalkmate.feature.share.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `SHARE_BOARD_ID_ARG` | `SavedStateHandle` key (`"boardId"`) identifying the board to export |
| `ShareRoute` | Stateful entry binding `ShareViewModel` into `ShareScreen` and forwarding `pendingShare` once via `onSharePdf` |
| `ShareScreen` | Stateless Material 3 Compose screen for ready, exporting, loading, and error states |
| `ShareUiState`, `ShareErrorKind` | Immutable UI state and error classification (`CORRUPT_BOARD`, `MISSING_BOARD`, `EXPORT_FAILED`) |
| `ShareViewModel` | Hilt-injected `ViewModel` loading the board summary, running `ExportBoardPdfUseCase` on `dispatchers.io`, and emitting one-shot share descriptors |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility/contrast tests: `./gradlew :feature:share:testDebugUnitTest`
- Verify screenshot baselines (light/dark for ready, exporting, and error states): `./gradlew :feature:share:verifyRoborazziDebug`
- Record updated screenshot baselines (separate Gradle invocation): `./gradlew :feature:share:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
