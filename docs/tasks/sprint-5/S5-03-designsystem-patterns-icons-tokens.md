# S5-03: designsystem: background pattern tokens, shared icons and sheet dimensions

## Goal
Provide light/dark page-background pattern tokens, shared icons (including vectors migrated from `HomeIcons.kt` and `BoardIcons.kt`) and sheet dimensions in `core:designsystem`.

## Assigned role
A1 Design system

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [BG1](../../specs/classroom-essentials.md#page-backgrounds), [BG2](../../specs/classroom-essentials.md#page-backgrounds), [C3](../../specs/classroom-essentials.md#sprint-4-carry-overs-and-icon-cleanup)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
Product owner approval of [classroom-essentials.md](../../specs/classroom-essentials.md) (Q8)

## Paths
- `core/designsystem/src/main/`
- `core/designsystem/src/test/`

## In scope / out of scope
- In: add `patternLine` and `patternDot` tokens to `ChalkmateBoardColors` (light + dark), subtle enough not to obscure ink or highlighters
- In: add shared vectors to `ChalkmateIcons`: `Settings`, `Share`, `PageList`, `BackgroundPlain`, `BackgroundRuled`, `BackgroundGrid`, `BackgroundDots`, plus remaining icons currently duplicated in `HomeIcons.kt` (`Add`, `MoreOptions`, `EmptyBoards`) and `BoardIcons.kt` (`AllBoards`, `Pen`, `Highlighter`, `Eraser`, `Undo`, `Redo`, `PreviousPage`, `NextPage`, `AddPage`, `ZoomOut`, `ZoomIn`, `MoveUp`, `MoveDown`, `MoveLeft`, `MoveRight`)
- In: shared sheet/row dimension tokens in `ChalkmateDimensions` (e.g. list item horizontal padding, section spacing)
- Out: deleting `HomeIcons.kt` (`S5-08`, A5) or `BoardIcons.kt` (`S5-07`, A2)

## Contracts touched
None

## Acceptance criteria
- [ ] All icons use `ChalkmateDimensions.IconSize` and default black fill/stroke tinted by caller `LocalContentColor` (no hard-coded UI colours or sizes)
- [ ] Unit tests in `ChalkmateTokensAndIconsTest` cover new tokens and icon bounds in light and dark themes
- [ ] Split into 2 PRs if adding all icons approaches ~400 lines

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines per PR.
