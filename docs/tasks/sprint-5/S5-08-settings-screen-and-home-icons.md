# S5-08: settings, home: Settings screen, Home entries and `HomeIcons` cleanup

## Goal
Build the offline Settings screen (`feature:settings`), add Settings/Share entry points on Home, and migrate `HomeIcons.kt` onto `ChalkmateIcons`.

## Assigned role
A5 Feature builder (`feature:settings`, `feature:home`)

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [BG5](../../specs/classroom-essentials.md#page-backgrounds), [ST1](../../specs/classroom-essentials.md#settings), [ST3](../../specs/classroom-essentials.md#screens), [X1](../../specs/classroom-essentials.md#accessibility), [C3](../../specs/classroom-essentials.md#sprint-4-carry-overs-and-icon-cleanup)
- Design: [docs/design/](../../design/README.md), reference only; Settings has no mockup yet

## Depends on
[S5-02](S5-02-domain-settings-pdf-background-contracts.md), [S5-03](S5-03-designsystem-patterns-icons-tokens.md), [S5-04](S5-04-testing-fakes-fixtures-backgrounds-pdf.md), [S5-06](S5-06-data-settings-persistence.md)

## Paths
- `feature/settings/src/main/`, `feature/settings/src/test/`
- `feature/home/src/main/`, `feature/home/src/test/`

## In scope / out of scope
- Split into 2 small PRs (~400 lines each):
  1. **`feature:settings`:** `SettingsRoute`, `SettingsScreen` (stateless), `SettingsViewModel` (`StateFlow<SettingsUiState>`): Theme (`System`, `Light`, `Dark`), Default new-page background (`Plain`, `Ruled`, `Grid`, `Dots`), Stylus-only toggle, offline privacy note, Back button
  2. **`feature:home`:** optional `onSettingsClick: () -> Unit = {}` top-bar icon button, optional `onShareBoardClick: (BoardId) -> Unit = {}` row menu / custom action (Q7), migrate `HomeIcons.kt` to `ChalkmateIcons` and remove hard-coded size/colour
- Out: `MainActivity` theme observation and route wiring (`S5-10`)

## Contracts touched
None

## Acceptance criteria
- [ ] ViewModel tests cover persisting `themeMode`, `defaultPageBackground` and `stylusOnly` via `FakeSessionSettingsRepository`
- [ ] Screenshot tests (light + dark) and Compose accessibility check for `SettingsScreen` (48 dp targets, `selected`/`checked` roles, contrast)
- [ ] `HomeScreen` tests verify Settings and Share PDF actions fire callbacks with the right `BoardId`
- [ ] Zero imports from `core:ink`, `core:data` or other `feature:*` modules

## Definition of done
CI green, reviewed by A0, A1 and A7, docs updated by A10. Under ~400 changed lines per PR.
