# S15-05: `feature:board`: compact `"Arrange"` menu & `"Pages"` sheet thumbnails

## Goal
Collapse z-order + rotation actions inside an accessible `>= 48 × 48 dp` `"Arrange"` dropdown menu on compact widths (`< 600 dp`) in `LassoSelectionBar` (keeping flat icons on tablets), and display cached `16:9` thumbnails (paper-background fallback) inside the Board `"Pages"` jump sheet.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/board/`

## Acceptance criteria
- [ ] Compact `LassoSelectionBar` exposes `"Arrange"` menu (`Bring to front`, `Send to back`, `-15°`, `+15°`, `90°`, `Reset`) and keeps `Delete`/`Clear` reachable cleanly
- [ ] `"Pages"` sheet renders cached `16:9` thumbnails and calm paper placeholders with zero op-log decode
- [ ] Unit, Compose a11y, and light/dark Roborazzi screenshot tests pass
