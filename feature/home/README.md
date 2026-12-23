# feature:home

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Home screen (`S3-11`, `H1`–`H5`, `BH1`–`BH5`, `X1`–`X4`): adaptive list (`< 600 dp`) and card grid (`>= 600 dp`) of board summaries newest-first, empty state (`"No boards yet"`), creating a new board, renaming (trimmed, 80-code-point emoji-safe cut, blank `Save` disabled), and deleting with page-count plurals confirmation.

## Public API
Types other modules may use live in `com.chalkmate.feature.home.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `HomeRoute` | Stateful entry binding `HomeViewModel` into `HomeScreen`; accepts hoisted `LazyListState` and `LazyGridState` so navigation hosts keep scroll position (`N3`), plus optional `onSettingsClick`, `onShareBoardClick`, and `onPresentBoardClick` callbacks |
| `HomeScreen` | Adaptive, stateless Compose screen with top bar (`Boards`, `Settings`, and `New board`), empty state, single-focus-stop board cards with `Present`/`Share PDF`/`Rename`/`Delete` overflow items and custom accessibility actions, rename/delete dialogs, and error snackbar |
| `HomeUiState`, `HomeBoardItem`, `RenameBoardDialogState`, `DeleteBoardDialogState`, `HomeOpenBoardEvent` | Immutable screen, item, dialog, and one-shot open-board navigation state |
| `HomeViewModel` | Hilt-injected `ViewModel` reading strictly from `ObserveBoardSummariesUseCase` (never decodes full op logs, `F9`), using `SessionSettingsRepository.defaultPageBackground` for new boards when provided, and driving create/rename/delete/focus-return actions |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility/contrast tests: `./gradlew :feature:home:testDebugUnitTest`
- Verify screenshot baselines (16 light/dark captures across list, grid, empty state, and dialogs): `./gradlew :feature:home:verifyRoborazziDebug`
- Record updated screenshot baselines (separate Gradle invocation): `./gradlew :feature:home:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
