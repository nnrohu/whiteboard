# S15-04: `core:ink` + `app`: implement & bind `PageThumbnailProvider`

## Goal
Implement `PageThumbnailProvider` reusing `DryPageDiskCache` (`cacheDir/dry_pages/<hash>/`, zero op-log decode, returning `null` on miss/error and rethrowing `CancellationException`) and bind it in `AppModule`.

## Assigned role
A2 Canvas & ink / A6 Data & sync

## Paths
- `core/ink/`, `app/`

## Acceptance criteria
- [ ] Reuses existing dry-page cache directory layout and never exposes raw board/page IDs
- [ ] Unit/instrumented tests cover hit, miss, and clean fallback; READMEs updated
