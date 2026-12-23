# S6-09: share: single-page PNG export mode and page picker

## Goal
Extend `feature:share` with a `Notes PDF` / `Page image (PNG)` format selector and page picker so teachers can share a single slide offline as a light-paper PNG.

## Assigned role
A5 Feature builder (`feature:share`)

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [PNG2](../../specs/present-and-canvas-editing.md#single-page-png-share-png1png2), [X1](../../specs/present-and-canvas-editing.md#accessibility-x1), Q6

## Depends on
[S6-02](S6-02-domain-present-lasso-png-contracts.md), [S6-03](S6-03-designsystem-present-lasso-tokens.md), [S6-04](S6-04-testing-fakes-fixtures-lasso-png.md)

## Paths
- `feature/share/src/main/`, `feature/share/src/test/`, `feature/share/README.md`

## In scope / out of scope
- In: optional `SHARE_PAGE_ID_ARG` (defaults to page 1 from Home or active page from Board), `ShareFormat` (`PDF`, `PNG`) segmented toggle, page stepper/dropdown in PNG mode, `"Export & share PNG"` action calling `ExportPageImageUseCase`
- In: `@BindsOptionalOf` fallback binding for `BoardImageExporter` in `ShareHiltModule` (same pattern as `#159` so `:app:hiltJavaCompileDebug` stays green before `S6-10` merges)
- In: unit tests, light/dark Roborazzi screenshots for PNG mode (ready, exporting, error) and a11y checks
- Out: `InkPngExporter`, `FileProvider`, `app` route wiring (`S6-10`)

## Contracts touched
Uses `BoardImageExporter` / `ExportPageImageUseCase` from `core:domain`.

## Acceptance criteria
- [ ] Existing `Notes PDF` flow stays unchanged and default
- [ ] `ShareRoute` emits `onShareImage(ExportedImage)` once and clears `pendingShare` to avoid duplicate share sheets on rotation
- [ ] `./gradlew :feature:share:check` passes

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines.
