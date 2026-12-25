# S15-02: `core:domain` + `core:testing`: `PageThumbnailProvider` port & fake

## Goal
Add read-only cache-only `PageThumbnailProvider` (`suspend fun getThumbnailPng(boardId: BoardId, pageId: PageId): ByteArray?`) in `core:domain` and `FakePageThumbnailProvider` in `core:testing`.

## Assigned role
A0 Architect

## Paths
- `core/domain/`, `core/testing/`

## Acceptance criteria
- [ ] `PageThumbnailProvider` is pure Kotlin with clear cache-only KDoc
- [ ] Unit test and `FakePageThumbnailProvider` added; both READMEs updated
