# S5-10: app: wire Settings, Share, `ThemeMode`, `BoardPdfExporter` and `FileProvider`

## Goal
Connect `feature:settings`, `feature:share`, `ThemeMode`, `pageBackground`, `InkPdfExporter` and a least-privilege `FileProvider` in `app`.

## Assigned role
A0 Architect (A9 Security reviews `FileProvider`, cache path and filename handling)

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [BG1](../../specs/classroom-essentials.md#page-backgrounds), [PDF1](../../specs/classroom-essentials.md#offline-notes-pdf-export), [PDF2](../../specs/classroom-essentials.md#offline-notes-pdf-export), [PDF3](../../specs/classroom-essentials.md#offline-notes-pdf-export), [ST2](../../specs/classroom-essentials.md#settings), [ST3](../../specs/classroom-essentials.md#screens)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S5-05](S5-05-model-ink-backgrounds-and-pdf-exporter.md), [S5-06](S5-06-data-settings-persistence.md), [S5-07](S5-07-board-background-picker-and-page-jump.md), [S5-08](S5-08-settings-screen-and-home-icons.md), [S5-09](S5-09-share-offline-pdf-screen.md)

## Paths
- `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/file_paths.xml`, `app/src/main/res/values/strings.xml`
- `app/src/main/kotlin/com/chalkmate/app/`
- `app/src/androidTest/`

## In scope / out of scope
- In: add `ChalkmateRoute.Settings` and `ChalkmateRoute.Share(boardId)` in `ChalkmateNavHost` and wire callbacks from `HomeRoute` and `BoardRoute`
- In: forward `slotState.pageBackground` and pattern token colours in `BoardInkPageSlot` to `InkDrawingSurface`
- In: observe `ThemeMode` in `MainActivity` (without blocking frame 1 on DataStore; default to `isSystemInDarkTheme()` until loaded) and pass `darkTheme` to `ChalkmateTheme`
- In: Hilt-bind `BoardPdfExporter` adapter calling `core:ink`'s `InkPdfExporter` into `cacheDir/exports/<hashed-id>.pdf`, pruning previous exports, registering `FileProvider` (`${applicationId}.fileprovider`, `exported="false"`, `grantUriPermissions="true"`, `<cache-path name="exports" path="exports/" />` only) and launching `Intent.createChooser(ACTION_SEND, ...)` with `FLAG_GRANT_READ_URI_PERMISSION`
- Out: adding `INTERNET` permission (must remain absent)

## Contracts touched
None

## Acceptance criteria
- [ ] Manifest merges with no `INTERNET` permission and `FileProvider` `exported="false"` scoped only to `cacheDir/exports/`
- [ ] Exported filenames contain no raw board title or sensitive identifier (path-traversal safe)
- [ ] Changing `ThemeMode` updates all open screens on the next frame without losing back stack or `Viewport`
- [ ] `:app:lintDebug` and `:app:connectedDebugAndroidTest` pass on `SM-M526B`

## Definition of done
CI green, reviewed by A7 and A9 (`FileProvider` / cache security), docs updated by A10. Under ~400 changed lines.
