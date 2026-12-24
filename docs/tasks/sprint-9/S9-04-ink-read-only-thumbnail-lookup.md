# S9-04: ink: read-only `DryPageDiskCache` latest thumbnail lookup

## Goal
Expose a minimal read-only helper in `core:ink`'s `api` package resolving the newest cached dry-page PNG for a `BoardId` inside `cacheDir/dry_pages/<boardHash>/` without decoding op logs or exposing raw board IDs.

## Assigned role
A2 Canvas and ink

## Paths
- `core/ink/`

## Acceptance criteria
- [ ] Reuses `DryPageDiskCache`'s exact board folder hash function (single source of truth)
- [ ] Unit tests cover cache hit, cache miss, newest-mtime selection, and safe handling of corrupt/missing directories
- [ ] `:core:ink:check :architecture-tests:test` pass
