# S3-04: domain: interfaces for boards, summaries and page revisions

## Goal
Builders code against stable interfaces for every Sprint 3 behaviour.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [B2](../../specs/boards-and-fast-open.md#before-builders-start), [F5](../../specs/boards-and-fast-open.md#opening-fast), [F9](../../specs/boards-and-fast-open.md#opening-fast), [BH3](../../specs/boards-and-fast-open.md#boards-on-the-home-screen)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-02](S3-02-read-write-canvas-ops-12.md)

## Paths
- `core/domain/`

## In scope / out of scope
- In: `BoardSummary` (id, title or null, page count, last change) and a reader that observes all summaries, most recently changed first
- In: `BoardDeleter`: removes a whole board (ADR 0009); the only caller of row deletes
- In: A page revision reader: a cheap value that changes whenever any op on a page is appended, read without decoding payloads (for F5)
- In: `BoardTitleFormatter`: formats a creation time as a default title (implemented in `app`, S3-12, so `core:domain` stays pure Kotlin)
- In: Session settings: the last page shown per board, and whether the app was left on home or on a board
- Out: Implementations (S3-06 to S3-08)
- Out: Fakes (S3-05)

## Contracts touched
None beyond S3-01

## Acceptance criteria
- [ ] KDoc on every new member names the spec item it serves
- [ ] `./gradlew :core:domain:test :architecture-tests:test` pass

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
