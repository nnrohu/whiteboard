# e2e

**Owner:** A7 QA · **Layer:** Test (`com.android.test`)

## Purpose
Self-instrumenting UI Automator 2.4 tests (`S1-20`, `S1`, `S2`, `U5`) targeting `:app` (`com.advik.whiteboard`) from a separate process so tests can `am force-stop` and relaunch the app without terminating the test runner. Configuration, rotation, resize, and theme-switch tests (`S3`) live in `:app`'s `MainActivityUiConfigurationTest`.

## Suites and harness
All types are `internal` (no public API):
- `AppLaunchE2eTest`: verifies clean launch into `Page 1 of 1, 0 items` with `Pen` selected and `Undo`/`Redo` disabled.
- `BoardPersistenceE2eTest`: verifies committed strokes, active page, selected tool (`Eraser`), per-tool remembered colours (`Pen -> Blue`, `Highlighter -> Pink`), and exact two-stack undo/redo history (`draw A -> draw B -> undo -> undo -> redo`) survive `am force-stop` and cold relaunch.
- `BoardSprint2E2eTest`: covers gesture-level undo (`G7`), page deletion and undo restore across `force-stop` (`DP2`, `DP5`), stylus-only filtering and persistence (`SO1`, `SO4`, `SO6`), and compact portrait/height control reachability (`L3`).
- `BoardsNavigationE2eTest` + `HomeLabels` (`S3-16`): covers creating a new board, adding a page, drawing, returning Home to verify ordering/metadata (`BH7`), rename survival across `force-stop` and deleting the last board without reopening (`N1`, `SV3`), and start rules, rotation on both screens, and Home scroll persistence (`N1`–`N4`).
- `ProcessDeathE2eTest` (`N3`, `N4`): real process death. Opens a board from a scrolled Home, sends the app to the background, kills it with `am kill`, relaunches the task and checks it restores the board and, on back, Home at the same scroll position (only the saved back stack can do that; a fresh start shows the top of the list). On emulators with stylus handwriting on, run `adb shell settings put secure stylus_handwriting_enabled 0` first so the keyboard's stylus tutorial doesn't cover the rename dialog.
- `BoardE2eHarness`: `runCleanBoardSession` registers an ANR `UiWatcher` and drives `am force-stop`, `pm clear`, `am start -W`, and an `800 ms` DataStore flush wait (`SETTINGS_FLUSH_MS`) via `UiAutomation.executeShellCommand`.

## Allowed dependencies
`core:testing` and AndroidX Test / UI Automator 2.4 / JUnit4 libraries (`targetProjectPath = ":app"` supplies only the target APK). See [docs/architecture.md](../docs/architecture.md#modules).

## How to run
- Build APK: `./gradlew :e2e:assemble`
- Install `:app` debug APK and run on a connected device or emulator: `./gradlew :app:installDebug :e2e:connectedCheck` (or `:e2e:connectedDebugAndroidTest`)
