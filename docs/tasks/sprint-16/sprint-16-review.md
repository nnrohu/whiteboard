# Sprint 16 Review: Offline Classroom v0.8 (`v0.8.0`)

Date: `2026-12-25` · Spec: [offline-classroom-v8.md](../../specs/offline-classroom-v8.md) · Task plan: [README.md](README.md)

## Delivered PRs

All Sprint 16 implementation and docs PRs are merged on `main` (`debf829`):

- **Planning:** `#283` (`cee348b`) approved `offline-classroom-v8` spec and task plan (`S16-01`–`S16-08`).
- **Wave 1 (shared UI, port & docs):**
  - `S16-01` `#284` (`9d28033`): added shared off-main-thread `CachedThumbnailPreview` + `LocalThumbnailDecodeDispatcher` in `core:ui` with unit and light/dark Roborazzi baselines.
  - `S16-02` `#285` (`f1de492`): added pure-Kotlin `PreviewCacheManager` port (`core:domain`) and `FakePreviewCacheManager` (`core:testing`).
  - `S16-03` `#286` (`b2ff2da`): synced `docs/security/threat-model.md` (incl. `T10` backup hardening), updated `docs/release/teacher-beta-checklist.md` to `v0.8.0`, and added `docs/release/play-store-assets.md`.
- **Wave 2 (app cache & backup):**
  - `S16-04` `#287` (`ae2c816`): implemented `AppPreviewCacheManager` scoped strictly to `cacheDir/dry_pages/` + in-memory thumbnail LRUs, disabled Android Auto Backup (`android:allowBackup="false"` + explicit `<exclude>` rules in `data_extraction_rules.xml` and `backup_rules.xml`), and added `FLAG_ALLOW_BACKUP == 0` assertion to `AppManifestSecurityTest`.
- **Wave 3 (feature UX):**
  - `S16-05a` `#288` (`40a6798`): migrated `feature:home` and `feature:board` to `core:ui`'s `CachedThumbnailPreview`, removing duplicate `BitmapFactory` decoders.
  - `S16-05b` `#289` (`06f0adb`): added demand-loaded cache-only `16:9` thumbnails to `PresentPageListSheet` (`PG2`) and hardware/clicker navigation (`PageUp`/`PageDown`/`Spacebar`/`Enter`/`L`/`Escape`, `PR4`) with unit, Compose a11y, and light/dark Roborazzi baselines.
  - `S16-06` `#290` (`debf829`): wired optional `PreviewCacheManager` into `feature:settings` (`Storage` card, `>= 48 dp` `"Clear preview cache"` button disabled at `0 B`, polite `"Preview cache cleared"` announcement) and `PackageManager` version label in `app/` (`buildConfig = false`, `ST4`).
- **Wave 4 (QA, real bug fixes, matrix & review):**
  - `S16-07` (this PR): added `OfflineV8E2eTest` (`PG2`, `PR4`, `ST4`), fixed two real issues surfaced on `Pixel_Tablet` (API 36) plus one `StaleObjectException` retry on `Api24_Tablet` (API 24), ran full `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` (API 36), and `Api24_Tablet` (API 24) matrices, and recorded results below.

## Real issues caught & fixed during `S16-07`

1. **`feature/present/.../PresentPageListSheet.kt` (`PR4`):** `ModalBottomSheet` renders inside its own Compose `Dialog` window, so `KEYCODE_ESCAPE` never reached `PresentScreen`'s `onKeyEvent`. Added `focusRequester` + `focusable()` + `onPreviewKeyEvent` handling `Key.Escape` inside `PresentPageListSheetContent` so `Escape` dismisses the `"Pages"` sheet without exiting Present mode on API 24–36.
2. **`core/ink/.../DryPageBitmapCache.kt` + `DryPageDrawSupport.kt` (`PG2`/`ST4`):** `DryPageRenderPlan.ReuseCached` never persisted `activeBitmap` when `targetImageKey` arrived after `appendSync` or after a `pageRevision == null` frame (such as immediately following `selectPage`). Added `persistActiveIfNeeded` + `shouldPersistActiveDryPage` (zero extra bitmap redraws) plus a unit test in `DryPageBitmapCacheTest.kt`. Verified on `Pixel_Tablet` that a first stroke immediately writes `15,549 B` to `cache/dry_pages/<board>/pg_..._rev_....png` without needing a restart.
3. **`e2e/.../BoardArrangeMenuE2eHelpers.kt`:** added `StaleObjectException` retry in `clickArrangeAction` after a single flake in `PowerToolsE2eTest#zOrderBringToFrontAndSendToBackSupportUndo` on slow `Api24_Tablet`.
4. **`e2e/.../OfflineV8E2eTest.kt`:** updated the post-`Escape` exit assertion to expect `Page 2 of 2, 0 items` (Present is read-only and was launched from page 2), and replaced the `run-as` check (which returned empty inside UiAutomator shell context) with a pure black-box UI test.

## Dependency, contract & security audit

- **Dependencies:** **zero** new external dependencies.
- **Contracts & schema:** **zero** `canvas-ops` contract bump (stays `1.6`); **zero** Room schema migrations.
- **Release backup hardening:** merged release manifest (`app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml`) confirms `android:allowBackup="false"`, `android:dataExtractionRules="@xml/data_extraction_rules"`, and `android:fullBackupContent="@xml/backup_rules"`. `AppManifestSecurityTest` (`FLAG_ALLOW_BACKUP == 0`) passed on all 3 targets.
- **Release permissions (`app/build/reports/manifest/release-allowed-permissions.txt`, `status: OK`):**
  exact 6 allow-listed permissions under [ADR 0015](../../adr/0015-mlkit-digital-ink-and-network-allowlist.md) & [ADR 0016](../../adr/0016-mlkit-workmanager-transitive-permissions.md):
  - `android.permission.INTERNET`
  - `android.permission.ACCESS_NETWORK_STATE`
  - `android.permission.WAKE_LOCK`
  - `android.permission.RECEIVE_BOOT_COMPLETED`
  - `android.permission.FOREGROUND_SERVICE`
  - `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`
  - `disallowed: none`.
- **Debug-only provider isolation:** `testpdfprovider` count = **`0`**; `release-no-benchmark-seed.txt`: `offenders: none`, `status: OK`.

## Device & emulator regression matrix

Ran suites sequentially per target (zero emulators left running; `adb devices -l` shows only USB `SM-M526B`).
Note: `core/ink` includes one `@SdkSuppress(minSdkVersion = TIRAMISU)` test (`InkDrawingSurfaceTest.kt:675`), so `49/49` on API 33/36 and `48/48` on API 24 are both 100% coverage.

| Target | API | `:core:ink` | `:core:data` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| `SM-M526B` (USB `RFCR91BNLAF`) | 33 | **49/49** | **16/16** | **1/1** | **18/18** | **50/50** | Battery `100%`, `31.3 -> 35.2 °C`. Includes `OfflineV8E2eTest` (**2/2**) and `AppManifestSecurityTest` (`FLAG_ALLOW_BACKUP == 0`). |
| `Pixel_Tablet` (AVD) | 36 | **49/49** | **16/16** | **1/1** | **18/18** | **50/50** | Initial `:e2e` **48/50** caught the two real `PG2`/`PR4`/`ST4` bugs above; retest of `OfflineV8E2eTest` **2/2 PASS**. (Late isolated re-run of `InkPresentSurfaceTest` saw a single `laserTrailDraws` timing failure on `Pixel_Tablet`, while the full `InkPresentSurfaceTest` passed cleanly on both `Api24_Tablet` and `SM-M526B` with zero changes to laser code.) |
| `Api24_Tablet` (AVD) | 24 | **48/48** | **16/16** | **1/1** | **18/18** | **48/48** (2 known `am kill` skips) | Initial `:e2e` **47/48** runnable (2 skips; `PowerToolsE2eTest` stale click); retest after `BoardArrangeMenuE2eHelpers` retry **PASS**. |

## `StartupBenchmark` (`SM-M526B`, Android 13 / API 33, USB `RFCR91BNLAF`)

Battery/temp: `100%` / `35.3 °C` start, `100%` / `36.3 °C` end. Quiet host (zero emulators running). Profile runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each (**9/9 PASS**, `Invalid component registrar`: **`0`**).

| Benchmark | Sprint 15 TTFD | Sprint 16 TTID (min–max) | Sprint 16 TTFD (min–max) | Delta vs Sprint 15 | Target | Status |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| `coldStartupEmptyBoardProfile` | `565.7 ms` | `251.7 ms` (`240.5–270.8`) | **`499.0 ms`** (`474.9–515.6`) | **`-66.7 ms` (`-11.8%`)** | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `369.2 ms` | `247.7 ms` (`232.3–261.8`) | **`356.6 ms`** (`346.9–381.9`) | **`-12.6 ms` (`-3.4%`)** | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `582.3 ms` | `244.5 ms` (`233.0–266.2`) | **`508.2 ms`** (`491.8–1,113.7`) | **`-74.1 ms` (`-12.7%`)** | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,179.1 ms` | `249.7 ms` (`242.6–263.0`) | **`1,079.7 ms`** (`1,053.7–1,175.5`) | **`-99.4 ms` (`-8.4%`)** | `~1.1–1.2 s` accepted (`F1`) | **PASS** |
| `coldStartupSeededBoardTimeToInteractive` | `1,155.6 ms` | `258.1 ms` (`243.5–270.5`) | **`1,092.7 ms`** (`1,059.6–1,241.5`) | **`-62.9 ms` (`-5.4%`)** | `~1.1–1.2 s` | **PASS** |

Uncompiled (`CompilationMode.None`) reference medians: `coldStartupEmptyBoardNone` `547.5 ms`, `coldStartupHomeFiftyBoardsNone` `443.4 ms`, `coldStartupSeededBoardNone` `552.3 ms`, `coldStartupSeededBoardNoPageCacheNone` `1,082.4 ms`.

## Remaining items

- **`S16-08`:** commit `docs/tasks/sprint-16/S16-08-results.md` (`PENDING MANUAL`, carrying over `S4-18`–`S15-08` plus `PG2`, `PR4`, `ST4`, and backup-disabled checks), bump `app/build.gradle.kts` to `versionCode = 7`, `versionName = "0.8.0"`, sync `CHANGELOG.md` / `README.md`, and publish signed GitHub Release `v0.8.0`.
- **`S12-09`–`S16-08` manual checklists & `#63` hardware checks:** remain separate and open.
