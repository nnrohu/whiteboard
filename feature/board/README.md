# feature:board

**Owner:** A2 Canvas and ink · **Layer:** UI

## Purpose
The board editor: canvas, tools, selection, zoom and AI suggestions marked on the board.

## Public API
Types other modules may use live in `com.chalkmate.feature.board.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `BoardPageSlotState` | Theme-resolved snapshot and callbacks passed into the `BoardScreen` page slot, including `stylusOnly`, `onFingerIgnored`, `onDryPageDrawn`, Sprint 3 saved-image-first fields (`boardId`, `pageRevision`, `strokesLoaded`, `paletteVersion`, `S3-10`), Sprint 5 background fields (`pageBackground`, `patternLineColor`, `patternDotColor`, `S5-07`), Sprint 6 lasso fields (`lassoEnabled`, `selectedElementIds`, `onSelectionChanged`, `onMoveSelectionCommit`, `S6-07`), Sprint 7 teaching-element/resize fields (`elements`, `activeShapeKind`, `shapeFillColor`, `textTapEnabled`, `onShapeCreated`, `onPageTap`, `onResizeSelectionCommit`, resize-handle and image-placeholder colours, `S7-08`), and Sprint 8 stroke-width preset fields (`penWidthPreset`, `highlighterWidthPreset`, `S8-08`) |
| `BoardRoute` | Stateful navigation entry binding `BoardViewModel` to the stateless `BoardScreen` (accepts `onAllBoardsClick`, `onPresentClick`, `onShareClick`, `onSettingsClick`, `onInsertImageClick`, `onImportPdfClick`, `UP1`, `S5-07`, `S6-07`, `S7-08`, `S8-08`, `S10-04`) |
| `BoardScreen` | Adaptive, accessible, stateless board screen composable with toolbar (`Pen`, `Highlighter`, `Eraser`, `Lasso`, `Shapes` picker with `Filled` toggle, `Text`, `Insert image`), floating contextual selection bar (`Edit` for single `Text`/`Image`, `Snap to shape` for single `Stroke`, `Bring to front`/`Send to back`, `Copy`, `Duplicate`, `Delete`, `Clear`, live item count), text creation/edit and required image `alt` dialogs, `All boards` 48 dp button (rail top on `START_COLUMN`, page bar start on compact), `Stylus only` switch, palette with per-tool thickness preset picker (`Fine`/`Medium`/`Bold` pen, `Narrow`/`Medium`/`Wide` highlighter), page bar with contextual `Paste` when clipboard holds items, `Duplicate page`, `Clear page` (with confirmation dialog), `Delete page`, `Page background` picker, clickable `"Page n of m"` metadata page-jump sheet with `"Import PDF"`, `"Edit title"` dialog, `Move up`/`Move down` reorder controls, and duplicate/clear actions, `Present`, `Share PDF`, and `Settings` buttons, polite announcements (including PDF import and clipboard status), corrupt-board error state, and 16:9 page slot |
| `BoardUiState` | Immutable board screen state holding `boardId`, pages, active page/strokes/elements/counts, tool, palette, remembered tool colours, undo/redo flags, Sprint 2 fields (`canDeletePage`, `isWritingGroup`, `stylusOnly`, `showStylusOnlyHint`, `deletedPageNumber`, `isCorrupt`), Sprint 3 fields (`pendingPageId`, `pageRevision`, `strokesLoaded`), Sprint 5 fields (`defaultPageBackground`, `currentPageBackground`, `canChangeBackground`, `canJumpToPage`, `showPageJumpAnnouncement`), Sprint 6 fields (`isLassoActive`, `selectedElementIds`, `selectedElementCount`, `hasSelection`, `canEditPageTitle`), Sprint 7 fields (`activeShapeKind`, `shapeFilled`, `isTextToolActive`, `pendingTextInsertBounds`, `editingTextElementId`, `editingImageAltElementId`, `hasPendingImageInsert`, `canEditSelectedElement`, `canReorderPages`), Sprint 8 fields (`penWidthPreset`, `highlighterWidthPreset`, `canDuplicatePage`, `canClearPage`, `canReorderSelectedElements`), and Sprint 10 fields (`isImportingPdf`, `canImportPdf`, `hasClipboardItems`, `canPaste`, `pdfImportFeedback`, `clipboardFeedback`), plus Sprint 11 `IS1` fields (`shapeSnapFeedback`, `singleSelectedStrokeId`, `canSnapSelectedStroke`) |
| `BoardViewModel` | Hilt-injected `ViewModel` driving `BoardUiState`, restoring per-board last page (`BH3`), showing revision-keyed saved images while op logs decode (`F5`, `F8`), observing `SessionSettings` for external `defaultPageBackground`/`themeMode`/`stylusOnly`/`penWidthPreset`/`highlighterWidthPreset` updates and optional `ElementClipboard.snapshotFlow`, serializing board/page/background/title/lasso/shape/text/image/resize/reorder/duplicate-page/clear-page/z-order/copy/paste/import-pdf/delete/group-undo/redo events through domain use cases, keeping Lasso, Shape, Text, and dialog state ephemeral, handling direct page jumps and reorders while keeping the active page selected, surfacing `CorruptOpLogException` as `isCorrupt`, and persisting session state across rotation and restarts |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility tests: `./gradlew :feature:board:testDebugUnitTest`
- Verify screenshot baselines: `./gradlew :feature:board:verifyRoborazziDebug`
- Record updated screenshot baselines: `./gradlew :feature:board:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
