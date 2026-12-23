# S8-02: designsystem: power-tools icons and thickness tokens

## Goal
Add shared 24×24 icons (`DuplicatePage`, `ClearPage`, `BringToFront`, `SendToBack`, `Search`, `Sort`, `Import`, `Backup`) and stroke-width preset tokens for Pen (`2.5`, `4.5`, `9.0`) and Highlighter (`16.0`, `28.0`, `44.0`).

## Assigned role
A1 Design system

## Paths
- `core/designsystem/`

## Acceptance criteria
- [ ] Zero duplicate icons; all 24×24 vector icons render cleanly in light/dark tests
- [ ] Thickness tokens match approved spec values
- [ ] `:core:designsystem:check :architecture-tests:test` pass
