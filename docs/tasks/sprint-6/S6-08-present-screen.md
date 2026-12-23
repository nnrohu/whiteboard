# S6-08: present: offline full-screen Present screen with HUD and laser toggle

## Goal
Build the stateless offline `feature:present` screen with keep-screen-on, immersive bar toggle, page navigation, page-jump sheet and ephemeral laser pointer mode.

## Assigned role
A5 Feature builder (`feature:present`)

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [PR1](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4), [PR2](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4), [PR3](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4), [X1](../../specs/present-and-canvas-editing.md#accessibility-x1), Q4, Q8
- Design: [docs/design/screens/](../../design/README.md) (`present-tv-*`), reference only; spec wins

## Depends on
[S6-02](S6-02-domain-present-lasso-png-contracts.md), [S6-03](S6-03-designsystem-present-lasso-tokens.md), [S6-04](S6-04-testing-fakes-fixtures-lasso-png.md)

## Paths
- `feature/present/build.gradle.kts` (enable `chalkmate.android.screenshot` plugin), `feature/present/src/main/`, `feature/present/src/test/`, `feature/present/README.md`

## In scope / out of scope
- In: `PresentRoute` (accepting a read-only surface slot lambda from `app`), `PresentScreen`, `PresentViewModel` + `PresentUiState`, `PresentHiltModule`, strings and dimens
- In: `FLAG_KEEP_SCREEN_ON` while composed (cleared on dispose), `WindowInsetsControllerCompat` immersive bar toggle, `Left`/`Right`/`Escape` key handling, `"Page n of m"` read-only page-jump sheet, `Laser pointer` toggle, `Exit` button, corrupt/missing board states
- In: unit tests (fakes from `core:testing`), light/dark Roborazzi screenshots and a11y check
- Out: importing `core:ink`, `core:data` or sibling features; audio/voice pill

## Contracts touched
None (read-only board observer only)

## Acceptance criteria
- [ ] `feature:present` never writes ops and passes all Konsist/module dependency rules
- [ ] Every HUD control meets 48 x 48 dp touch target, contrast and TalkBack semantics
- [ ] Light/dark screenshots and a11y checks pass; `./gradlew :feature:present:check` passes

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines.
