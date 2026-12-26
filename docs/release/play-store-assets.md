# Google Play Store Asset Inventory (`v0.12.0`)

Inventory of launcher icon status, verified light/dark screenshot baselines ready to stage into Play Console listings, and remaining human/marketing deliverables before submitting `com.advik.whiteboard` to Google Play.

## 1. App icon sources (`512 × 512` PNG)

> **Status note (`S20-06`):** `app/src/main/res/drawable/ic_launcher_foreground.xml` and `ic_launcher_background.xml` are still the **default Android Studio green robot template**. We did **not** silently overwrite the app's launcher icon. Play Console requires the store icon to match the shipped app icon, so replace the adaptive launcher icon vectors and re-export the matching final `512 × 512` PNG once branding is approved.

- Adaptive/legacy resources currently in `app/src/main/res/`:
  - `drawable/ic_launcher_foreground.xml`, `drawable/ic_launcher_background.xml`
  - `mipmap-anydpi-v26/ic_launcher.xml`, `mipmap-anydpi-v26/ic_launcher_round.xml`
  - `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher{,_round}.webp`
- **DRAFT concept preview (`512 × 512` opaque PNG, not yet wired into app launcher):**
  - [`docs/release/chalkmate-icon-512-draft.png`](chalkmate-icon-512-draft.png) (slate chalkboard `#151B26`, chalk stroke, warm amber spark `#FB923C`).

Before Play upload:
- [ ] Approve final Chalkmate icon artwork, update `app/src/main/res/` launcher resources to match, and export the final flat `512 × 512` 32-bit PNG store icon.
- [ ] Design a `1024 × 500` PNG/JPEG feature graphic (not generated automatically).

## 2. Existing screenshot baseline inventory (Roborazzi)

These verified light/dark baselines already exist in the repository and can serve as exact reference frames when capturing final device screenshots for Play Console:

### Phone (`w360dp-h800dp-port-xhdpi`)
| Slot | Light baseline | Dark baseline | Feature highlighted |
| --- | --- | --- | --- |
| Home library | `feature/home/src/test/screenshots/debug/home_compact_portrait_light.png` | `home_compact_portrait_dark.png` | Thumbnails, search, sort, templates |
| Board drawing | `feature/board/src/test/screenshots/debug/board_compact_portrait_light.png` | `board_compact_portrait_dark.png` | Clean offline canvas |
| Compact `"Insert"` menu | `feature/board/src/test/screenshots/debug/board_insert_menu_light.png` | `board_insert_menu_dark.png` | Shapes, Text, Equation, Image |
| Compact `"Arrange"` menu | `feature/board/src/test/screenshots/debug/board_arrange_menu_light.png` | `board_arrange_menu_dark.png` | Layer order + circular rotate arrows |
| `"Pages"` mini-thumbnails | `feature/board/src/test/screenshots/debug/board_page_thumbnails_light.png` | `board_page_thumbnails_dark.png` | Cached `16:9` previews + placeholders |
| Equation editor | `feature/board/src/test/screenshots/debug/board_equation_dialog_light.png` | `board_equation_dialog_dark.png` | Offline LaTeX preview + chips |
| Present mode | `feature/present/src/test/screenshots/debug/present_hud_light.png` | `present_hud_dark.png` | Presentation HUD & timer/tools |
| Share PDF | `feature/share/src/test/screenshots/debug/share_ready_light.png` | `share_ready_dark.png` | Offline Notes PDF options |
| Settings | `feature/settings/src/test/screenshots/debug/settings_light.png` | `settings_dark.png` | Theme, paper, handwriting, gateway URL, cache & version |
| Autopilot offline | `feature/autopilot/src/test/screenshots/debug/autopilot_offline_light.png` | `autopilot_offline_dark.png` | Offline-first banner, `Open Settings`, quick starters |
| Autopilot multi-page review | `feature/autopilot/src/test/screenshots/debug/autopilot_multipage_preview_light.png` | `autopilot_multipage_preview_dark.png` | Grouped page cards, checkboxes, `Regenerate` |

### Tablet (`w1280dp-h800dp-land-xhdpi`)
| Slot | Light baseline | Dark baseline | Feature highlighted |
| --- | --- | --- | --- |
| Home grid | `feature/home/src/test/screenshots/debug/home_tablet_landscape_light.png` | `home_tablet_landscape_dark.png` | Multi-column board library & tags |
| Board landscape | `feature/board/src/test/screenshots/debug/board_tablet_landscape_light.png` | `board_tablet_landscape_dark.png` | Full inline rail & 16:9 page |
| Lasso edit bar | `feature/board/src/test/screenshots/debug/board_lasso_edit_selection_bar_light.png` | `board_lasso_edit_selection_bar_dark.png` | Flat inline edit, z-order & rotate |
| Shape picker | `feature/board/src/test/screenshots/debug/board_shape_picker_light.png` | `board_shape_picker_dark.png` | 5 shapes + Filled toggle |

## 3. Remaining human / Play Console steps

- [ ] Host finalized privacy policy (draft in [play-store-listing.md](play-store-listing.md)) at a public HTTPS URL with real support email & effective date.
- [ ] Complete Play Console **Data safety** form matching [threat-model.md](../security/threat-model.md) (solely ML Kit `19.0.0` diagnostic metrics; zero student accounts, zero board uploads, OS cloud backup disabled).
- [ ] Complete IARC content rating questionnaire (target audience: Teachers / Adults).
- [ ] Upload signed `chalkmate-v0.12.0.aab` to Play Console Internal Testing track and verify pre-launch report (see [play-internal-testing-guide.md](play-internal-testing-guide.md)).
