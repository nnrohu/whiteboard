# S8-08: board: duplicate/clear page, thickness picker, bring-to-front / send-to-back

## Goal
Add `Duplicate page` and `Clear page` (with confirm dialog) inside `"Pages"` sheet, thickness preset chips inside the palette popup, and `Bring to front` / `Send to back` buttons inside `LassoSelectionBar`.

## Assigned role
A2 Canvas and ink

## Paths
- `feature/board/`

## Acceptance criteria
- [ ] Defaulted `BoardPageSlotState` fields keep `app` compiling prior to `S8-10`
- [ ] All controls `>= 48 x 48 dp`, light/dark Roborazzi goldens + Compose a11y checks pass
- [ ] `:feature:board:check :feature:board:verifyRoborazziDebug :architecture-tests:test` pass
