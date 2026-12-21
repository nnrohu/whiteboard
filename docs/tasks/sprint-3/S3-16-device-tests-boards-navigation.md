# S3-16: tests: device tests for boards and navigation

## Goal
Board management and navigation survive kills, rotation and every layout on a device.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [N1](../../specs/boards-and-fast-open.md#navigation), [N2](../../specs/boards-and-fast-open.md#navigation), [N3](../../specs/boards-and-fast-open.md#navigation), [N4](../../specs/boards-and-fast-open.md#navigation), [BH7](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [SV3](../../specs/boards-and-fast-open.md#saving-and-offline)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-12](S3-12-routes-between-home-board.md)

## Paths
- `e2e/`, `app/src/androidTest/`

## In scope / out of scope
- In: New board, draw, back to home: board on top with the right page count and 'Edited'
- In: Rename, kill right after Save, reopen: new title kept
- In: Delete, kill, reopen: board gone and not reopened at start
- In: Start rules: first start opens a new board; left on home opens home; left on a board reopens it on its page
- In: Home scroll position kept after opening a board and coming back; rotation on both screens
- Out: Performance (S3-15)

## Contracts touched
None

## Acceptance criteria
- [ ] Pass on Pixel_Tablet (API 36), Api24_Tablet (API 24) and a phone emulator; results in the PR

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
