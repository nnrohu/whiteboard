# S9-07: release: R8 minified build verification and teacher-beta checklist

## Goal
Verify `:app:assembleRelease` minification/shrinking cleanly (auditing `proguard-rules.pro` only if R8 requires a rule), confirm release manifest checks pass, and write `docs/release/teacher-beta-checklist.md`.

## Assigned role
A8 DevOps / A9 Security

## Paths
- `app/proguard-rules.pro` (only if needed), `docs/release/teacher-beta-checklist.md`

## Acceptance criteria
- [ ] `:app:assembleRelease :app:checkReleaseNoInternetPermission :app:checkReleaseNoBenchmarkSeedProvider` pass
- [ ] Beta checklist documents offline sideload, signing guide (zero secrets), DPDP/no-account verification, and `.chalkmate` backup/restore QA
