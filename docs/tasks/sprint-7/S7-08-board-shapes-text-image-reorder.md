# S7-08: board: shape picker, text/alt dialogs, resize handles and reorder buttons

## Goal
Add Shapes tool picker, Text creation/edit dialog, Image insert trigger + required `alt` dialog, multi-element resize/edit hooks and page reorder Up/Down controls.

## Assigned role
A2 Canvas and ink

## Paths
- `feature/board/src/main/`, `feature/board/src/test/`, `feature/board/README.md`

## Acceptance criteria
- [ ] Defaulted callbacks on `BoardRoute`/`BoardScreen`/`BoardPageSlotState` so `app` compiles before `S7-09`
- [ ] All controls >= `48 x 48 dp`, zero hard-coded colours/sizes/strings, TalkBack labels (`"Move page 2 up"`, `"Resize selection bottom-right"`)
- [ ] Light/dark Roborazzi screenshots and Compose a11y checks pass; `:feature:board:check :feature:board:verifyRoborazziDebug` pass
