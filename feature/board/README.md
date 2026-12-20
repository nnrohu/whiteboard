# feature:board

**Owner:** A2 Canvas and ink · **Layer:** UI

## Purpose
The board editor: canvas, tools, selection, zoom and AI suggestions marked on the board.

## Public API
Types other modules may use live in `com.chalkmate.feature.board.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `BoardUiState` | Immutable board screen state holding pages, active page/strokes/counts, tool, palette, remembered tool colours, and undo/redo flags |
| `BoardViewModel` | Hilt-injected `ViewModel` driving `BoardUiState`, serializing board/page/undo/redo events through domain use cases, and persisting session state across rotation and restarts |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :feature:board:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
