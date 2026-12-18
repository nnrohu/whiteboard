# S1-16: domain: use cases for drawing, erasing, pages, undo and redo

## Goal
The UI changes a board only through use cases that write valid ops.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [D4](../../specs/board-core.md#drawing), [E1](../../specs/board-core.md#erasing), [T1](../../specs/board-core.md#teacher-id), [U2](../../specs/board-core.md#undo-and-redo), [U8](../../specs/board-core.md#undo-and-redo), [P1](../../specs/board-core.md#pages), [P2](../../specs/board-core.md#pages)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-07](S1-07-domain-interfaces.md), [S1-08](S1-08-testing-fakes.md), [S1-10](S1-10-undo-redo-history.md)

## Paths
- `core/domain/`

## In scope / out of scope
- In: Open or create the board: a new board gets one plain page authored system/template
- In: Add stroke(s), erase strokes (one remove_element per stroke), add page after the current one
- In: Undo and redo through the S1-10 history, with the teacher author
- In: No use case removes a page except as an undo
- Out: Which page is shown (S1-17)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Unit tests with core:testing fakes for every use case
- [ ] An N-part stroke writes N add_element ops of kind stroke on the given pageId
- [ ] Erasing three strokes writes three ops
- [ ] Stroke, erase, add-page, undo and redo ops all carry author.userId = the teacher id from the (fake) teacher id interface

## Definition of done
CI green, reviewed by A2, A6, A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
