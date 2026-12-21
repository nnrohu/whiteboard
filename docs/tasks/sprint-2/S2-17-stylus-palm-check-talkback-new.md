# S2-17: manual: stylus palm check and TalkBack for the new controls

## Goal
A teacher with a real stylus can rest their palm and write.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [SO7](../../specs/board-essentials-v2.md#stylus-only), [X3](../../specs/board-essentials-v2.md#accessibility)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-15](S2-15-end-to-end-group-undo.md)

## Paths
- `docs/tasks/sprint-2/` (results, A10 approves)

## In scope / out of scope
- In: Issue #63: on a borrowed stylus tablet, palm resting first then writing draws only the stylus line; the D1 wet-to-dry check from sprint 1
- In: TalkBack: delete page and stylus only are announced with their state; the announcements don't steal focus
- Out: Projector check (optional, as in sprint 1)

## Contracts touched
None

## Acceptance criteria
- [x] TalkBack / accessibility tree check recorded with device model and Android version
- [ ] Physical active-stylus palm check (`#63`) on a borrowed stylus tablet
- [x] Does not block closing sprint 2 (open question 1); the stylus check runs when the borrowed tablet is available

## Results
- **Device:** `SM-M526B` (Android 13 / API 33, capacitive touch only).
- **TalkBack / accessibility tree check (automated `uiautomator dump` + Robolectric/E2E checks on `main`):**
  - `Delete page 1` button present (`content-desc="Delete page 1"`, disabled when `pageCount == 1`; enabled when `pageCount > 1` and verified clickable in `S2-15` E2E on `SM-M526B`).
  - `Stylus only` switch present directly after `Eraser` and before `Colour: Black` (`bounds=[478,2214][604,2271]` on `1080×2271`, 48 dp target; `Role.Switch` verified in `BoardScreenUiTest` and toggled ON/OFF across `force-stop` and rotation in `S2-15` E2E on `SM-M526B`).
  - Polite announcements (`"Page %1$d deleted. Undo to bring it back."` and `"Stylus only is on"`) use `LiveRegionMode.Polite` without stealing focus (no deprecated `announceForAccessibility`), verified in `BoardScreenUiTest` and hint visibility verified in `S2-15` E2E on `SM-M526B`.
- **Physical active-stylus palm check (`#63`):** Deferred until a borrowed stylus tablet is available (does not block closing Sprint 2, per Open Question 1).
- **Related `S2-16` benchmark note:** Cold-open 1,000-stroke benchmark results on `SM-M526B` improved from `3,015.3 ms` (`S2-05`) to `2,236.5 ms` median TTFD (`-778.8 ms` / `-25.8%`, PR #81), still missing `< 1,000 ms` by `1,236.5 ms`. Follow-up issues filed: `#83` (`A1` tokens/icons), `#84` (`A9` `BenchmarkSeedProvider` permission), `#85` (`A7` `StartupBenchmark` `Fully drawn` wait + `iter006`).

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
