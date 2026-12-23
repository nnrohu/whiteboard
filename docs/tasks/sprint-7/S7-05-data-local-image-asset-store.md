# S7-05: data: app-private `LocalImageAssetStore` and board-delete cleanup

## Goal
Store normalized local PNG assets safely under app-private `filesDir/assets/` with strict `AssetId` validation and clean up unreferenced files when boards are deleted.

## Assigned role
A6 Data and sync (mandatory A9 security review)

## Paths
- `core/data/src/main/`, `core/data/src/test/`, `core/data/src/androidTest/`, `core/data/README.md`

## Acceptance criteria
- [ ] Validates `AssetId` against `^a_[A-Za-z0-9]{1,40}$` and rejects canonical path escapes
- [ ] Writes atomically (`.tmp -> .png`), never embeds bytes in Room ops
- [ ] Deletes assets referenced only by deleted boards in `RoomBoardDeleter` / deferred `OrphanDerivedDataCleaner` (keeping assets still referenced by any live op/undo stack intact)
- [ ] `:core:data:check` passes (unit + `connectedDebugAndroidTest` if applicable)
