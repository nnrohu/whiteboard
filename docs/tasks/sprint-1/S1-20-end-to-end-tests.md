# S1-20: tests: kill-the-app and configuration tests

## Goal
Automated proof that teachers never lose a finished stroke and the board comes back as they left it.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [S1](../../specs/board-core.md#saving-and-offline), [S2](../../specs/board-core.md#saving-and-offline), [S3](../../specs/board-core.md#saving-and-offline), [U5](../../specs/board-core.md#undo-and-redo)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-04](S1-04-test-modules.md), [S1-19](S1-19-app-wiring.md)

## Paths
- `e2e/ (kill-the-app tests)`
- `app/src/androidTest/ (configuration tests)`

## In scope / out of scope
- In: UI Automator tests in `:e2e`: force-stop the app with a shell command, relaunch, and check through the accessibility tree: committed strokes ('k items'), page, tool and each tool's colour are back (S1-13 tests that the teacher id stays the same)
- In: Undo/redo restart test: draw A, draw B, undo, undo, redo, kill, reopen: B redoable, A undoable
- In: Rotation, resize and theme switch keep board, page, tool, each tool's colour and undo history
- Out: CI emulator jobs (A8, see README)
- Out: The INTERNET check (S1-19)
- Out: The drawing tests at API 24 (S1-15)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] All tests pass on a current API emulator and on API 24
- [ ] Results recorded in the PR

## Definition of done
CI green, reviewed by A0, A6, docs updated by A10. Under ~400 changed lines; split the PR if larger.
