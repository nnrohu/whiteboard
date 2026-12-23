# S8-10: app: wire SAF `OpenDocument` import and `FileProvider` `.chalkmate` export

## Goal
Wire `ActivityResultContracts.OpenDocument` in `HomeRoute`, `FileProvider` `cacheDir/exports/board_<hash>.chalkmate` share export, and width presets from `BoardPageSlotState` into `InkDrawingSurface`.

## Assigned role
A0 Architect (mandatory A9 security review)

## Paths
- `app/`

## Acceptance criteria
- [ ] Zero `INTERNET`, `READ_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES` permissions
- [ ] `file_paths.xml` remains strictly scoped to `cacheDir/exports/`
- [ ] `:app:check :architecture-tests:test :app:connectedDebugAndroidTest` pass
