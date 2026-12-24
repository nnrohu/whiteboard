# S12-01: Permission allow-list, ADR 0015 acceptance, and docs

## Goal
Replace `checkReleaseNoInternetPermission` with `checkReleaseAllowedPermissions` (`INTERNET`, `ACCESS_NETWORK_STATE`, and `${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` only), update `AppManifestSecurityTest`, mark ADR 0015 `Accepted`, and index it in `docs/adr/README.md` + `docs/architecture.md`.

## Assigned role
A0 Architect / A9 Security reviewer

## Paths
- `build-logic/`, `app/src/androidTest/kotlin/com/chalkmate/app/AppManifestSecurityTest.kt`, `docs/adr/`, `docs/architecture.md`

## Acceptance criteria
- [ ] Release check rejects any permission outside the 3 allow-listed entries (still fails on storage/camera/mic/location)
- [ ] `file_paths.xml` remains scoped strictly to `<cache-path name="exports" path="exports/" />`
- [ ] `./gradlew :app:checkReleaseAllowedPermissions :architecture-tests:test` pass
