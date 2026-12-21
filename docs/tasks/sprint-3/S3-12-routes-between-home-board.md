# S3-12: app: routes between home and board

## Goal
The app starts in the right place and moves between home and boards like any Android app.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [N1](../../specs/boards-and-fast-open.md#navigation), [N2](../../specs/boards-and-fast-open.md#navigation), [N3](../../specs/boards-and-fast-open.md#navigation), [N4](../../specs/boards-and-fast-open.md#navigation), [N5](../../specs/boards-and-fast-open.md#navigation), [BH3](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [SV1](../../specs/boards-and-fast-open.md#saving-and-offline)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-03](S3-03-navigation-3-baseline-profile-plugin.md), [S3-10](S3-10-saved-image-first-all-boards.md), [S3-11](S3-11-boards-list-new-board-rename.md)

## Paths
- `app/`

## In scope / out of scope
- In: Navigation 3 back stack with home and board routes; `feature:home` and `feature:board` stay independent
- In: Start destination from the S3-08 use case; save whether the app was left on home or on a board
- In: System back: board to home, home leaves the app; home scroll position kept
- In: Back stack and screen survive rotation, resize, theme change and process death
- In: `BoardTitleFormatter` implementation (device locale and time zone)
- Out: Feature code

## Contracts touched
None

## Acceptance criteria
- [ ] `checkModuleDependencies` and architecture tests pass; no `INTERNET` permission
- [ ] Instrumented test: process death on each screen restores it

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
