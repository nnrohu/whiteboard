# S2-17: manual: stylus palm check and TalkBack for the new controls

## Goal
A teacher with a real stylus can rest their palm and write.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [SO7](../../specs/board-essentials-v2.md#stylus-only), [X3](../../specs/board-essentials-v2.md#accessibility)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-15](S2-15-end-to-end-group-undo.md)

## Paths
- `docs/tasks/sprint-2/` (results, A10 approves)

## In scope / out of scope
- In: Issue #63: on a borrowed stylus tablet, palm resting first then writing draws only the stylus line; the D1 wet-to-dry check from sprint 1
- In: TalkBack: delete page and stylus only are announced with their state; the announcements don't steal focus
- Out: Projector check (optional, as in sprint 1)

## Contracts touched
None

## Acceptance criteria
- [ ] Results recorded with device model and Android version
- [ ] Does not block closing sprint 2 (open question 1); the stylus check runs when the borrowed tablet is available

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
