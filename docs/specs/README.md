# Specs

One spec per feature, written by the product owner (or A0 with the product owner) and approved
before any code. A task can start only when its spec is approved, its design is linked, its
contracts are merged and its acceptance criteria are testable.

Name the file after the feature: `docs/specs/<feature>.md`, e.g. `board-core.md`. Use this outline:

```markdown
# <Feature>

## User goal
Who, what they want to do, and why.

## Screens
One heading per screen, each linked to its artboard on the design canvas.

## Acceptance criteria
- [ ] Testable statements. Include offline behaviour and accessibility.

## Out of scope
What this spec deliberately does not cover.

## Open questions
```
