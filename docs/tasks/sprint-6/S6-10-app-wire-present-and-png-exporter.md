# S6-10: app: wire Present route, `InkPresentSurface` and `AppBoardImageExporter`

## Goal
Wire `feature:present` navigation (from `Board` and optionally `Home`), bind `AppBoardImageExporter` with scoped `FileProvider` `image/png` sharing, and pass `initialPageId` into `Share`.

## Assigned role
A0 Architect (mandatory A9 security review)

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [PR1](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4), [PR4](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4), [PNG1](../../specs/present-and-canvas-editing.md#single-page-png-share-png1png2), Q5, Q6

## Depends on
[S6-06](S6-06-ink-readonly-present-laser-lasso-png.md), [S6-07](S6-07-board-lasso-select-and-page-title.md), [S6-08](S6-08-present-screen.md), [S6-09](S6-09-share-png-export-option.md)

## Paths
- `app/src/main/`, `app/src/test/`, `app/src/androidTest/`, `app/README.md`
- `feature/home/src/main/` (only if Q5 approves `Present` entry on Home board rows)

## In scope / out of scope
- In: `Present` Navigation 3 route in `ChalkmateNavHost` passing `InkPresentSurface` slot + `HiltViewModelFactory` creation extras for `boardId` and `initialPageId`
- In: `AppBoardImageExporter` calling `InkPngExporter`, writing SHA-256 hashed `.png` into `cacheDir/exports/` with stale pruning, sharing via existing `FileProvider` (`image/png`, `ClipData.newRawUri`, `FLAG_GRANT_READ_URI_PERMISSION`)
- In: pass `initialPageId` from `Board` to `Share` route
- In: unit + `AppManifestSecurityTest` / `AppBoardImageExporterTest` verification on `SM-M526B`
- Out: adding `INTERNET` permission or new `<paths>` outside `<cache-path name="exports" path="exports/" />`

## Contracts touched
None

## Acceptance criteria
- [ ] Zero `INTERNET` permission; `FileProvider` remains strictly scoped to `cacheDir/exports/`
- [ ] Present mode returns cleanly to `Board` (or `Home`) with back stack and viewport intact
- [ ] `:app:check`, `:architecture-tests:test` and `:app:connectedDebugAndroidTest` pass on `SM-M526B`

## Definition of done
CI green, reviewed by A0, A7 and A9, docs updated by A10. Under ~400 changed lines.
