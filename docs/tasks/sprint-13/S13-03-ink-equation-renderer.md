# S13-03: ink: `Element.Equation` renderer in `NonStrokeElementRenderer`

## Goal
Wire `Element.Equation` in `NonStrokeElementRenderer.kt` using `EquationFormatter` from `core:model` (matching `core:ink`'s allowed dependency graph in `docs/architecture.md`) so Board, Present, PDF, and PNG exports render equations identically.

## Assigned role
A2 Canvas and ink

## Paths
- `core/ink/`

## Acceptance criteria
- [ ] Identical rendering across Board, Present, PDF, and PNG exports (light + dark ink token resolution)
- [ ] Unsupported or malformed LaTeX degrades safely to raw text without throwing
- [ ] Unit tests for `EquationFormatter` and rendering check in `core:ink`; `./gradlew :core:ink:check :architecture-tests:test` pass
