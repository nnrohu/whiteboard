# core:data

**Owner:** A6 Data and sync · **Layer:** Data

## Purpose
Room database, the append-only op log, repository implementations and the sync worker. The only module that touches Room.

## Public API
Types other modules may use live in `com.chalkmate.core.data.api`. Everything else is `internal`.

No public types yet; Hilt (`SingletonComponent`) binds:
- `RoomBoardRepository` + `ChalkmateDatabase` (schema **v2** under `schemas/2.json`, migration `MIGRATION_1_2`) to `BoardReader`, `OpLogReader`, and `OpLogWriter` (`OpLogDatabaseModule`).
  - Stores nullable `page_id` with index `(board_id, page_id, seq)` on `canvas_ops`, live `board_summaries` maintained inside `appendAll`'s transaction, and the `board_deletions` table backing the guarded delete trigger (ADR 0009, `S3-06`).
  - Reads and decodes each board's op log once into a rebuildable in-memory cache keyed by `lastSeq` (`S2-08`), syncing deltas via `CanvasOpDao.getByBoardIdAfter` and `CanvasOpDao.observeMaxSeq`. Undecodable stored rows raise/emit `CorruptOpLogException` and block writes to that board (`Q5`).
- `RoomBoardSummaryReader` to `BoardSummaryReader` and `PageRevisionReader` (`S3-07`). Rebuilds `board_summaries` transactionally when empty, stale, or invalid (skipping corrupt boards memoized by `maxSeq`), and serves `getPageRevision` straight from SQL without decoding payloads.
- `RoomBoardDeleter` to `BoardDeleter` (`S3-07`, `BH5`, `SV2`, `EL4`). Deletes a board's ops and summary atomically while holding a row in `board_deletions`, then evicts in-memory cache, deletes only that board's folder under `cacheDir/dry_pages/` (plus the `shared/` folder and loose files from the old flat layout), deletes `filesDir/assets/<assetId>.png` files referenced only by the deleted board (keeping assets still referenced by any live board op/undo stack intact), and removes the board from session settings. Folder names come from `BoardId.derivedFilesFolderName()` in `core:model`, a hash, so no raw id is on disk (`#91`). Other boards keep their saved page images. `OrphanDerivedDataCleaner` performs idempotent startup cleanup and removes folders/stale unreferenced assets of boards that no longer exist (failing safe if any image op fails decoding).
- `FileLocalImageAssetStore` to `LocalImageAssetStore` (`S7-05`, `EL3`, `S1`). Stores normalized PNGs under app-private `filesDir/assets/<assetId>.png` with strict `^a_[A-Za-z0-9]{1,40}$` validation, canonical path-escape checks, PNG signature and 16 MB size validation, and synced atomic `.tmp -> .png` writes.
- `DataStoreTeacherIdProvider` and `DataStoreSessionSettingsRepository` (Preferences DataStore) to `TeacherIdProvider` and `SessionSettingsRepository` (`SettingsModule`). Persists `stylus_only` (`SO1`), `last_page_by_board` (`BH3`), `start_on_home` (`N1`), `pen_width_preset`, `highlighter_width_preset` (`PP3`), UTF-8 URL-encoded `board_tags_v1` (`HT2`), and `handwriting_language_v1` (`HR1`), recovering from DataStore read `IOException`s by emitting default settings (`R1`).
- `DataStoreGatewayEndpointRepository` (`GatewaySettingsModule`) to `GatewayEndpointRepository` and `GatewayConfigProvider` (`S18-03`, `S21-03`, ADR 0021). Persists the optional Autopilot gateway base URL in `chalkmate_gateway_settings` (falling back to the pre-configured beta `GatewayDefaultEndpoint` when unset, while honoring a persistent explicit `Clear` sentinel for offline opt-out), enforces `GatewayConfig.validatedBaseUrl()` using `GatewayLoopbackPolicy` (`false` unless `app` provides `BuildConfig.DEBUG`), and clears cached beta JWTs whenever the endpoint changes or is cleared.

| Type | What it does |
| --- | --- |
| `BoardBackupArchive` | Hardened JDK `java.util.zip` `.chalkmate` backup export/import contract (`ZipBoardBackupService`, bound by `BackupModule`) using strict `kotlinx.serialization` `BackupManifest` (`v1` for untagged boards, `v2` with normalized `BoardTags` when tagged, `ignoreUnknownKeys = false`), enforcing entry allowlist, zip-slip guard, `<= 200` entries, `<= 50 MB` uncompressed, `<= 16 MB`/PNG, PNG signature, `<= 50,000` ops, full `UndoRedoHistory` replay before commit, rollback on failure, and fresh ID remapping (`BK1`, `BK2`, `TB1`, `S1`) |

## Allowed dependencies
`core:domain`, `core:model`, `core:network`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:data:testDebugUnitTest`
- Instrumented Room & DataStore tests (requires an emulator/device): `./gradlew :core:data:connectedDebugAndroidTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
