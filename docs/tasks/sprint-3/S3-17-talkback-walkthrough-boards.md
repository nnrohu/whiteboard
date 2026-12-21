# S3-17: manual: TalkBack walkthrough of boards

## Goal
A TalkBack user can manage boards without sight.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [X5](../../specs/boards-and-fast-open.md#accessibility)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-16](S3-16-device-tests-boards-navigation.md)

## Paths
- `docs/tasks/sprint-3/` (results, A10 approves)

## In scope / out of scope
- In: TalkBack: home, open a board, 'All boards', rename via custom action, delete via custom action; dialogs announce their title and return focus
- Out: Stylus checks (#63 continues on its own)

## Contracts touched
None

## Acceptance criteria
- [ ] Results recorded with device model and Android version

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
