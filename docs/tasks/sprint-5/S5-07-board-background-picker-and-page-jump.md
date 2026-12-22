# S5-07: board: background picker, direct page-jump sheet and icon cleanup

## Goal
Let teachers pick a page's background, jump directly to any page from `"Page n of m"`, open Share/Settings from the board bar, and retire `BoardIcons.kt`.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [BG3](../../specs/classroom-essentials.md#page-backgrounds), [BG5](../../specs/classroom-essentials.md#page-backgrounds), [PJ1](../../specs/classroom-essentials.md#direct-page-jump), [ST3](../../specs/classroom-essentials.md#screens), [X1](../../specs/classroom-essentials.md#accessibility), [C3](../../specs/classroom-essentials.md#sprint-4-carry-overs-and-icon-cleanup)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S5-02](S5-02-domain-settings-pdf-background-contracts.md), [S5-03](S5-03-designsystem-patterns-icons-tokens.md), [S5-05](S5-05-model-ink-backgrounds-and-pdf-exporter.md), [S5-06](S5-06-data-settings-persistence.md)

## Paths
- `feature/board/src/main/`, `feature/board/src/test/`

## In scope / out of scope
- In: expose `pageBackground` (and pattern token colours) on `BoardPageSlotState` so `app` (`S5-10`) forwards them to `InkDrawingSurface`
- In: add `"Page background"` 48 dp button + picker (`Plain`, `Ruled`, `Grid`, `Dots`) wired to `SetPageBackgroundUseCase` (disabled while loading/corrupt)
- In: make `"Page n of m"` clickable (48 dp min height) to open a text/metadata page-jump modal sheet (page number, optional title, background label, item count, selected state; no off-screen thumbnails per Q4)
- In: add optional `onShareClick: () -> Unit = {}` and `onSettingsClick: () -> Unit = {}` callbacks on `BoardRoute` (per Q7)
- In: pass `defaultPageBackground` when adding a page
- In: migrate remaining icons off `BoardIcons.kt` onto `ChalkmateIcons` and delete `BoardIcons.kt`
- Out: `InkDrawingSurface` rendering (`S5-05`), `app` navigation wiring (`S5-10`)

## Contracts touched
None

## Acceptance criteria
- [ ] ViewModel tests cover background change (and undo/redo), default background for new pages, page jump keeping zoom at top-left, disabled states when loading/corrupt
- [ ] Screenshot tests (light + dark) for background picker and page-jump sheet, plus Compose accessibility check
- [ ] Zero imports from `core:ink`, `core:data` or other `feature:*` modules

## Definition of done
CI green, reviewed by A0, A1 and A7, docs updated by A10. Split into 2 PRs if needed to stay under ~400 changed lines.
