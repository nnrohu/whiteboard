# 0016. Allow ML Kit WorkManager transitive permissions in release allow-list

- Status: Accepted
- Date: 2026-12-24
- Deciders: Product owner, A0 Architect, A9 Security and privacy reviewer
- Amends: [0015. ML Kit Digital Ink and release network permission allow-list](0015-mlkit-digital-ink-and-network-allowlist.md)

## Context

When integrating `com.google.mlkit:digital-ink-recognition:19.0.0` in `S12-05`, `:app:checkReleaseAllowedPermissions`
detected three additional normal install-time permissions merged from ML Kit's transitive dependency
`androidx.work:work-runtime:2.7.0`:

- `android.permission.WAKE_LOCK`
- `android.permission.RECEIVE_BOOT_COMPLETED`
- `android.permission.FOREGROUND_SERVICE`

## Decision

Expand the release merged-manifest allow-list in `AllowedPermissionsCheck.kt` and `AppManifestSecurityTest.kt` to
include these three normal install-time permissions alongside `INTERNET`, `ACCESS_NETWORK_STATE`, and
`${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.

Storage (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`), `CAMERA`, `RECORD_AUDIO`, and location permissions remain
strictly disallowed.

## Options considered

- **Strip with `tools:node="remove"`:** rejected due to risk of breaking WorkManager `2.7.0`'s internal model-download
  scheduling.
- **Rollback ML Kit Digital Ink `19.0.0`:** rejected because the product owner selected EN/HI handwriting recognition
  for `v0.4.0`.

## Consequences

- `app/build/reports/manifest/release-allowed-permissions.txt` permits exactly those 6 install-time permissions.
- Release notes and Play Data safety draft in `S12-08`/`S12-10` document ML Kit's network and WorkManager dependency.
