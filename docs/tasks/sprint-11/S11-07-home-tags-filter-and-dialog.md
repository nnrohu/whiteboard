# S11-07: home: tag filter strip, `"Manage tags"` dialog, and card tag chips

## Goal
Add tag filter chips (`All` + distinct sorted tags) composing with Home search/sort, `"Manage tags"` overflow + TalkBack custom action opening a compact toggle/add dialog, card tag chips (max 2 + `+n`), and tag copy on board duplicate.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/home/`

## Acceptance criteria
- [ ] All controls `>= 48 x 48 dp`; unit, Compose a11y, and light/dark Roborazzi tests pass
- [ ] `:feature:home:check :feature:home:verifyRoborazziDebug :architecture-tests:test :app:lintDebug` pass
