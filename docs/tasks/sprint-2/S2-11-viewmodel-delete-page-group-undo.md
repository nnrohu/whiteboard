# S2-11: board: ViewModel for delete page, group undo and stylus only

## Goal
The board screen state supports every sprint 2 behaviour.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [G9](../../specs/board-essentials-v2.md#gesture-level-undo), [DP2](../../specs/board-essentials-v2.md#deleting-pages), [DP4](../../specs/board-essentials-v2.md#deleting-pages), [DP5](../../specs/board-essentials-v2.md#deleting-pages), [DP7](../../specs/board-essentials-v2.md#deleting-pages), [SO1](../../specs/board-essentials-v2.md#stylus-only), [SO4](../../specs/board-essentials-v2.md#stylus-only), [Q5](../../specs/board-essentials-v2.md#open-questions)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-09](S2-09-stylus-only-setting-settings-read.md), [S2-10](S2-10-use-cases-write-groups-delete.md)

## Paths
- `feature/board/`

## In scope / out of scope
- In: Delete page command; page shown after delete, undo and redo of a delete
- In: Undo and redo disabled while a group is being written
- In: `stylusOnly` in the UI state and a toggle command saved through the session settings
- In: The 'Stylus only is on' hint, at most once per board open
- In: An error state for a board that can't be decoded
- Out: Composables (S2-12)

## Contracts touched
None

## Acceptance criteria
- [ ] ViewModel tests with fakes for each item, including process recreation for `stylusOnly`
- [ ] Delete-page tests: last page disabled; shows previous page; undo shows the restored page

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
