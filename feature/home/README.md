# feature:home

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Home screen (`S3-11`, `S8-09`, `H1`–`H5`, `BH1`–`BH5`, `HS1`, `BK2`, `X1`–`X4`): adaptive list (`< 600 dp`) and card grid (`>= 600 dp`) of board summaries newest-first with case-insensitive title search, sort menu (`Recently edited`, `Title (A–Z)`, `Most pages`), empty-search state, `Import backup` SAF trigger, empty state (`"No boards yet"`), creating a new board, renaming (trimmed, 80-code-point emoji-safe cut, blank `Save` disabled), and deleting with page-count plurals confirmation.

## Public API
Types other modules may use live in `com.chalkmate.feature.home.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `HomeRoute` | Stateful entry binding `HomeViewModel` into `HomeScreen`; accepts hoisted `LazyListState` and `LazyGridState` so navigation hosts keep scroll position (`N3`), plus optional `onSettingsClick`, `onShareBoardClick`, `onPresentBoardClick`, and `onImportBackupClick` callbacks |
| `HomeScreen` | Adaptive, stateless Compose screen with top bar (`Boards`, `Import backup`, `Settings`, and `New board`), search and sort bar, empty and empty-search states, single-focus-stop board cards with `Present`/`Share PDF`/`Rename`/`Delete` overflow items and custom accessibility actions, rename/delete dialogs, and error/import snackbars |
| `HomeUiState`, `HomeBoardItem`, `HomeImportFeedback`, `RenameBoardDialogState`, `DeleteBoardDialogState`, `HomeOpenBoardEvent` | Immutable screen, item, search/sort/import feedback, dialog, and one-shot open-board navigation state |
| `HomeViewModel` | Hilt-injected `ViewModel` reading strictly from `ObserveBoardSummariesUseCase` (never decodes full op logs, `F9`), using `SessionSettingsRepository.defaultPageBackground` for new boards when provided, driving create/rename/delete/search/sort/backup-import/focus-return actions (`ImportBoardBackupUseCase` bound optionally) |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility/contrast tests: `./gradlew :feature:home:testDebugUnitTest`
- Verify screenshot baselines (16 light/dark captures across list, grid, empty state, and dialogs): `./gradlew :feature:home:verifyRoborazziDebug`
- Record updated screenshot baselines (separate Gradle invocation): `./gradlew :feature:home:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
