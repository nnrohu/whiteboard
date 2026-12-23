# S7-12: Manual TalkBack walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester with TalkBack enabled on a physical device).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **Date:** _(fill in)_

## Sprint 4, 5 & 6 carry-overs (`S4-18`, `S5-13`, `S6-13`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) (`C1` boards & navigation, `X6` zoom & pan)
- [docs/tasks/sprint-5/S5-13-results.md](../sprint-5/S5-13-results.md) (page backgrounds, page jump, Settings, Notes PDF share)
- [docs/tasks/sprint-6/S6-13-results.md](../sprint-6/S6-13-results.md) (Present mode, lasso editing, editable page titles, single-page PNG share; note selection bar now announces `"1 item selected"` / `"k items selected"` for mixed elements)

## Shapes tool (`EL1`, `X1`)

- [ ] `"Shapes"` button announces selected state and active shape (`"Line"`, `"Arrow"`, `"Rectangle"`, `"Ellipse"`, `"Triangle"`) with >= 48 dp target
- [ ] Shape picker menu rows and `"Filled"` checkbox toggle announce role, label, and checked/selected state clearly
- [ ] Drawing a shape updates the page item count announcement and supports `"Undo"` / `"Redo"`

## Text tool & dialog (`EL2`, `X1`)

- [ ] `"Text"` button announces selected state inside the toolbar radio group
- [ ] `"Add text"` / `"Edit text"` dialog announces field label, character counter (`n / 5000`), `"Font"` (`"Hand"` / `"Print"`), `"Size"` (`"Text size 24"` / `36` / `48` / `64`), `"Colour"` swatches, and `"Cancel"` / `"Save"`
- [ ] Devanagari/Hindi text renders without vertical clipping on Board, Present, PDF, and PNG
- [ ] Selecting a single text element shows `"Edit selection"` in the selection bar and re-opens `"Edit text"`

## Local image import & required `alt` dialog (`EL3`, `S1`, `X1`)

- [ ] `"Insert image"` opens Android's Photo Picker with zero storage permission prompts
- [ ] `"Describe image"` dialog announces `"Required for screen readers."`, keeps `"Save"` disabled while blank, and enforces `1..1000` characters
- [ ] Selecting a single image shows `"Edit selection"` and opens `"Edit image description"`
- [ ] Missing image assets render the placeholder box cleanly without crashing

## Mixed lasso & corner resize handles (`LS5`, `LS6`, `X1`)

- [ ] Lasso selection across strokes, shapes, text, and images politely announces `"k items selected"`
- [ ] Corner resize handles announce `"Resize selection top-left"`, `"top-right"`, `"bottom-left"`, `"bottom-right"` with >= 48 dp targets
- [ ] Dragging a resize handle preserves image aspect ratio, respects minimum `24 x 24` bounds, and undoes in one step

## Page reordering (`RO1`, `RO2`, `X1`)

- [ ] Inside `"Pages"` sheet, `"Move page n up"` and `"Move page n down"` announce page number and disabled state at top/bottom with >= 48 dp targets
- [ ] Reordering keeps the active page selected, persists across force-stop, and undoes/redoes in one step

## Notes / defects found

_(record observations and linked issues here)_
