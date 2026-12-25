# S13-05: data: persist Home tags inside `.chalkmate` ZIP backups (`v1`/`v2` manifest)

## Goal
Replace the regex `manifest.json` validator in `BoardBackupHelpers.kt` with strict `kotlinx.serialization` `BackupManifest(format, version, tags = emptyList())` (`ignoreUnknownKeys = false`): export `version = 1` when untagged, `version = 2` with normalized tags when tagged, accept both `v1` and `v2` on import, validate tags via `BoardTags`, and persist imported tags onto the remapped `BoardId`.

## Assigned role
A6 Data & sync / A9 Security reviewer

## Paths
- `core/data/`

## Acceptance criteria
- [ ] Legacy `v1` archives import cleanly with empty tags; untagged exports remain `v1`
- [ ] Tagged exports round-trip tags faithfully to the newly remapped `BoardId`
- [ ] Malformed JSON, unknown keys, `> 5` tags, or `> 24` char tags are rejected cleanly
- [ ] Unit + instrumented tests and `./gradlew :core:data:check :architecture-tests:test` pass
