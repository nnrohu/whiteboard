# S3-08: domain: use cases to create, rename, delete and list boards

## Goal
Every home-screen action is one tested use case that writes through the op log.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [BH1](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH2](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH4](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH5](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [N1](../../specs/boards-and-fast-open.md#navigation)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-02](S3-02-read-write-canvas-ops-12.md), [S3-05](S3-05-fakes-fixtures-many-boards.md)

## Paths
- `core/domain/`

## In scope / out of scope
- In: `CreateBoardUseCase`: `create_page` (system, template) and `set_board_title` (system, the formatted creation time) in one `appendAll`
- In: `RenameBoardUseCase`: trims, validates 1-80 code points, writes one teacher `set_board_title`; no write when unchanged
- In: `DeleteBoardUseCase` and `ObserveBoardSummariesUseCase`
- In: A start-destination use case for N1: the board left open, else home; on first start, create and open a board
- In: `OpenOrCreateBoardUseCase` no longer picks 'the first board' silently
- Out: Screens (S3-10, S3-11)

## Contracts touched
canvas-ops 1.2 (writer)

## Acceptance criteria
- [ ] Unit tests with fakes for every use case, including rename with surrounding spaces, an 81-character title, and an unchanged title
- [ ] New board writes exactly two ops in one call, and neither is on the undo stack

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
