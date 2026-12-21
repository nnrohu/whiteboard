# S3-09: ink: show the saved page image before the log is decoded

## Goal
A board's page appears as soon as its saved image is loaded.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [F5](../../specs/boards-and-fast-open.md#opening-fast), [F6](../../specs/boards-and-fast-open.md#opening-fast), [F7](../../specs/boards-and-fast-open.md#opening-fast)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-04](S3-04-interfaces-boards-summaries-page-revisions.md)

## Paths
- `core/ink/`

## In scope / out of scope
- In: Store with each saved page image the inputs it was drawn from: board and page id, page revision, theme, page size on screen and colour-token version
- In: A lookup by those inputs that reads no strokes, and a surface mode that draws the image until strokes arrive, then switches without a visible change
- In: The `onDryPageDrawn` signal fires when the image is on screen
- In: Remove the old content fingerprint only if the new key makes it redundant
- Out: Deciding when strokes are loaded (S3-10)

## Contracts touched
None

## Acceptance criteria
- [ ] For every fixture board, both themes and two sizes, the image path and the strokes path give identical pixels
- [ ] Any op on the page, a theme change, a size change or a token-version change misses the image
- [ ] Deleting `dry_pages/` only makes the next open draw from strokes
- [ ] Existing ink device tests pass on API 24 and API 36

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
