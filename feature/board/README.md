# feature:board

**Owner:** A2 Canvas and ink · **Layer:** UI

## Purpose
The board editor: canvas, tools, selection, zoom and AI suggestions marked on the board.

## Public API
Types other modules may use live in `com.chalkmate.feature.board.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `BoardPageSlotState` | Theme-resolved snapshot and stroke/erase callbacks passed into the `BoardScreen` page slot |
| `BoardRoute` | Stateful navigation entry binding `BoardViewModel` to the stateless `BoardScreen` |
| `BoardScreen` | Adaptive, accessible, stateless board screen composable with toolbar, palette, page bar, and 16:9 page slot |
| `BoardUiState` | Immutable board screen state holding pages, active page/strokes/counts, tool, palette, remembered tool colours, and undo/redo flags |
| `BoardViewModel` | Hilt-injected `ViewModel` driving `BoardUiState`, serializing board/page/undo/redo events through domain use cases, and persisting session state across rotation and restarts |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility tests: `./gradlew :feature:board:testDebugUnitTest`
- Verify screenshot baselines: `./gradlew :feature:board:verifyRoborazziDebug`
- Record updated screenshot baselines: `./gradlew :feature:board:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
