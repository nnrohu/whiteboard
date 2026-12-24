# S11-06: present: `"Tools"` HUD panel (`Spotlight`, `Curtain`, `Quick markup`, `Clear markup`)

## Goal
Add ephemeral `PresentFocusToolsState` inside `PresentViewModel` (zero `OpLogWriter`) and a compact `"Tools"` button + `FlowRow` panel in `PresentHud`, wired through `app`'s `PresentInkSurface` slot.

## Assigned role
A5 Feature builder / A1 Design system / A0 Architect

## Paths
- `feature/present/`, `app/`

## Acceptance criteria
- [ ] Zero clipping on `360 dp` phones; all controls `>= 48 x 48 dp`
- [ ] Unit, Compose a11y, and light/dark Roborazzi tests pass
- [ ] `:feature:present:check :feature:present:verifyRoborazziDebug :app:check :architecture-tests:test` pass
