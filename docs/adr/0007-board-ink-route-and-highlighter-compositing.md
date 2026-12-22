# 0007: Board drawing surface route and highlighter compositing

- Status: Accepted. [ADR 0010](0010-viewport-is-view-state.md) amends decision 2: a second finger
  starts a zoom and pan gesture (cancelling a finger stroke in progress) instead of being ignored.
- Date: 2026-12-18
- Deciders: product owner, A0, A1, A2, A10

## Context

Under [ADR 0001](0001-clean-architecture.md) and [architecture.md](../architecture.md), only
`core:ink` may import the Jetpack Ink API (`androidx.ink.*`), and `feature:board` may depend only on
`core:domain`, `core:ui` and `core:designsystem`. The
[board-core spec](../specs/board-core.md) requires `feature:board` to host the 16:9
page-clipped drawing surface inside its adaptive layout, keep focusable overlays (such as the
overflow colour palette popup) above Ink's surface, restrict authoring to one pointer at a time,
discard wet ink on `ACTION_CANCEL` and API 33+ `FLAG_CANCELED` in both pointer orders, and keep
`minSdk = 24` unless Ink misbehaves on API 24 (open question 8).

For highlighters, Compose `BlendMode.Multiply` maps to native `BlendMode.MULTIPLY` only on API 29+
and falls back to `SrcOver` alpha below API 29, which fails both API 24 contrast and dark-theme
pages. A throwaway A2/A0 spike (discarded, not merged) verified Compose `InProgressStrokes` vs
`InProgressStrokesView`, pointer guards, clipping, popup Z-order, and light/dark pixel compositing
on an API 24 emulator (`Api24_Tablet`, GLES HWUI + software `Canvas`) and an API 36 emulator
(`Pixel_Tablet`, Skia HWUI + software `Canvas`).

## Decision

1. **Board screen to Ink route (`app` slot; module graph unchanged):**
   - `feature:board` exposes a composable slot parameter on its board screen / route entry for the
     page drawing surface, receiving only `core:model` types, resolved Compose `Color`s and
     stroke/eraser callbacks (no `core:ink` or `androidx.ink.*` types in `feature:board`'s API).
   - `app` (`S1-19`) passes the `core:ink` drawing surface composable (`S1-15`) into that slot;
     `docs/architecture.md` and `ModuleGraph.kt` keep the existing rule (`feature:board` never
     depends on `core:ink`).
   - Clipping uses `.clipToBounds()` on the page slot container plus pointer-down bounds checks so
     strokes start only on the page and strokes dragging outside are clipped.
   - Overlays that must appear above Ink's underlying `SurfaceView` (such as the palette overflow
     switcher) use a separate window (`Popup(properties = PopupProperties(focusable = true))`). If a
     later spec adds a non-focusable in-window overlay over the page, extend the slot parameters to
     forward `maskPath: Path?` down to `InProgressStrokes`.

2. **Wet-ink API and single-pointer / cancellation guard (`core:ink`):**
   - Use Jetpack Ink Compose **`InProgressStrokes`** (`androidx.ink:ink-authoring-compose`) rather
     than building a manual `AndroidView(InProgressStrokesView)` wrapper. `InProgressStrokes`
     already wraps `InProgressStrokesView`, `MotionEventPredictor`, `requestUnbufferedDispatch`,
     coordinate transforms, `maskPath` and same-frame dry-ink hand-over in `onStrokesFinished`. Keep
     `InProgressStrokes` mounted and pass `defaultBrush = null` in eraser mode.
   - Wrap the page host with a `Modifier.pointerInput(..., PointerEventPass.Initial)` guard reading
     `PointerEvent.motionEvent` (which preserves OS pointer ids and `FLAG_CANCELED`):
     - Accept at most one active pointer per stroke (starting only inside page bounds and when no
       lockout is active); consume (`change.consume()`) every other pointer until lift.
     - On `ACTION_CANCEL` (or synthetic Compose cancel where `motionEvent == null`), consume all
       changes and clear tracked state so `InProgressStrokes` aborts wet ink with zero ops.
     - On API 33+, inspect `MotionEvent.FLAG_CANCELED` on `ACTION_POINTER_UP` and `ACTION_UP` for
       `raw.getPointerId(raw.actionIndex)`: if a non-active pointer (palm) cancels while the active
       pointer draws (**Order A**), consume only that pointer so the active stroke finishes
       normally; if the active pointer itself cancels (single-pointer `ACTION_UP + FLAG_CANCELED` or
       **Order B** where an initial palm cancels while another pointer stays down), consume all
       changes in that event to abort wet ink immediately and hold a lockout until all pointers lift
       (`!changes.fastAny { it.pressed }`).

3. **Dry highlighter compositing rules and exact formulas (`S1-05`, `S1-15`):**
   - Never use `BlendMode.Multiply`. Define **opaque (`alpha = 1f`)** `highlight.*` design tokens
     per theme in `core:designsystem`, and build highlighter brushes with
     `StockBrushes.highlighter(SelfOverlap.DISCARD)`.
   - Draw page elements strictly in op-log z-order ([ADR 0006](0006-op-log-replay-and-undo-redo-rules.md))
     over the filled opaque page background, wrapping **each** highlighter stroke in its own
     `clipRect(strokeBounds)` + `withSaveLayer(strokeBounds, blendPaint)` so preceding pen strokes
     are highlighted, subsequent pen strokes draw cleanly on top (`SrcOver`) and crossing
     highlighters mix optically:
     - **Light theme (`BlendMode.Modulate` → API <29 `PorterDuff.Mode.MULTIPLY`):**
       Wrap each highlighter stroke in an outer `withSave` that intersects and clips to
       `clipRect(strokeBounds)` **outside** `withSaveLayer(strokeBounds, modulatePaint)`, and inside
       that layer fill the backing buffer with opaque `Color.White` (`#FFFFFFFF`) via
       `drawColor(Color.White)` before calling `CanvasStrokeRenderer.draw(...)` — even when the
       light `page` token is off-white. (Unbacked `Modulate` layers leave empty texels at
       `(0,0,0,0)`, producing transparent holes on software bitmaps and dark boxes on API 36 HWUI;
       unclipped sub-rect fills leave `(0,0,0,0)` outside the sub-rect on API 36 Skia HWUI and
       blacken the surrounding page.)
       Exact normalized sRGB channel formula per `R, G, B` channel (`C ∈ [0, 1]`; 8-bit
       `C_8 ∈ [0, 255]`):
       - `C_out = C_hl * C_dst` (8-bit: `round(C_hl,8 * C_dst,8 / 255)`)
       - Highlighter on page: `C_hl_on_page = C_hl * C_page`
       - Pen under highlighter: `C_pen_under_hl = C_hl * C_pen`
       - Crossing highlighters (`H1` then `H2`): `C_out = C_H2 * (C_H1 * C_dst)`
     - **Dark theme (`BlendMode.Screen` → API <29 `PorterDuff.Mode.SCREEN`):**
       Wrap each highlighter stroke in an outer `withSave` that intersects and clips to
       `clipRect(strokeBounds)` **outside** `withSaveLayer(strokeBounds, screenPaint)` (no pre-fill
       needed because `(0,0,0,0)` is already the additive identity for Screen). Dark `highlight.*`
       tokens in `S1-05` use mid/deeper luminance values so `Screen(page, hl)` stays distinct from
       highlighted light pen ink.
       Exact normalized sRGB channel formula per `R, G, B` channel (`C ∈ [0, 1]`; 8-bit
       `C_8 ∈ [0, 255]`):
       - `C_out = C_hl + C_dst - C_hl * C_dst = 1 - (1 - C_hl) * (1 - C_dst)` (8-bit:
         `C_hl,8 + C_dst,8 - round(C_hl,8 * C_dst,8 / 255)`)
       - Highlighter on page: `C_hl_on_page = 1 - (1 - C_hl) * (1 - C_page)`
       - Pen under highlighter: `C_pen_under_hl = 1 - (1 - C_hl) * (1 - C_pen)`
       - Crossing highlighters (`H1` then `H2`): `C_out = 1 - (1 - C_H2) * (1 - C_H1) * (1 - C_dst)`
   - `S1-05` token unit tests compute `C_pen_under_hl` and `C_hl_on_page` per channel using the
     active theme formula above and assert WCAG 2.2 relative-luminance contrast `>= 3.0:1` for every
     `(pen, highlighter)` pair in both themes.

4. **Wet highlighter appearance before pen-up (`core:ink`):**
   - Ink's `InProgressStrokes` overlay renders live wet strokes with `SrcOver`, so an opaque wet
     `highlight.*` stroke completely hides underlying writing while dragging.
   - During active authoring in `InProgressStrokes`, construct the wet highlighter brush with the
     theme's opaque `highlight.*` colour copied to **`alpha = 0.42f`** and
     **`StockBrushes.highlighter(SelfOverlap.DISCARD)`** (keeps >4.5:1 contrast over pen strokes in
     both light and dark themes with no self-overlap darkening). On `onStrokesFinished`, `core:ink`
     records only the theme-agnostic `highlight.*` `colorToken` in `CanvasOp` and renders the dry
     stroke in the same UI frame using the opaque token colour inside the `Modulate` / `Screen`
     layer above.

5. **Minimum SDK (`open question 8`):**
   - Keep **`minSdk = 24`** in `ChalkmateSdk.kt`. The spike verified Jetpack Ink `1.0.0` (wet
     `InProgressStrokes`, `CanvasStrokeRenderer`, `StockBrushes`, `PartitionedMesh.intersects`,
     native libraries across ABIs, `Modulate` and `Screen`) on an API 24 emulator with zero errors.
     API 34+ Ink features (such as `SelfOverlap.ACCUMULATE` particle brushes) are not used.

## Consequences

- `feature:board` (`S1-18`) stays pure Compose UI on `core:domain`, `core:ui` and `core:designsystem`,
  enabling fast JVM screenshot tests with a path-drawing stand-in while `app` (`S1-19`) injects the
  real `core:ink` surface (`S1-15`).
- `S1-05` and `S1-15` share one exact mathematical compositing definition per theme with verified
  zero-hole HWUI and software rendering from API 24 through API 36.
- Any composable rendered directly over the page *inside* the same window later requires forwarding
  `maskPath` through the slot; focusable overlays use `Popup(focusable = true)`.
- `S1-15` still runs its full drawing instrumented suite on both an API 24 emulator and a current API
  emulator as the final verification gate.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Allow `feature:board -> core:ink` directly | Pulls Jetpack Ink and native `libink.so` into a UI feature module, breaks the one-module-per-technology isolation, and requires fake Ink stubs or conditional builds for JVM screenshot tests in `S1-18`. |
| Wrap `InProgressStrokesView` in `AndroidView` | Duplicates `MotionEventPredictor`, `requestUnbufferedDispatch`, coordinate transforms, and dry hand-over that `InProgressStrokes` already provides; both options behaved identically under the `PointerEventPass.Initial` guard in the spike. |
| Compose `BlendMode.Multiply` for highlighters | Maps to `BlendMode.MULTIPLY` only on API 29+ and falls back to plain `SrcOver` alpha on API 24–28; also fails on dark backgrounds. |
| Naive or unclipped `Modulate` `saveLayer` without `drawColor(Color.White)` | Produces transparent `#00000000` holes on software bitmaps (`API 24` & `36`), `#FF050505` boxes on API 36 HWUI, and `#FF000000` black page regions outside unclipped sub-rects on API 36 Skia HWUI. |
| Opaque wet highlighter during drag | Draws `SrcOver` in Ink's overlay and completely obscures existing pen strokes underneath while the teacher highlights. |
| Raise `minSdk` from 24 to 26+ | Unnecessary: Ink `1.0.0` (including native geometry queries and highlighter compositing) ran cleanly on the API 24 emulator. |

## References

- [Add inking to your app with the Ink API](https://developer.android.com/develop/ui/compose/touch-input/stylus-input/about-ink-api)
- [Ink API setup](https://developer.android.com/develop/ui/compose/touch-input/stylus-input/ink-api-setup)
- [Ink API modules](https://developer.android.com/develop/ui/compose/touch-input/stylus-input/ink-api-modules)
- [Draw strokes in Compose with the Ink API](https://developer.android.com/develop/ui/compose/touch-input/stylus-input/ink-api-draw-stroke)
- [Ink API geometry and intersection](https://developer.android.com/develop/ui/views/touch-and-input/stylus-input/ink-api-geometry-apis)
- [Stylus palm rejection](https://developer.android.com/develop/adaptive-apps/cookbook/stylus-palm-rejection)
- [Compose graphics modifiers (`clipToBounds`)](https://developer.android.com/develop/ui/compose/graphics/draw/modifiers)
- [Board core spec](../specs/board-core.md) and [Sprint 1 task S1-02](../tasks/sprint-1/S1-02-adr-board-ink-route.md)
