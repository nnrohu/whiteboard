# Offline Teacher-Beta Release Checklist

Checklist for cutting, verifying, and sideloading an offline Chalkmate beta APK (`S9-07`, `RB1`, `S1`).
This build contains **zero network permissions, zero accounts, zero analytics/crash SDKs, and zero
Play Store uploads**.

## 1. Automated release & least-privilege verification

Run from the repository root before every beta cut:

```bash
./gradlew :app:assembleRelease \
  :app:checkReleaseNoInternetPermission \
  :app:checkReleaseNoBenchmarkSeedProvider \
  :architecture-tests:test --no-daemon
```

Verified on `S9-07` (2026-12-24, `app/build.gradle.kts` `versionName = "0.1.0"`, `versionCode = 1`):

- [x] `minifyReleaseWithR8` and `convertShrunkResourcesToBinaryRelease` succeeded with zero extra
      rules required in [`app/proguard-rules.pro`](../../app/proguard-rules.pro).
- [x] Release artifact produced: `app/build/outputs/apk/release/app-release-unsigned.apk` (`7.8 MB`).
- [x] `app/build/reports/manifest/release-no-internet.txt`: only
      `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (`status: OK`).
      `INTERNET`, `READ_EXTERNAL_STORAGE`, and `READ_MEDIA_IMAGES` are absent.
- [x] `app/build/reports/manifest/release-no-benchmark-seed.txt`: `offenders: none` (`status: OK`).
- [x] [`app/src/main/res/xml/file_paths.xml`](../../app/src/main/res/xml/file_paths.xml) restricts
      `FileProvider` strictly to `<cache-path name="exports" path="exports/" />`.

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

## 4. Privacy & DPDP verification (zero accounts)

- [ ] No sign-in screen, student roster, telemetry opt-in, or outbound HTTP call exists.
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

- [ ] Sprint 8 manual TalkBack walkthrough: [`docs/tasks/sprint-8/S8-12-results.md`](../tasks/sprint-8/S8-12-results.md) (`PENDING MANUAL`)
- [ ] Sprint 9 manual TalkBack walkthrough: [`docs/tasks/sprint-9/S9-10-results.md`](../tasks/sprint-9/S9-10-results.md) (`PENDING MANUAL`)
- [ ] Active-stylus tablet check (`D1`), optional projector check (`C2`), and reference device selection: GitHub issue `#63`
