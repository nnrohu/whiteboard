# S9-05: home: board thumbnails, Templates sheet, and Duplicate board action

## Goal
Add cached 16:9 board thumbnail previews (with paper placeholder fallback), a `Templates` modal sheet/picker, and a `Duplicate` overflow + custom TalkBack action in `feature:home`.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/home/`

## Acceptance criteria
- [ ] All new controls `>= 48 x 48 dp` (verified on 360 dp compact phone and tablet)
- [ ] Thumbnails load asynchronously off main thread with zero op-log reads
- [ ] Light/dark Roborazzi goldens + Compose a11y checks pass
- [ ] `:feature:home:check :feature:home:verifyRoborazziDebug :architecture-tests:test` pass
