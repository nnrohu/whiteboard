# Sprint 15 Review: Offline Classroom v0.7 (`v0.7.0`)

Date: `2026-12-25` · Spec: [offline-classroom-v7.md](../../specs/offline-classroom-v7.md) · Task plan: [README.md](README.md)

## Delivered PRs

All Sprint 15 implementation, docs, and profile PRs are merged on `main` (`9c6f746`):

- **Planning:** `#274` (`52549c4`) approved `offline-classroom-v7` spec and task plan (`S15-01`–`S15-08`).
- **Wave 1 (icons, port & docs):**
  - `S15-01` `#275` (`8703b4d`): redrew `ChalkmateIcons.RotateLeft`/`RotateRight` as circular arrows with centered mini-square and added `ChalkmateIcons.Arrange` stacked layers icon in `core:designsystem`.
  - `S15-02` `#276` (`a83cd79`): added pure-Kotlin `PageThumbnailProvider` port (`core:domain`) and `FakePageThumbnailProvider` (`core:testing`).
  - `S15-03` `#277` (`559420c`): synced `CHANGELOG.md` and root `README.md` (removing stale `"no INTERNET permission"` copy) and added `docs/release/play-store-listing.md` aligned with `docs/security/threat-model.md`.
- **Wave 2 (cache & wiring):**
  - `S15-04` `#278` (`da1eb8f`): folded opaque `pg_<16-hex>_` prefix into `DryPageDiskCache.computeRevisionImageKey`, exposed read-only `findLatestDryPageThumbnailForPage`, added LRU-cached `AppPageThumbnailProvider` in `app/`, bound `@Singleton PageThumbnailProvider` in `AppModule`, cleared on `MainActivity.onTrimMemory`, and added `AppPageThumbnailProviderInstrumentedTest`.
- **Wave 3 (board UX):**
  - `S15-05` `#279` (`9d65ca6`): added `compactArrangeMenu` (`maxWidth < 600.dp`) `"Arrange"` dropdown menu (`LS7`) collapsing z-order + rotation while keeping `Delete`/`Clear` quickly reachable (flat inline buttons on tablets), demand-loaded cache-only `16:9` bordered page thumbnails with paper-background placeholders in `"Pages"` sheet (`PG1`), unit/a11y tests, and updated/new Roborazzi baselines.
- **Wave 4 (baseline profile):**
  - `S15-06` `#280` (`9c6f746`): extended `BaselineProfileGenerator` to cover `"Pages"`, Present, and Share hot paths and regenerated `baseline-prof.txt` (`26,842 -> 32,873` rules, `+6,786` / `-755`) and `startup-prof.txt` (`21,921 -> 24,105` rules, `+2,641` / `-457`) on physical `SM-M526B - 13`.
- **Wave 5 (QA, matrix & review):**
  - `S15-07` (this PR): added `OfflineV7E2eTest` (`LS7`, `PG1`) and `BoardArrangeMenuE2eHelpers`, updated `OfflineV6E2eTest` and `PowerToolsE2eTest` to use adaptive `clickArrangeAction`, fixed `HomeLabels.deleteBoardAt` stale-object dialog click on API 24, ran full `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` (API 36), and `Api24_Tablet` (API 24) matrices, and recorded results below.

## Dependency, contract & security audit

- **Dependencies:** **zero** new external dependencies.
- **Contracts & schema:** **zero** `canvas-ops` contract bump (stays `1.6`); **zero** Room schema migrations.
- **Release permissions (`app/build/reports/manifest/release-allowed-permissions.txt`, `status: OK`):**
  exact 6 allow-listed permissions under [ADR 0015](../../adr/0015-mlkit-digital-ink-and-network-allowlist.md) & [ADR 0016](../../adr/0016-mlkit-workmanager-transitive-permissions.md):
  - `android.permission.INTERNET`
  - `android.permission.ACCESS_NETWORK_STATE`
  - `android.permission.WAKE_LOCK`
  - `android.permission.RECEIVE_BOOT_COMPLETED`
  - `android.permission.FOREGROUND_SERVICE`
  - `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`
  - `disallowed: none`.
- **Debug-only test provider isolation:** `testpdfprovider` count in `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml` is **`0`**.

## Test & harness fixes surfaced during `S15-07`

1. **`e2e/.../BoardArrangeMenuE2eHelpers.kt`:** added adaptive `clickArrangeAction(label)` helper matching `BoardInsertMenuE2eHelpers` so `OfflineV6E2eTest` and `PowerToolsE2eTest` work seamlessly on both compact phones (`< 600 dp`, `"Arrange"` menu) and expanded tablets (`>= 600 dp`, flat inline buttons).
2. **`e2e/.../OfflineV7E2eTest.kt`:** on `Pixel_Tablet`, `By.desc("Reset rotation")` matched the inner Compose `Icon` node (whose `isEnabled` is `true`) instead of its disabled parent `IconButton`. Updated the check to inspect `if (resetBtn.isClickable) resetBtn else resetBtn.parent`. Verified **PASS** on both `SM-M526B` and `Pixel_Tablet`.
3. **`e2e/.../HomeLabels.kt`:** `deleteBoardAt` queried `By.text("Delete")` immediately after clicking the menu item and caught the dismissing menu item (`StaleObjectException`) on `Api24_Tablet`. Added wait for `HomeLabels.CANCEL` (confirm dialog) plus `StaleObjectException` retry. Verified **PASS** on `Api24_Tablet`.

## Device & emulator regression matrix

Ran suites sequentially per device/emulator (zero emulators left running; `adb devices -l` shows only USB `SM-M526B`).
Note: `core/ink` includes one `@SdkSuppress(minSdkVersion = TIRAMISU)` test (`InkDrawingSurfaceTest.kt:675`), so `49/49` on API 33/36 and `48/48` on API 24 are both 100% coverage.

| Target | API | `:core:ink` | `:core:data` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| `SM-M526B` (USB `RFCR91BNLAF`) | 33 | **49/49** | **16/16** | **1/1** | **18/18** | **48/48** | Includes `AppPageThumbnailProviderInstrumentedTest` (**2/2**) and `OfflineV7E2eTest` (**2/2**, also retested after tablet helper fix). |
| `Pixel_Tablet` (AVD) | 36 | **49/49** | **16/16** | **1/1** | **18/18** | **48/48** | Initial `:e2e` **47/48** (solely `OfflineV7E2eTest` `Reset rotation` child-Icon check); retest after fix **PASS**. |
| `Api24_Tablet` (AVD) | 24 | **48/48** | **16/16** | **1/1** | **18/18** | **46/46** (2 known `am kill` skips) | Initial `:e2e` **45/46** runnable (2 skips; `BoardsNavigationE2eTest` `deleteBoardAt` stale click); retest after `HomeLabels.CANCEL` fix **PASS**. |

## `StartupBenchmark` (`SM-M526B`, Android 13 / API 33, USB `RFCR91BNLAF`)

Battery/temp: `100%` / `35.8 °C` start, `100%` / `36.9 °C` end. Quiet host (zero emulators running). Profile runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each (**9/9 PASS**, `Invalid component registrar`: **`0`**).

| Benchmark | Sprint 14 TTFD | Sprint 15 TTID (min–max) | Sprint 15 TTFD (min–max) | Delta vs Sprint 14 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `571.6 ms` | `300.6 ms` (`293.3–382.5`) | **`565.7 ms`** (`549.9–719.6`) | `-5.9 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `434.1 ms` | `247.1 ms` (`233.5–262.0`) | **`369.2 ms`** (`346.4–389.5`) | **`-64.9 ms` (`-15.0%`)** | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `572.4 ms` | `304.1 ms` (`295.1–334.2`) | **`582.3 ms`** (`554.5–1,153.1`) | `+9.9 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,159.2 ms` | `308.0 ms` (`298.8–461.8`) | **`1,179.1 ms`** (`1,122.9–1,357.6`) | `+19.9 ms` | `~1.1–1.2 s` accepted (`F1`) | **PASS** |
| `coldStartupSeededBoardTimeToInteractive` | `1,167.0 ms` | `307.0 ms` (`298.3–361.1`) | **`1,155.6 ms`** (`1,123.7–1,227.7`) | `-11.4 ms` | `~1.1–1.2 s` | **PASS** |

Uncompiled (`CompilationMode.None`) reference medians: `coldStartupEmptyBoardNone` `555.2 ms`, `coldStartupHomeFiftyBoardsNone` `451.9 ms`, `coldStartupSeededBoardNone` `631.5 ms`, `coldStartupSeededBoardNoPageCacheNone` `1,242.5 ms`.

## Remaining items

- **`S15-08`:** commit `docs/tasks/sprint-15/S15-08-results.md` (`PENDING MANUAL`, carrying over `S4-18`–`S14-09` plus `LS7` and `PG1`), bump `app/build.gradle.kts` to `versionCode = 6`, `versionName = "0.7.0"`, and publish signed GitHub Release `v0.7.0`.
- **`S12-09`/`S13-10`/`S14-09`/`S15-08` manual checklists & `#63` hardware checks:** remain separate and open.
