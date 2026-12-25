# Offline Classroom v0.8 (Shared Thumbnails, Present Clicker, Settings Storage, Backup Hardening) — Sprint 16 (`v0.8.0`)

- Status: **Approved by the product owner, 2026-12-25** (incl. default choices)
- Owner: product owner (drafted by A0)
- Sprint: 16 (weeks 31–32), targeting signed **`v0.8.0`** (`versionCode = 7`)
- Builds on: [Offline Classroom v0.7 (`v0.7.0`)](offline-classroom-v7.md)
- CanvasOp contract: **no change** (`contracts/canvas-ops.schema.json` remains `1.6`).
- Room schema: **no migrations**.
- New dependencies: **none**.
- Permissions: **no change** (exact 6 allow-listed permissions from [ADR 0015](../adr/0015-mlkit-digital-ink-and-network-allowlist.md) and [ADR 0016](../adr/0016-mlkit-workmanager-transitive-permissions.md)).

## User goal

Teachers using Chalkmate offline daily want to:

1. **Consistent, fast slide previews everywhere (`PG2`):** share one off-main-thread `16:9` cached thumbnail component in `core:ui` across Home, Board `"Pages"`, and Present `"Pages"`, removing duplication and adding visual slide previews to Present mode with zero op-log decode.
2. **Present with a clicker or keyboard (`PR4`):** step slides using `ArrowRight`/`PageDown`/`Space`/`Enter` and `ArrowLeft`/`PageUp`, toggle laser with `L`, and dismiss/exit with `Escape`.
3. **See app version & manage thumbnail cache (`ST4`):** inspect the current version string and dry-page preview cache size in `Settings`, and clear cached previews safely without touching any boards or images.
4. **Stay strictly on-device with accurate Play docs (`DOC2`):** disable silent Android Auto Backup (`android:allowBackup="false"` + clean `data_extraction_rules.xml` / `backup_rules.xml`), sync `threat-model.md` and `teacher-beta-checklist.md` through `v0.8.0`, and inventory Play Store screenshots/assets.

## Detailed requirements

### Shared `core:ui` thumbnail preview & Present `"Pages"` thumbnails (`PG2`)

- `core:ui` (`com.chalkmate.core.ui.api`):
  - Add `LocalThumbnailDecodeDispatcher` (`compositionLocalOf<CoroutineDispatcher> { Dispatchers.Default }`).
  - Add `CachedThumbnailPreview(pngBytes: ByteArray?, fallbackIcon: ImageVector, ...)` rendering a crisp bordered `16:9` preview decoded off the main thread via `produceState` + `withContext(decodeDispatcher)`, falling back to a calm placeholder surface showing `fallbackIcon` on cache miss or decode failure.
- `feature:home` & `feature:board`:
  - Delegate thumbnail rendering to `CachedThumbnailPreview`, removing duplicated `BitmapFactory` decode helpers.
- `feature:present`:
  - Add `@BindsOptionalOf PageThumbnailProvider` in `PresentHiltModule.kt`.
  - Load cached thumbnails on demand on `dispatchers.io` when `PresentPageListSheet` opens (cache-only, zero op-log decode, rethrowing `CancellationException`).
  - Render `16:9` `CachedThumbnailPreview` beside each row in `PresentPageListSheet`.

### Present keyboard & slide-clicker navigation (`PR4`)

- `feature:present`:
  - Attach `onPreviewKeyEvent` + `focusable` on `PresentScreen` (respecting active modal sheets/overlays):
    - `DirectionRight`, `PageDown`, `Spacebar`, `Enter` (`KeyEventType.KeyDown`) → `onNextPage()` (when `canGoNext`)
    - `DirectionLeft`, `PageUp` → `onPreviousPage()` (when `canGoPrevious`)
    - `Escape` → close `"Pages"` sheet if open, otherwise `onExitClick()`
    - `L` → `onToggleLaser()` (when enabled)
  - Keep existing polite live-region announcements working cleanly.

### Settings version label & dry-page preview cache control (`ST4`)

- `core:domain`: add `PreviewCacheManager` (`suspend fun getCacheSizeBytes(): Long`, `suspend fun clearCache(): Long`).
- `core:testing`: add `FakePreviewCacheManager`.
- `app/`:
  - Implement `AppPreviewCacheManager` measuring and deleting **only** `cacheDir/dry_pages/` and clearing both `AppBoardThumbnailProvider` and `AppPageThumbnailProvider` in-memory LRU caches (never touching Room or `filesDir/`). Bind in `AppModule`.
  - Read app version string via `PackageManager` (`buildConfig = false`) and pass to `SettingsRoute` (`ChalkmateNavHost`).
- `feature:settings`:
  - Add `@BindsOptionalOf PreviewCacheManager` in `SettingsHiltModule.kt`.
  - Add `"Storage"` section showing formatted cache size (`0 B`, `KB`, `MB`), `>= 48 dp` `"Clear preview cache"` button (disabled at `0 B`, polite status announcement `"Preview cache cleared"` on success, zero board loss), and version line inside `"About"`.

### Cloud-backup hardening, security/beta doc sync & Play Store asset kit (`DOC2`)

- `app/`:
  - Set `android:allowBackup="false"` in `app/src/main/AndroidManifest.xml`.
  - Replace template `TODO` in `app/src/main/res/xml/data_extraction_rules.xml` and `app/src/main/res/xml/backup_rules.xml` with explicit exclude rules matching official Android 12+ and legacy docs so boards leave the device only via explicit `.chalkmate` export.
- Docs:
  - Update `docs/security/threat-model.md` through `v0.8.0` (`pg_<16-hex>_`, `LS7`, `PG2`, `PreviewCacheManager`, backup disabled).
  - Update `docs/release/teacher-beta-checklist.md` from `v0.4.0` to `v0.8.0`.
  - Add `docs/release/play-store-assets.md` checking the launcher icon source and inventorying existing light/dark Roborazzi PNGs for phone & tablet listings plus remaining manual/marketing items (`1024 × 500` feature graphic, public privacy-policy URL).

## Acceptance criteria

- [ ] `core:ui` exposes `CachedThumbnailPreview` and `LocalThumbnailDecodeDispatcher` with tests; `feature:home`, `feature:board`, and `feature:present` all reuse it with zero duplicate `BitmapFactory` thumbnail decoders.
- [ ] Present `"Pages"` sheet displays cached `16:9` thumbnails for visited pages and calm paper placeholders for unvisited pages, with zero op-log decode.
- [ ] Present keyboard/clicker keys (`ArrowRight`/`PageDown`/`Space`/`Enter`, `ArrowLeft`/`PageUp`, `Esc`, `L`) work cleanly without interfering with open sheets.
- [ ] Settings shows the real app version label, real dry-page preview cache size, and a `>= 48 dp` `"Clear preview cache"` button that clears only `dry_pages` + LRU caches and announces completion politely.
- [ ] `android:allowBackup="false"` and clean `data_extraction_rules.xml` / `backup_rules.xml` pass `lintDebug` and `AppManifestSecurityTest` with exact 6 allow-listed permissions and zero `testpdfprovider`.
- [ ] `threat-model.md`, `teacher-beta-checklist.md`, and `play-store-assets.md` accurately reflect `v0.8.0`.
- [ ] `S16-07` passes `OfflineV8E2eTest`, `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` (API 36), and `Api24_Tablet` (API 24); `S16-08` commits `PENDING MANUAL` checklist and cuts signed `v0.8.0` (`versionCode = 7`).

## Out of scope

- AI Autopilot (`core:network`, `core:ai`, `feature:autopilot`, `backend/`).
- Marketing artwork creation (`1024 × 500` feature graphic) or hosting the public HTTPS privacy policy.
- `S12-09`/`S13-10`/`S14-09`/`S15-08` manual checklists and `#63` hardware checks (tracked separately).

## Approved defaults

1. Disable Android Auto Backup (`android:allowBackup="false"` + explicit exclude rules in `data_extraction_rules.xml` and `backup_rules.xml`).
2. `"Clear preview cache"` clears `cacheDir/dry_pages/` + in-memory thumbnail LRUs immediately on tap (zero board loss) with polite announcement `"Preview cache cleared"`.
3. Present hardware keys: `ArrowRight`/`PageDown`/`Space`/`Enter` next, `ArrowLeft`/`PageUp` previous, `Esc` dismiss/exit, `L` toggle laser.
4. Bump to `versionName = "0.8.0"`, `versionCode = 7` and publish signed GitHub Release `v0.8.0`.
