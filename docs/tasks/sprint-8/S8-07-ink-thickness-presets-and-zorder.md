# S8-07: ink: wire width presets into brush creation and verify z-order redraw

## Goal
Add optional `penWidth` and `highlighterWidth` parameters (defaulted to existing sizes) on `InkDrawingSurface`, and verify `reorder_elements` redraw order across Board, Present, PDF, and PNG.

## Assigned role
A2 Canvas and ink

## Paths
- `core/ink/`

## Acceptance criteria
- [ ] Defaulted parameters keep callers compiling cleanly before `S8-10`
- [ ] Wet and dry strokes respect configured width without altering existing strokes
- [ ] `:core:ink:check :architecture-tests:test` pass
