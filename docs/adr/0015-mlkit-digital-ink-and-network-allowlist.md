# 0015. ML Kit Digital Ink and release network permission allow-list

- Status: Accepted
- Date: 2026-12-24
- Deciders: Product owner, A0 Architect, A9 Security and privacy reviewer

## Context

Through Sprint 11 (`v0.2.0` / `main` `c08b598`), Chalkmate shipped 100% offline with zero `INTERNET` or storage
permissions, enforced by `build-logic/.../NoInternetPermissionCheck.kt` (`checkReleaseNoInternetPermission`) and
`AppManifestSecurityTest`.

For Sprint 12 (`v0.4.0`), the product owner selected on-device English (`en`) and Hindi (`hi`) handwriting-to-text
recognition using Google ML Kit Digital Ink (`com.google.mlkit:digital-ink-recognition:19.0.0`). While inference runs
100% on-device and handwriting strokes never leave the device, ML Kit dynamically downloads `~20 MB` language model
packs over HTTPS and sends SDK diagnostic/performance metrics to Google.

Additionally, `com.google.mlkit:digital-ink-recognition:19.0.0` is governed by Google APIs / ML Kit Terms of Service
(not Apache-2.0/MIT/BSD) and was last released on August 29, 2025 (`> 6 months` ago as of 2026-12-24).

## Decision

1. **Allow `INTERNET` and `ACCESS_NETWORK_STATE` strictly via an explicit release allow-list.**
   Replace `checkReleaseNoInternetPermission` in `build-logic/` with `checkReleaseAllowedPermissions`, failing the
   build if the release merged manifest contains any `<uses-permission>` outside:
   - `android.permission.INTERNET`
   - `android.permission.ACCESS_NETWORK_STATE`
   - `${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`
   All storage, camera, microphone, and location permissions remain banned. Update `AppManifestSecurityTest` to enforce
   the same allow-list and keep `file_paths.xml` scoped strictly to `<cache-path name="exports" path="exports/" />`.
2. **Isolate permissions and SDK imports in `core:recognition`.**
   Declare `INTERNET` and `ACCESS_NETWORK_STATE` in `core/recognition/src/main/AndroidManifest.xml` (not `app/`).
   Only `core:recognition` may import `com.google.mlkit.vision.digitalink.*` (`ARCH-003`).
3. **Explicit user-initiated model downloads + telemetry disclosure.**
   Never auto-download language packs at startup or on selection. Users explicitly tap `Download (~20 MB)` or `Delete`
   in Settings, alongside a visible notice explaining on-device processing and Google ML Kit diagnostic metrics.
   Update the Google Play Data safety draft before publishing `v0.4.0`.
4. **Accept ML Kit Terms & maintenance waiver for `19.0.0` only.**
   Revisit if a newer ML Kit release ships or if Play/DPDP policy changes.

## Options considered

- **Option A — Stay zero-`INTERNET` (reject ML Kit Digital Ink):** keeps the strictest offline guarantee, but blocks
  Devanagari/English handwriting-to-text because Android has no built-in offline digital-ink API and bundling `~40 MB`
  of third-party models into the base APK exceeds budget.
- **Option B — Cloud OCR / LLM backend:** violates zero-account MVP scope, requires hosting/API keys/cost cap, and
  uploads teacher handwriting off-device.
- **Option C — ML Kit Digital Ink with strict permission allow-list & explicit downloads (chosen):** keeps strokes
  on-device, keeps base APK small, supports `en` and `hi` (`16 KB` page sizes), and preserves hard CI enforcement
  against broad permissions.

## Consequences

- Chalkmate can no longer claim "zero `INTERNET` permission" starting in `v0.4.0`; release notes and Play Data safety
  must accurately state "on-device handwriting recognition; network used only when downloading optional language packs
  plus ML Kit diagnostic metrics".
- Core board creation, drawing, editing, Present, PDF/PNG share, and `.chalkmate` backup remain 100% functional offline.
