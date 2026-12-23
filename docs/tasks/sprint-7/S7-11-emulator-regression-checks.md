# S7-11: tests: `Api24_Tablet` and `Pixel_Tablet` regression check

## Goal
Confirm Sprint 7 features and API 24 fixes (`#178`, `#179`) remain green on `Api24_Tablet` (API 24) and `Pixel_Tablet` (API 36), shutting down every emulator afterwards.

## Assigned role
A7 QA

## Paths
- `docs/tasks/sprint-7/sprint-7-review.md`

## Acceptance criteria
- [ ] `:app`, `:core:ink` and `:e2e` pass on `Pixel_Tablet` and `Api24_Tablet` (2 known `am kill` skips on API 24)
- [ ] Zero emulators left running after completion
