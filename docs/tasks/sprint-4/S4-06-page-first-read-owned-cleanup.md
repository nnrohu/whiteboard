# S4-06: data: page-first read and an owned cleanup scope

## Goal
Opening a board decodes only the shown page's ops before fully drawn, and start-up cleanup has an owner.

## Assigned role
A6 Data and sync

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [F3](../../specs/zoom-and-fast-first-open.md#fast-first-open), [C4](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-03](S4-03-read-one-pages-ops-first.md), [S4-05](S4-05-fakes-fixtures-page-first-open.md)

## Paths
- `core/data/`

## In scope / out of scope
- In: Implement the page-first reader with the `page_id` column and its index (Sprint 3, S3-06); decode only that page's payloads
- In: `OrphanDerivedDataCleaner` runs in the injected `@ApplicationScope` scope, not `CoroutineScope(SupervisorJob() + io)`
- Out: Using it in the board (S4-12)
- Out: The app scope provider (S4-13)

## Contracts touched
None

## Acceptance criteria
- [ ] For every fixture board and page, the page-first result reduces to the same page as `getBoard`
- [ ] A test counts decoded payloads: only the shown page's
- [ ] The cleanup test runs in a test scope and finishes; no unowned scope is left in `core:data`

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
