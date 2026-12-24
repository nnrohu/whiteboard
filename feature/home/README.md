# feature:home

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Home screen (`S3-11`, `S8-09`, `S9-05`, `H1`–`H5`, `BH1`–`BH5`, `HS1`, `BK2`, `HT1`, `TP1`, `BD1`, `X1`–`X4`): adaptive list (`< 600 dp`) and card grid (`>= 600 dp`) of board summaries newest-first with cached 16:9 thumbnail previews (paper placeholder fallback, zero op-log decoding), case-insensitive title search, sort menu (`Recently edited`, `Title (A–Z)`, `Most pages`), starter `Templates` modal sheet, empty-search state, `Import backup` SAF trigger, empty state (`"No boards yet"`), creating a new board, duplicating a board (`"<title> copy"`), renaming (trimmed, 80-code-point emoji-safe cut, blank `Save` disabled), and deleting with page-count plurals confirmation.

## Public API
Types other modules may use live in `com.chalkmate.feature.home.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `HomeRoute` | Stateful entry binding `HomeViewModel` into `HomeScreen`; accepts hoisted `LazyListState` and `LazyGridState` so navigation hosts keep scroll position (`N3`), plus optional `onSettingsClick`, `onShareBoardClick`, `onPresentBoardClick`, and `onImportBackupClick` callbacks |
| `HomeScreen` | Adaptive, stateless Compose screen with top bar (`Boards`, `Templates` on `>= 600 dp`, `Import backup`, `Settings`, and `New board`), search/sort bar (`Templates` on compact widths), horizontal tag filter strip (`All` + sorted distinct tags, `HT2`), `Templates` modal bottom sheet, empty and empty-search states, single-focus-stop board cards with 16:9 thumbnails and max `2` tag chips (`+n` overflow), `Present`/`Share PDF`/`Duplicate`/`Manage tags`/`Rename`/`Delete` overflow items and custom accessibility actions, rename/delete/manage-tags dialogs, and error/import/duplicate snackbars |
| `HomeUiState`, `HomeBoardItem`, `HomeImportFeedback`, `HomeDuplicateFeedback`, `RenameBoardDialogState`, `DeleteBoardDialogState`, `ManageTagsDialogState`, `ManageTagsErrorKind`, `HomeOpenBoardEvent` | Immutable screen, item (incl. `tags`), thumbnail bytes, search/sort/tag-filter/import/duplicate feedback, templates sheet, dialog, and one-shot open-board navigation state |
| `HomeViewModel` | Hilt-injected `ViewModel` reading strictly from `ObserveBoardSummariesUseCase` (never decodes full op logs, `F9`), observing `SessionSettings.boardTags` (`HT2`), lazily fetching cached PNG bytes via optional `BoardThumbnailProvider`, driving create/template/duplicate (copying tags)/manage-tags/rename/delete/search/tag-filter/sort/backup-import/focus-return actions |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility/contrast tests: `./gradlew :feature:home:testDebugUnitTest`
- Verify screenshot baselines (16 light/dark captures across list, grid, empty state, and dialogs): `./gradlew :feature:home:verifyRoborazziDebug`
- Record updated screenshot baselines (separate Gradle invocation): `./gradlew :feature:home:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
