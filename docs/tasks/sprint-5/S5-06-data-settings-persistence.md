# S5-06: data: persist `themeMode` and `defaultPageBackground` in `SessionSettings`

## Goal
Store `themeMode` and `defaultPageBackground` alongside `stylusOnly` in the existing `chalkmate_session_settings` Preferences DataStore with zero cold-start overhead or Room migration.

## Assigned role
A6 Data and sync

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [BG5](../../specs/classroom-essentials.md#page-backgrounds), [ST1](../../specs/classroom-essentials.md#settings)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S5-02](S5-02-domain-settings-pdf-background-contracts.md), [S5-04](S5-04-testing-fakes-fixtures-backgrounds-pdf.md)

## Paths
- `core/data/src/main/kotlin/com/chalkmate/core/data/settings/DataStoreSessionSettingsRepository.kt`
- `core/data/src/test/`, `core/data/src/androidTest/`

## In scope / out of scope
- In: add optional preference keys `theme_mode` and `default_page_background` to `DataStoreSessionSettingsRepository`, defaulting unknown/missing values to `ThemeMode.SYSTEM` and `PageBackground.PLAIN`
- In: verify `RoomBoardRepository` / `RoomPageOpReader` / `RoomBoardSummaryReader` handle `SetPageBackground` ops transparently with no Room schema migration
- Out: new DataStore file (Q6 keeps single file), `cacheDir/exports/` pruning (`S5-10`)

## Contracts touched
None (no Room schema migration)

## Acceptance criteria
- [ ] Existing stored preferences decode cleanly without clearing `lastBoardId`, `lastPageId`, colours or `stylusOnly`
- [ ] Invalid/corrupt `theme_mode` or `default_page_background` strings recover to defaults without throwing
- [ ] `core:data` test verifies `set_page_background` persists in `canvas_ops`, updates `pageRevision`, and returns inside `PageOpReader.getPageOps`

## Definition of done
CI green, `:core:data:connectedDebugAndroidTest` green on `SM-M526B`, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines.
