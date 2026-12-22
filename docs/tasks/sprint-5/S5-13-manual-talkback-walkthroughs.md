# S5-13: manual: `S4-18` carry-over (`C1`, `X6`) and Sprint 5 TalkBack walkthroughs

## Goal
Complete the deferred Sprint 4 TalkBack walkthroughs (`C1`, `X6`) alongside the new Sprint 5 flows on a physical device.

## Assigned role
A7 QA (manual, with human tester)

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [C2](../../specs/classroom-essentials.md#sprint-4-carry-overs-and-icon-cleanup)
- Carry-over checklist: [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md)

## Depends on
[S5-10](S5-10-app-wire-routes-theme-and-fileprovider.md)

## Paths
- `docs/tasks/sprint-4/S4-18-results.md`
- `docs/tasks/sprint-5/S5-13-results.md`

## In scope / out of scope
- In: record device model, Android version and date for all checks with TalkBack enabled
- In: `C1` (Home, open board, `"All boards"`, custom Rename/Delete actions) and `X6` (zoom in/out, fit page announcements, Move page buttons, page-area scroll actions)
- In: Sprint 5 flows: `"Page background"` picker announcements and selected state, `"Page n of m"` page-jump sheet navigation, Settings radio/switch announcements (Theme, default background, stylus-only) and `"Export & share PDF"` progress/completion announcement
- Out: fabricating automated proxy results in place of a human TalkBack session; `#63` active-stylus hardware check (tracked separately)

## Contracts touched
None

## Acceptance criteria
- [ ] All checklist items recorded as pass or filed as linked accessibility bugs
- [ ] Device model, Android version and date filled in both result files

## Definition of done
Results merged and reviewed by A1 and A10.
