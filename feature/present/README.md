# feature:present

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Offline full-screen Present mode (`S6-08`, `S10-05`, `S16-05`, `PR1`–`PR4`, `PG2`, `PT1`, `X1`, Q3, Q4, Q8): keeps the screen awake (`FLAG_KEEP_SCREEN_ON`, restored on dispose), toggles system bars via `WindowInsetsControllerCompat` with transient swipe reveal, renders the active page inside a read-only 16:9 canvas slot supplied by `app`, shows a floating bottom pill HUD (`Previous page`, `"Page n of m"` read-only page-jump sheet with demand-loaded cache-only `16:9` `CachedThumbnailPreview` thumbnails, `Next page`, `Laser pointer` toggle, ephemeral `Lesson timer` chip with `Stopwatch` and `5m`/`10m`/`15m`/`30m` countdowns, `Start`/`Pause`/`Reset`/`Hide`, and polite `"Time's up"` indicator, `Exit`), supports hardware/clicker keys (`DirectionLeft`/`PageUp`, `DirectionRight`/`PageDown`/`Spacebar`/`Enter`, `L` laser toggle, and `Escape` to dismiss `"Pages"` or exit), and displays clear error cards for missing, corrupt, or failed board loads without ever writing ops.

## Public API
Types other modules may use live in `com.chalkmate.feature.present.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `PRESENT_BOARD_ID_ARG` | `SavedStateHandle` key (`"boardId"`) identifying the board to present |
| `PRESENT_INITIAL_PAGE_ID_ARG` | Optional `SavedStateHandle` key (`"initialPageId"`) selecting the starting page |
| `PresentPageSlotState` | Read-only snapshot passed to the `app`-supplied canvas surface slot (`boardId`, `page`, `pageRevision`, `laserEnabled`, `onCanvasTap`, plus Sprint 11 `spotlightEnabled`, `curtainEnabled`, `quickMarkupEnabled`, `quickMarkupClearToken`) |
| `PresentRoute` | Stateful entry binding `PresentViewModel` into `PresentScreen` with keep-screen-on and system-bar visibility effects |
| `PresentScreen` | Stateless full-screen Compose UI with floating bottom pill HUD, keyboard shortcuts, read-only page list sheet, and loading/error cards |
| `PresentUiState`, `PresentErrorKind`, `PresentTimerMode`, `PresentTimerState`, `PresentFocusToolsState` | Immutable UI state (with `activePage`, `pageNumber`, `pageCount`, `canGoPrevious`, `canGoNext`, `timer`, `focusTools`), error classification (`CORRUPT_BOARD`, `MISSING_BOARD`, `LOAD_FAILED`), ephemeral lesson timer state (`STOPWATCH`, `MIN_5`, `MIN_10`, `MIN_15`, `MIN_30`), and ephemeral focus/markup tools state (`PT2`) |
| `PresentViewModel` | Read-only Hilt-injected `ViewModel` observing `BoardReader` (and optional `PageRevisionReader`) with zero `OpLogWriter` dependency |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit and Robolectric UI/accessibility/contrast tests: `./gradlew :feature:present:testDebugUnitTest`
- Verify screenshot baselines (light/dark for HUD shown, laser active, page list sheet, and error state): `./gradlew :feature:present:verifyRoborazziDebug`
- Record updated screenshot baselines (separate Gradle invocation): `./gradlew :feature:present:recordRoborazziDebug`
- Fakes for `core:domain` interfaces live in `core:testing`.
