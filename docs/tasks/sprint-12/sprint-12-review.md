# Sprint 12 Review: On-device Handwriting-to-Text (`EN`/`HI`, `v0.4.0`)

Date: `2026-12-25` · Spec: [handwriting-recognition-v1.md](../../specs/handwriting-recognition-v1.md) · Task plan: [README.md](README.md)

## Delivered PRs

All Sprint 12 implementation PRs are merged on `main` (`cf01d7c`):

- **Planning:** `#242` (`609997b`) spec, `ADR 0015`, and task plan (`S12-01`–`S12-10`).
- **Wave 1 (guardrails & ports):**
  - `S12-01` `#243` (`ea37cea`): replaced `NoInternetPermissionCheck` with `checkReleaseAllowedPermissions` (`ADR 0015`), updated `AppManifestSecurityTest`, `.github/workflows/release.yml`, and docs.
  - `S12-02` `#244` (`eb3e9e8`): added `ChalkmateIcons.HandwritingToText` and `ChalkmateIcons.ModelDownload`.
  - `S12-03` `#245` (`2e38a12`): added `HandwritingLanguage`, `HandwritingModelState`, `HandwritingModelManager`, `StrokeRecognizer`, `RecognizeStrokesResult`, `UpdateHandwritingLanguageUseCase`, `RecognizeStrokesToTextUseCase`, and `SessionSettings.handwritingLanguage`.
- **Wave 2 (data, testing & SDK):**
  - `S12-04` `#246` (`20e909c`): persisted `handwriting_language_v1` in `SettingsDataStore` and added `HandwritingFixtures`.
  - `S12-05` `#247` (`971ada9`): added `com.google.mlkit:digital-ink-recognition:19.0.0` in `core:recognition`, `MlKitStrokeMapper`, `MlKitHandwritingModelManager` (zero auto-download), `MlKitStrokeRecognizer`, `RecognitionHiltModule`, and `ADR 0016` (allow-listing WorkManager transitive permissions).
- **Wave 3 (features):**
  - `S12-06` `#248` (`c3fca8f`): Settings language radio selector, explicit `~20 MB` pack download/delete rows, privacy disclosure, updated `About and privacy` note, unit/a11y/Roborazzi tests.
  - `S12-07` `#249` (`cf01d7c`): Board `"Convert to text"` action inside `LassoSelectionBar` (pure-stroke selections only), `BoardHandwritingController`, polite announcements, missing-model prompt with `Settings` shortcut, unit/a11y/Roborazzi tests.
- **Wave 4 (QA, security & A9 review):**
  - `S12-08` (this PR): `HandwritingE2eTest` (with `20 s` `MODEL_STATUS_WAIT_MS` for cold ML Kit MDD initialization), removed stale pre-ADR 0015 `MainActivityProcessDeathTest.appDoesNotRequestInternetPermission`, fixed release-blocking R8 full-mode `ComponentRegistrar.<init>()` stripping (`app/proguard-rules.pro`) and made `RemoteModelManager` lazy in `MlKitHandwritingModelManager`, release APK/AAB/16 KB/permission audit, `docs/release/teacher-beta-checklist.md` Play Data safety draft, PR `#226` A9 review, `SM-M526B` + `StartupBenchmark`, and emulator matrix (`Pixel_Tablet` API 36, `Api24_Tablet` API 24).

## Dependency, contract, size & security audit

- **Dependency:** `com.google.mlkit:digital-ink-recognition:19.0.0` only (isolated to `core:recognition`, `ARCH-003` clean; PO-approved licence & Aug 29, 2025 maintenance waiver).
- **Contracts & schema:** zero `canvas-ops` bump (stays `1.6`); zero Room schema migrations.
- **Release permissions (`app/build/reports/manifest/release-allowed-permissions.txt`, `status: OK`):**
  exact 6 allow-listed permissions under [ADR 0015](../../adr/0015-mlkit-digital-ink-and-network-allowlist.md) & [ADR 0016](../../adr/0016-mlkit-workmanager-transitive-permissions.md):
  - `android.permission.INTERNET`
  - `android.permission.ACCESS_NETWORK_STATE`
  - `android.permission.WAKE_LOCK` (transitive from `androidx.work:work-runtime:2.7.0`)
  - `android.permission.RECEIVE_BOOT_COMPLETED` (transitive from `androidx.work:work-runtime:2.7.0`)
  - `android.permission.FOREGROUND_SERVICE` (transitive from `androidx.work:work-runtime:2.7.0`)
  - `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`
  - `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `CAMERA`, `RECORD_AUDIO`, and location remain absent (`disallowed: none`).
  - `app/src/main/res/xml/file_paths.xml` remains scoped strictly to `<cache-path name="exports" path="exports/" />`.
- **Release APK / AAB sizes & 16 KB page-size alignment:**
  - Universal `app-release.apk`: **`37 MB`** (up from `7.8 MB` before ML Kit `libdigitalink.so`).
  - Signed `app-release.aab`: **`22 MB`** (all ABIs compressed).
  - `libdigitalink.so` per ABI: `arm64-v8a` **`6.89 MB`** (`6,891,488 B`), `armeabi-v7a` **`4.47 MB`** (`4,466,476 B`), `x86_64` **`8.77 MB`** (`8,771,480 B`), `x86` **`8.98 MB`** (`8,984,152 B`).
  - `zipalign -c -P 16 -v 4 app-release.apk`: **`Verification successful`**.
  - `llvm-readelf -l` on all extracted `arm64-v8a` and `x86_64` `.so` files (`libdigitalink.so`, `libink.so`, `libgraphics-core.so`, `libandroidx.graphics.path.so`, `libdatastore_shared_counter.so`): every `LOAD` segment is **`0x4000` (16 KB) aligned**.
- **Play Data safety draft:** updated in [teacher-beta-checklist.md](../../release/teacher-beta-checklist.md) to disclose ML Kit SDK diagnostic metrics (device, OS, app version, errors, model-download events) while keeping handwriting strokes, pages, text, tags, and images strictly on-device.

## Post-merge A9 security review: PR `#226` (`AppPdfPageImporter`)

Reviewed `AppPdfPageImporter.kt`, `AppModule.kt`, `ChalkmateNavHost.kt`, and `AppPdfPageImporterInstrumentedTest.kt` on `2026-12-25`.

- **Verdict:** **Approved (with 2 low-severity hardening notes)** — no critical, high, or medium findings.
- **Verified controls:**
  - `isAllowedPdfImportUri` permits only `content://` URIs with a non-blank authority (`file://`, blank, and empty URIs fail with `IllegalArgumentException`).
  - `ChalkmateNavHost` uses `ActivityResultContracts.OpenDocument` (`application/pdf`) with zero storage permissions.
  - Read-only `openFileDescriptor(parsed, "r")`, `MAX_IMPORT_PDF_PAGES = 20` cap, `pageCount >= 1`, aspect-preserving `ARGB_8888` rendering clamped to `<= 1600×900`, `MAX_BOARD_IMAGE_PNG_BYTES` (`16 MiB`) payload check.
  - `ParcelFileDescriptor`, `PdfRenderer`, `PdfRenderer.Page`, and `Bitmap` released strictly via `use`/`finally`; `CancellationException` rethrown; corrupt/empty/password-protected PDFs return `Result.failure`.
- **Low-1 (hardening):** `isAllowedPdfImportUri` does not reject our own `FileProvider` authority (`${context.packageName}.fileprovider`). Safe today because `OpenDocument` gates user selection (and instrumented tests use `FileProvider` URIs), so only worth adding a caller-level guard if PDF URIs are ever accepted from external `Intent`s.
- **Low-2 (memory headroom):** `renderedPngs` retains up to `20` PNG byte arrays in memory before returning. Typical slides are small, so streaming directly into `LocalImageAssetStore` is an optional future improvement for low-RAM devices.

## `S12-08`: Emulator regression matrix

Ran sequentially one emulator at a time on `emulator-5554` with automatic `adb -s emulator-5554 emu kill` cleanup (zero emulators left running).

| Emulator | API | `:core:ink` | `:core:data` | `:app` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| `Pixel_Tablet` | 36 | **47/47** | **15/15** | **15/15** | **41/41** | `HandwritingE2eTest` **2/2 PASS**, `ClassroomV3E2eTest` **3/3 PASS**. `MainActivityUiConfigurationTest` passed **1/1** on clean retry after one transient emulator `libhwui.so` `DrawFrameTask::run()` `SIGSEGV` during rapid recreate (passed on run 1 and retry; zero app/ML Kit frames). |
| `Api24_Tablet` | 24 | **46/46** | **15/15** | **15/15** | **39/41** (2 known `am kill` skips) | 100% green on first run (`ProcessDeathE2eTest` and `ZoomE2eTest` skip as expected on API 24). |

### Test & release fixes surfaced during `S12-08`

1. `app/src/androidTest/kotlin/com/chalkmate/app/MainActivityProcessDeathTest.kt`: removed stale pre-ADR 0015 `appDoesNotRequestInternetPermission` duplicate (`AppManifestSecurityTest` enforces the exact ADR 0015 + ADR 0016 permission allow-list).
2. **`app/proguard-rules.pro` (release-blocking R8 fix caught by `StartupBenchmark`):** `com.google.firebase:firebase-components:16.1.0` keeps `ComponentRegistrar` classes without `{ public <init>(); }`, so R8 full mode stripped `<init>()` from `CommonComponentRegistrar` and `DigitalInkRecognitionRegistrar`, causing `ComponentDiscovery` to log `NoSuchMethodException` and `RemoteModelManager.getInstance()` to throw `NullPointerException` on Board launch. Added `-keep class * implements com.google.firebase.components.ComponentRegistrar { public <init>(); }` (`Invalid component registrar` count dropped to `0`; `DigitalInkRecognitionRegistrar.getComponents()` confirmed on R8-minified cold launch).
3. `core/recognition/src/main/kotlin/com/chalkmate/core/recognition/internal/MlKitHandwritingModelManager.kt`: changed `remoteModelManager` from eager constructor init to `by lazy` so cold Board startup avoids initializing ML Kit `RemoteModelManager` until Settings or `"Convert to text"` is actually used.
4. `e2e/src/main/kotlin/com/chalkmate/e2e/HandwritingE2eTest.kt`: increased wait for `"Download English model in Settings"` from `UI_WAIT_MS` (`5 s`) to `MODEL_STATUS_WAIT_MS` (`20 s`) because ML Kit `19.0.0`'s first-ever `isModelDownloaded()` parses `808` manifest entries and `725` pack mappings synchronously (`> 5.2 s` on `SM-M526B`).
- Note: `core:recognition` currently has JVM unit tests only (`MlKitStrokeMapperTest.kt`); no `core:recognition/src/androidTest/` suite exists yet.

## `S12-08`: Physical device (`SM-M526B`, Android 13 / API 33) & `StartupBenchmark`

- `:core:ink:connectedDebugAndroidTest`: **47/47 PASS**
- `:core:data:connectedDebugAndroidTest`: **15/15 PASS**
- `:app:connectedDebugAndroidTest`: **15/15 PASS** (incl. `AppManifestSecurityTest` and `AppPdfPageImporterInstrumentedTest`)
- `:e2e:connectedDebugAndroidTest`: **41/41 PASS** — initial wireless run passed **29/30** (`ClassroomV3E2eTest` **3/3**, `settingsShowsHandwritingLanguagePacksPrivacyNoticeAndPersistsSelection` PASS) before wireless ADB dropped at test #30; USB (`RFCR91BNLAF`) re-run of the 5 remaining classes (`HandwritingE2eTest` **2/2**, `PresentAndEditingE2eTest` **4/4**, `ProcessDeathE2eTest` **1/1**, `TeachingElementsE2eTest` **4/4**, `ZoomE2eTest` **3/3**) passed **14/14** (`30% -> 32%`, `35.6 -> 35.9 °C`).

### `StartupBenchmark` (`SM-M526B`, Android 13 / API 33, USB `RFCR91BNLAF`)

Battery/temp: `32%` / `35.9 °C` before `:benchmarks` build, `39%` / `38.1 °C` end. Profile runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each (**9/9 PASS**, `Invalid component registrar`: `0`).

| Benchmark | Sprint 11 TTFD | Sprint 12 TTID (min–max) | Sprint 12 TTFD (min–max) | Delta vs Sprint 11 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `481.9 ms` | `254.9 ms` (`248.5–273.7`) | **`516.2 ms`** (`504.4–545.8`) | `+34.3 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `360.8 ms` | `267.1 ms` (`252.2–277.0`) | **`391.6 ms`** (`369.5–417.3`) | `+30.8 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `468.7 ms` | `263.1 ms` (`249.7–293.3`) | **`539.4 ms`** (`521.9–1,166.1`) | `+70.7 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,075.0 ms` | `260.5 ms` (`254.2–298.7`) | **`1,098.7 ms`** (`1,070.4–1,136.9`) | `+23.7 ms` | `~1.1 s` accepted (`F1`) | **PASS** |
| `coldStartupSeededBoardTimeToInteractive` | `1,103.7 ms` | `262.6 ms` (`256.8–290.8`) | **`1,103.0 ms`** (`1,076.6–1,168.8`) | `-0.7 ms` | `~1.1 s` | **PASS** |

Uncompiled (`CompilationMode.None`) reference medians: `coldStartupEmptyBoardNone` `580.9 ms`, `coldStartupHomeFiftyBoardsNone` `456.9 ms`, `coldStartupSeededBoardNone` `591.5 ms`, `coldStartupSeededBoardNoPageCacheNone` `1,207.8 ms`.

## Remaining items

- **`S12-09` (`S4-18`–`S11-09` carry-overs + Sprint 12 flows):** manual TalkBack, real EN/HI handwriting accuracy, and offline post-download checklist (`PENDING MANUAL`).
- **`S12-10`:** bump `app/build.gradle.kts` to `versionCode = 3`, `versionName = "0.4.0"` and cut signed GitHub release `v0.4.0`.
- **`#63`:** physical active-stylus tablet check (`D1`), optional projector check (`C2`), and reference device selection — separate and open.
