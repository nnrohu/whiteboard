# S12-10: release: bump to `v0.4.0` (`versionCode = 3`) and publish signed release

## Goal
Bump `app/build.gradle.kts` to `versionName = "0.4.0"` and `versionCode = 3` (shipping both Sprint 11 and Sprint 12), tag `v0.4.0` to run `.github/workflows/release.yml`, and verify the signed APK, AAB, and `SHA256SUMS-v0.4.0.txt` release assets (highlighting the new `INTERNET` / `ACCESS_NETWORK_STATE` permissions and ML Kit metrics disclosure in release notes).

## Assigned role
A8 DevOps & release

## Paths
- `app/build.gradle.kts`

## Acceptance criteria
- [ ] PR merged with CI green; `v0.4.0` GitHub Release live as `Latest`
- [ ] Release notes disclose optional `~20 MB` model download, `INTERNET` / `ACCESS_NETWORK_STATE`, and ML Kit SDK diagnostic metrics
