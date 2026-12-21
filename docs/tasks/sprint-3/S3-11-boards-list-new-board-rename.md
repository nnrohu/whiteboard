# S3-11: home: boards list, new board, rename and delete

## Goal
A teacher sees every board, makes a new one, renames one and deletes one.

## Assigned role
A5 Feature builder (feature:home)

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [H1](../../specs/boards-and-fast-open.md#home-screen-featurehome-new), [H2](../../specs/boards-and-fast-open.md#home-screen-featurehome-new), [H3](../../specs/boards-and-fast-open.md#home-screen-featurehome-new), [H4](../../specs/boards-and-fast-open.md#home-screen-featurehome-new), [H5](../../specs/boards-and-fast-open.md#home-screen-featurehome-new), [BH1](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH2](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH4](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH5](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [X1](../../specs/boards-and-fast-open.md#accessibility), [X2](../../specs/boards-and-fast-open.md#accessibility), [X3](../../specs/boards-and-fast-open.md#accessibility), [X4](../../specs/boards-and-fast-open.md#accessibility), [B5](../../specs/boards-and-fast-open.md#before-builders-start)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-05](S3-05-fakes-fixtures-many-boards.md), [S3-08](S3-08-use-cases-create-rename-delete.md)

## Paths
- `feature/home/`

## In scope / out of scope
- In: Stateless home screen plus a ViewModel exposing `StateFlow<HomeUiState>`, from summaries only
- In: List on compact widths, grid of about 240 dp cards on medium and expanded (window size classes)
- In: 'Edited' text: time today, otherwise the date, in the device's locale
- In: Rename dialog (title field selected, Save disabled when empty, 80-code-point cut) and delete dialog (page-count plurals)
- In: Empty state, 'More options' menu, and Rename and Delete as custom accessibility actions
- In: Strings in resources; tokens and icons from `core:designsystem` (open an A1 issue for anything #83 lacks)
- Out: Navigation wiring (S3-12)
- Out: Thumbnails (out of scope)

## Contracts touched
None

## Acceptance criteria
- [ ] Screenshot tests: light and dark; compact portrait, compact-height landscape and tablet landscape; empty, list, grid, both dialogs
- [ ] Compose accessibility check passes; each item reads '<title>, <n> pages, edited <when>'
- [ ] ViewModel tests with fakes for create, rename, delete and list updates

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
