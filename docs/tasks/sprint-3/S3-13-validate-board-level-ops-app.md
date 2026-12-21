# S3-13: contracts: validate board-level ops the app writes

## Goal
Every op the app writes in Sprint 3 matches canvas-ops 1.2.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [BH2](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH4](../../specs/boards-and-fast-open.md#boards-on-the-home-screen)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-08](S3-08-use-cases-create-rename-delete.md)

## Paths
- `contracts/src/test/`

## In scope / out of scope
- In: Extend `AppCanvasOpsContractTest` with new board (create_page + set_board_title) and rename
- Out: Schema changes

## Contracts touched
canvas-ops 1.2 (tests only)

## Acceptance criteria
- [ ] Every emitted op validates and round-trips; titles are written as 1.2 and page ops never say 1.2

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
