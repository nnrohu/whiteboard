# feature:board

**Owner:** A2 Canvas and ink · **Layer:** UI

## Purpose
The board editor: canvas, tools, selection, zoom and AI suggestions marked on the board.

## Public API
Types other modules may use live in `com.chalkmate.feature.board.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `BoardPageSlotState` | Theme-resolved snapshot and callbacks passed into the `BoardScreen` page slot, including `stylusOnly`, `onFingerIgnored`, `onDryPageDrawn`, and Sprint 3 saved-image-first fields (`boardId`, `pageRevision`, `strokesLoaded`, `paletteVersion`, `S3-10`) |
| `BoardRoute` | Stateful navigation entry binding `BoardViewModel` to the stateless `BoardScreen` (accepts `onAllBoardsClick`, `UP1`) |
| `BoardScreen` | Adaptive, accessible, stateless board screen composable with toolbar, `All boards` 48 dp button (rail top on `START_COLUMN`, page bar start on compact), `Stylus only` switch, palette, page bar with `Delete page` button, polite announcements, corrupt-board error state, and 16:9 page slot |
| `BoardUiState` | Immutable board screen state holding `boardId`, pages, active page/strokes/counts, tool, palette, remembered tool colours, undo/redo flags, Sprint 2 fields (`canDeletePage`, `isWritingGroup`, `stylusOnly`, `showStylusOnlyHint`, `deletedPageNumber`, `isCorrupt`), and Sprint 3 fields (`pendingPageId`, `pageRevision`, `strokesLoaded`) |
| `BoardViewModel` | Hilt-injected `ViewModel` driving `BoardUiState`, restoring per-board last page (`BH3`), showing revision-keyed saved images while op logs decode (`F5`, `F8`), serializing board/page/delete/group-undo/redo events through domain use cases, surfacing `CorruptOpLogException` as `isCorrupt`, and persisting session state across rotation and restarts |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility tests: `./gradlew :feature:board:testDebugUnitTest`
- Verify screenshot baselines: `./gradlew :feature:board:verifyRoborazziDebug`
- Record updated screenshot baselines: `./gradlew :feature:board:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
