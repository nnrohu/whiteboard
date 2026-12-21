# feature:board

**Owner:** A2 Canvas and ink · **Layer:** UI

## Purpose
The board editor: canvas, tools, selection, zoom and AI suggestions marked on the board.

## Public API
Types other modules may use live in `com.chalkmate.feature.board.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `BoardPageSlotState` | Theme-resolved snapshot and callbacks passed into the `BoardScreen` page slot, including default-valued `stylusOnly`, `onFingerIgnored`, and `onDryPageDrawn` (`S2-12`) |
| `BoardRoute` | Stateful navigation entry binding `BoardViewModel` to the stateless `BoardScreen` |
| `BoardScreen` | Adaptive, accessible, stateless board screen composable with toolbar, `Stylus only` switch, palette, page bar with `Delete page` button, polite announcements, corrupt-board error state, and 16:9 page slot (Sprint 2 callbacks default-valued) |
| `BoardUiState` | Immutable board screen state holding pages, active page/strokes/counts, tool, palette, remembered tool colours, undo/redo flags, and Sprint 2 fields (`canDeletePage`, `isWritingGroup`, `stylusOnly`, `showStylusOnlyHint`, `deletedPageNumber`, `isCorrupt`) |
| `BoardViewModel` | Hilt-injected `ViewModel` driving `BoardUiState`, serializing board/page/delete/group-undo/redo events through domain use cases, surfacing `CorruptOpLogException` as `isCorrupt`, and persisting session state (including `stylusOnly`) across rotation and restarts (`S2-11`) |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility tests: `./gradlew :feature:board:testDebugUnitTest`
- Verify screenshot baselines: `./gradlew :feature:board:verifyRoborazziDebug`
- Record updated screenshot baselines: `./gradlew :feature:board:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
