# S16-04: `app/`: `AppPreviewCacheManager` & backup-rules hardening

## Goal
Implement and bind `AppPreviewCacheManager` (measuring and deleting only `cacheDir/dry_pages/` + clearing thumbnail LRUs), set `android:allowBackup="false"`, and replace template `TODO`s in `data_extraction_rules.xml` and `backup_rules.xml` with explicit exclude rules.

## Assigned role
A6 Data & sync / A9 Security reviewer

## Paths
- `app/`

## Acceptance criteria
- [ ] `AppPreviewCacheManager` never touches Room or `filesDir/`; instrumented tests cover size/clear/LRU clear
- [ ] `allowBackup="false"` + clean backup XML rules pass `lintDebug`, `checkReleaseAllowedPermissions`, and `AppManifestSecurityTest`
