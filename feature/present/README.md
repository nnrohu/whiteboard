# feature:present

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Offline full-screen Present mode (`S6-08`, `PR1`–`PR4`, `X1`, Q3, Q4, Q8): keeps the screen awake (`FLAG_KEEP_SCREEN_ON`, restored on dispose), toggles system bars via `WindowInsetsControllerCompat` with transient swipe reveal, renders the active page inside a read-only 16:9 canvas slot supplied by `app`, shows a floating bottom pill HUD (`Previous page`, `"Page n of m"` read-only page-jump sheet, `Next page`, `Laser pointer` toggle, `Exit`), supports hardware arrow keys (`Left`/`Right`) and `Escape`, and displays clear error cards for missing, corrupt, or failed board loads without ever writing ops.

## Public API
Types other modules may use live in `com.chalkmate.feature.present.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `PRESENT_BOARD_ID_ARG` | `SavedStateHandle` key (`"boardId"`) identifying the board to present |
| `PRESENT_INITIAL_PAGE_ID_ARG` | Optional `SavedStateHandle` key (`"initialPageId"`) selecting the starting page |
| `PresentPageSlotState` | Read-only snapshot passed to the `app`-supplied canvas surface slot (`boardId`, `page`, `pageRevision`, `laserEnabled`, `onCanvasTap`) |
| `PresentRoute` | Stateful entry binding `PresentViewModel` into `PresentScreen` with keep-screen-on and system-bar visibility effects |
| `PresentScreen` | Stateless full-screen Compose UI with floating bottom pill HUD, keyboard shortcuts, read-only page list sheet, and loading/error cards |
| `PresentUiState`, `PresentErrorKind` | Immutable UI state (with `activePage`, `pageNumber`, `pageCount`, `canGoPrevious`, `canGoNext`) and error classification (`CORRUPT_BOARD`, `MISSING_BOARD`, `LOAD_FAILED`) |
| `PresentViewModel` | Read-only Hilt-injected `ViewModel` observing `BoardReader` (and optional `PageRevisionReader`) with zero `OpLogWriter` dependency |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility/contrast tests: `./gradlew :feature:present:testDebugUnitTest`
- Verify screenshot baselines (light/dark for HUD shown, laser active, page list sheet, and error state): `./gradlew :feature:present:verifyRoborazziDebug`
- Record updated screenshot baselines (separate Gradle invocation): `./gradlew :feature:present:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
