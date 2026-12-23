# S6-13: manual: `S4-18` / `S5-13` carry-over and Sprint 6 TalkBack walkthroughs

## Goal
Carry over the pending manual TalkBack walkthroughs (`C1`, `X6`, Sprint 5 flows) and extend the checklist with Sprint 6 flows (Present mode, Lasso, Page title, PNG share) on a physical device.

## Assigned role
A7 QA (manual, with human tester)

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [V3](../../specs/present-and-canvas-editing.md#verification--carry-overs-v1v3)
- Carry-over checklists: [S4-18-results.md](../sprint-4/S4-18-results.md), [S5-13-results.md](../sprint-5/S5-13-results.md)

## Depends on
[S6-10](S6-10-app-wire-present-and-png-exporter.md)

## Paths
- `docs/tasks/sprint-4/S4-18-results.md`
- `docs/tasks/sprint-5/S5-13-results.md`
- `docs/tasks/sprint-6/S6-13-results.md`

## In scope / out of scope
- In: keep `S4-18` and `S5-13` checklists linked; add Sprint 6 manual TalkBack checklist template (`Present` HUD/laser/page-list focus, `Lasso` selection count/actions, `Edit title` dialog, `Share` PDF/PNG toggle + page picker)
- In: record real device model, Android version and date once a human tester runs TalkBack
- Out: fabricating automated proxy results in place of a human TalkBack session; `#63` active-stylus hardware check (tracked separately)

## Contracts touched
None

## Acceptance criteria
- [ ] `docs/tasks/sprint-6/S6-13-results.md` template committed with status `PENDING MANUAL`
- [ ] All checklist items marked pass or filed as linked accessibility bugs once tested manually

## Definition of done
Template merged with plan/verification; filled results reviewed by A1 and A10.
