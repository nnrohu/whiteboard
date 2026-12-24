# S10-05: present: ephemeral `Stopwatch` / countdown HUD timer

## Goal
Add an ephemeral lesson timer (`Stopwatch`, `5m`, `10m`, `15m`, `30m`, Start/Pause/Reset/Hide, `"Time's up"` announcement) to `feature:present` with zero `OpLogWriter` or wake-lock permission usage.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/present/`

## Acceptance criteria
- [ ] All new controls `>= 48 x 48 dp`; zero `OpLogWriter` dependency
- [ ] Unit tests cover tick math, pause/resume, reset, mode switching, and expiry
- [ ] Light/dark Roborazzi screenshots + Compose a11y checks pass
- [ ] `:feature:present:check :feature:present:verifyRoborazziDebug :architecture-tests:test :app:lintDebug` pass
