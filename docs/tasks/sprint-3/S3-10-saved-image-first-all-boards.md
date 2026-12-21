# S3-10: board: saved image first, All boards and per-board page

## Goal
The board opens on the right page, looks ready at once, and leads back to all boards.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [UP1](../../specs/boards-and-fast-open.md#board-screen-featureboard), [F5](../../specs/boards-and-fast-open.md#opening-fast), [F8](../../specs/boards-and-fast-open.md#opening-fast), [BH3](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [N2](../../specs/boards-and-fast-open.md#navigation), [X2](../../specs/boards-and-fast-open.md#accessibility)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-07](S3-07-summaries-board-delete-per-board.md), [S3-08](S3-08-use-cases-create-rename-delete.md), [S3-09](S3-09-show-saved-page-image-before.md)

## Paths
- `feature/board/`

## In scope / out of scope
- In: Ask the page revision reader first and show the saved image through the ink surface before the log is decoded
- In: Until the log has loaded: page input does nothing; undo, redo and page changes are disabled
- In: Open on the last page shown on that board and save it per board
- In: 'All boards' button: start of the page bar on compact, top of the rail on wider; a navigation event, not a feature import
- In: Show a title only where the spec says (nowhere on this screen this sprint)
- Out: Routes (S3-12)
- Out: The home screen (S3-11)

## Contracts touched
None

## Acceptance criteria
- [ ] ViewModel tests: loading state blocks input; per-board page restored; rename elsewhere doesn't change undo
- [ ] Screenshot tests updated for the 'All boards' button in all three layouts, light and dark

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
