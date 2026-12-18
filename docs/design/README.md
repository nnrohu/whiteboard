# Chalkmate design handoff

> **Status: reference only.** The product owner ruled on 2026-12-18 that this design is context,
> not a requirement. Specs in [docs/specs/](../specs/) decide what is built. Where a spec and this
> design differ, the spec wins. Each spec records which design ideas it adopted and why; for the
> board, see [board-core.md, Amendments](../specs/board-core.md#amendments). The mockups are not
> screenshot baselines: some ink in them is not a token, and targets are drawn at 44 px, not 48 dp.

Exported from the design canvas: the tokens are in [design-tokens.json](design-tokens.json) and the
screens in [screens/](screens/) as `<name>-light.png` and `<name>-dark.png`.

- Design canvas (visual reference): https://claude.ai/artifact/JrjGimW1yx3hL6Q6ZmjpLD
- Owner in code: A1 Design system agent (`core:designsystem`, `core:ui`)
- Rule: the spec decides. If code and the spec disagree, or a spec is silent where the design shows something, ask in the issue. Don't silently pick one.

## How agents use this

1. A1 turns `design-tokens.json` into a Compose `MaterialTheme` with a light and a dark `ColorScheme`,
   a `Typography` and `Shapes`, plus Chalkmate-only tokens (ai, board, ink colours) in a `ChalkmateColors` object.
2. Feature agents (A5) build each screen from its spec, using the matching PNG and the section below as reference, and using only
   `core:designsystem` tokens and `core:ui` components.
3. A7 adds screenshot tests for every screen in light and dark. The baselines are the app's own approved screenshots, not these PNGs.

## Shared components (build in `core:ui` first)

| Component | Used on | Notes |
| --- | --- | --- |
| `ToolRail` / `ToolStrip` | Board (tablet rail), Phone board (bottom strip) | Selected tool = filled `text.primary` background |
| `InkSwatch` | Board, Phone board | Real button, 48dp target, content description = colour name |
| `PageChips` | Board top bar | Selected page filled; "+" adds a page |
| `AiBadge` / `AiOutline` | Board, Autopilot, Present | Everything the AI made carries this |
| `CoTeacherPanel` | Board (tablet) | Plan steps with status, Keep all / Undo AI / Stop, suggestion chips, mic |
| `CoTeacherSheet` | Phone board | Collapsed bottom sheet: chips + input + mic |
| `MicButton` | Everywhere AI is available | Hold to speak; ai colour |
| `SuggestionChip` | Board, Phone board | Pill, one tap runs the task |
| `PageThumbnail` | Home, Autopilot | Board preview + title + minutes |
| `TimePlanBar` | Autopilot | Segments sized by minutes; total vs period length |
| `ShareItemRow` | Share | Icon, title, subtitle, checkbox |
| `VoicePill` | Present | Live caption of the teacher's command + status + stop |
| `OfflineStatus` | Board, Phone board | "Saved on this device · works offline" |

## Screens

Files in `screens/`: `board-tablet`, `board-phone`, `home-tablet`, `autopilot-review-tablet`, `share-phone`, `present-tv` (each `-light` and `-dark`).


| Screen | Canvas artboard | Device | Purpose |
| --- | --- | --- | --- |
| Home | `#artboard-Home` | Tablet landscape | "What are you teaching today?" prompt, quick starts, recent boards, today's classes with "Prepare with AI" |
| Board + co-teacher | `#artboard-Main` | Tablet landscape | Drawing, pages, AI plan steps acting on the board, offline status |
| Lesson autopilot review | `#artboard-Autopilot` | Tablet landscape | What the AI did, page cards, flagged item, time plan, ask for changes, approve |
| After class share | `#artboard-Share` | Phone | Notes PDF, quiz, homework, parent summary; send to WhatsApp/Classroom |
| Phone board | `#artboard-PhoneBoard` | Phone | Board on a phone with bottom tools and co-teacher sheet |
| Present mode | `#artboard-Present` | TV / cast | Clean board for students, small voice pill for the teacher |

Dark versions are the same screens with `Dark` added (e.g. `#artboard-MainDark`).

## Behaviour the pictures don't show

- Theme: Light / Dark / System setting; default System.
- Present mode hides all teacher UI except the voice pill and exit button.
- Nothing AI-generated reaches students until the teacher taps Approve / Send.
- Everything on the board must work offline; AI features show a clear "needs internet" state instead of failing silently.
- Hindi text must render in every style (Devanagari fallback font).
- Accessibility: 4.5:1 text contrast in both themes, 48dp targets, TalkBack labels on every icon button.

## Still to design (open questions)

- First-run setup (board / class / language)
- Offline and "AI credits used up" states
- Student view of a shared quiz
- Settings screen
