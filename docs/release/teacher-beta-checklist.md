# Teacher-Beta Release Checklist

Checklist for cutting, verifying, and sideloading a Chalkmate beta/release APK/AAB (`v0.16.0`, `versionCode = 15`, `S9-07`, `S12-08`, `S16-03`, `S17-07`, `S18-07`, `S19-06`, `S20-06`, `S21-05`, `S22-07`, `S23-08`, `S24-12`, `RB1`, `RB2`, `S1`).
Starting in `v0.4.0` (Sprint 12, [ADR 0015](../adr/0015-mlkit-digital-ink-and-network-allowlist.md) &
[ADR 0016](../adr/0016-mlkit-workmanager-transitive-permissions.md)), the app stays local-first with
**zero accounts, zero board uploads, zero OS cloud Auto Backup (`allowBackup="false"`, `S16-04`), and zero ad/crash SDKs**, while bundling ML Kit Digital Ink
`19.0.0` solely for explicit, user-triggered on-device handwriting language-pack downloads (`~20 MB` each).

## 1. Automated release & least-privilege verification

Run from the repository root before every beta cut:

```bash
./gradlew :app:assembleRelease :app:bundleRelease \
  :app:checkReleaseAllowedPermissions \
  :app:checkReleaseNoBenchmarkSeedProvider \
  :architecture-tests:test --no-daemon
```

Verified on `v0.15.0` (`S23-08`; re-verified on `v0.16.0` in `S24-12` — see `docs/tasks/sprint-24/sprint-24-review.md`):

- [x] `minifyReleaseWithR8` and `convertShrunkResourcesToBinaryRelease` succeed via signed GitHub Release workflow (`.github/workflows/release.yml`, `chalkmate-v0.12.0.apk` `38.9 MB`, `chalkmate-v0.12.0.aab` `23.5 MB`).
- [x] `zipalign -c -P 16 -v 4` and 16 KB `LOAD` alignment verified on `arm64-v8a` and `x86_64` `.so` files (`S12-08`).
- [x] `app/build/reports/manifest/release-allowed-permissions.txt`: allows **only** the 6 approved
      permissions under ADR 0015 & ADR 0016 (`INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`,
      `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`).
      `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `CAMERA`, `RECORD_AUDIO`, and location remain absent
      (`disallowed: none`, `status: OK`).
- [x] `app/build/reports/manifest/release-no-benchmark-seed.txt`: `offenders: none` (`status: OK`); `testpdfprovider` count = `0`.
- [x] [`app/src/main/res/xml/file_paths.xml`](../../app/src/main/res/xml/file_paths.xml) restricts
      `FileProvider` strictly to `<cache-path name="exports" path="exports/" />`.
- [x] (`S16-04`) Verify `android:allowBackup="false"` and explicit exclude rules in `data_extraction_rules.xml` and `backup_rules.xml`.
- [x] (`S17-08`, `S18-07`, `S21-05`, [ADR 0021](../adr/0021-default-beta-gateway-and-health-check.md)) Verify zero `GEMINI_API_KEY`, `JWT_SECRET`, or cloud credentials exist in the release APK/DEX strings, release `networkSecurityConfig = 0` / `usesCleartextTraffic = 0`, `GatewayLoopbackPolicy` is bound to `ApplicationInfo.FLAG_DEBUGGABLE`, and `DataStoreGatewayEndpointRepository` pre-configures `https://3.6.120.164.sslip.io` (the only non-secret gateway URL) with persistent explicit `Clear` (`""` sentinel) and zero auto-send on launch.

## 2. Signing hygiene (zero committed secrets)

- [ ] Generate or retrieve the teacher-beta upload/sideload keystore **outside** the repository
      (keep encrypted offline backups of the keystore file and passwords).
- [ ] Pass signing credentials via `~/.gradle/gradle.properties` or environment variables:
      `UPLOAD_STORE_FILE` (absolute path or `~/...`), `UPLOAD_KEY_ALIAS` (defaults to `nidhi`),
      `UPLOAD_STORE_PASSWORD` (defaults to empty), and `UPLOAD_KEY_PASSWORD` (defaults to empty).
      When `UPLOAD_STORE_FILE` is unset or missing, release builds stay unsigned (safe for CI).
      `.gitignore` already excludes `*.keystore`, `*.jks`, `keystore.properties`,
      `secrets.properties`, `*.apk`, and `*.aab`.
- [ ] Verify the signed APK signature before sharing with teachers:
      `apksigner verify --print-certs <path-to-signed-chalkmate.apk>`
- [x] Final Play Store `applicationId` confirmed as `com.advik.whiteboard` (2026-12-24).

## 3. Offline sideload procedure

- [ ] Confirm target tablet/phone meets `minSdk 24` (`Android 7.0+`) and has sufficient free storage
      for local boards and imported images.
- [ ] Install over USB (`adb install -r <signed.apk>`) or transfer the signed APK locally and allow
      installation from the local file manager on the test device only.
- [ ] Launch Chalkmate **with Wi-Fi and mobile data off** (airplane mode) and confirm:
      - Cold start opens a blank board on first install (or Home / last board on relaunch).
      - Zero permission prompts appear on launch, drawing, template creation, or board duplication.

## 4. Privacy, Play Data safety & DPDP verification (zero accounts)

- [ ] No sign-in screen, student roster, or board/stroke upload exists. Handwriting recognition runs
      strictly on-device after explicit user download of the `~20 MB` English (`en`) or Hindi (`hi`) pack.
- [ ] **Play Data safety disclosure draft (ML Kit Digital Ink `19.0.0`, `v0.4.0`):**
      - Disclose **App info and performance → Diagnostics / Device or other IDs (SDK metrics)** as
        collected by Google ML Kit Digital Ink SDK (device model, OS version, app version, error codes,
        and model-download events) to support model delivery and performance monitoring.
      - Handwriting strokes, board pages, titles, tags, text, and inserted images are **never** uploaded.
      - Network permissions (`INTERNET`, `ACCESS_NETWORK_STATE`) and transitive WorkManager permissions
        (`WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`) are documented in
        [ADR 0015](../adr/0015-mlkit-digital-ink-and-network-allowlist.md) and
        [ADR 0016](../adr/0016-mlkit-workmanager-transitive-permissions.md).
- [ ] Image insertion uses Android Photo Picker (`PickVisualMedia`, `ImageOnly`) with zero storage
      permissions; `LocalImageNormalizer` re-encodes to PNG and strips EXIF/GPS metadata.
- [ ] Deleting a board removes its op log, per-board `dry_pages/<hash>/` cache, and any image assets
      not referenced by another board (cross-board asset protection preserves duplicated boards).
- [ ] Home thumbnails read strictly from app-private `cacheDir/dry_pages/<hash>/` (hashed folder
      names, zero raw board IDs exposed, cleared on `onTrimMemory`).

## 5. `.chalkmate` backup & restore QA

Run on at least one physical device after installing the signed beta APK:

- [ ] Create a board with strokes, shapes, Devanagari text, and an inserted image (plus a second
      page with a ruled or grid background).
- [ ] Open `Share` -> `Board backup` -> `Export & share backup`, save the `.chalkmate` ZIP locally
      via Android's share chooser (zero permission prompts).
- [ ] Return to Home, delete the board, force-stop and relaunch Chalkmate, and verify the board is
      gone.
- [ ] Tap `Import backup` on Home (`OpenDocument`), select the saved `.chalkmate` file, and confirm
      the toast `"Imported '<title>'"` appears and all pages, elements, images, and undo history
      replay faithfully without overwriting existing boards.
- [ ] Attempt to import a corrupted/non-ZIP file and confirm `"Couldn't import backup. Check the
      file and try again."` appears cleanly with existing boards intact.

## 6. Home polish & smoke QA on the signed build

- [ ] Create a board from `Templates` (`Ruled lesson`, 3 pages) -> lands on page 1 -> persists after
      force-stop.
- [ ] Duplicate that board from the Home overflow menu -> `"<title> copy"` appears -> source board
      remains untouched -> persists after force-stop.
- [ ] Verify visited boards show 16:9 thumbnail previews on Home and unvisited boards show the calm
      paper placeholder.

## 7. Open manual & hardware gates

These checks require human testers or dedicated hardware and must **not** be marked done from
emulators or automated proxies:

- [ ] Sprint 8–21 manual TalkBack & feature checklists (`S8-12`–`S21-07`, including `Settings -> Test connection` and live Gemini Autopilot v2–v4 multi-page review against `https://3.6.120.164.sslip.io`) (`PENDING MANUAL`)
- [ ] Active-stylus tablet check (`D1`), optional projector check (`C2`), and reference device selection: GitHub issue `#63`
