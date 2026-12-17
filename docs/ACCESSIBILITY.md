# Accessibility Audit

Phase 177 uses a connected foldable Android device and the app's real WebView. The
audit covers WCAG AA contrast, effective touch targets, horizontal overflow,
visible text clipping, accessible names and missing image descriptions.

## Device Baseline

- Foldable baseline: `1080 x 2520`, density `420`
- CSS viewport in portrait: `411 x 960`
- System font scale before testing: `1.15`
- System rotation and night mode were restored after testing.

## Results

The following combinations were checked with `scripts/accessibility-audit.mjs`:

- 411px portrait, 1.15 font scale, light
- 411px portrait, 1.15 font scale, dark
- 411px portrait, 1.3 font scale, light and dark
- 960px landscape, 1.3 font scale, light and dark
- Timeline and Xiaoying Settings surfaces

Final result:

- Low-contrast visible text: `0`
- Controls below a `44px` effective target: `0`
- Unintended horizontal overflow: `0`
- Visible text clipping: `0`
- Controls without accessible names: `0`
- Images without alternate text: `0`

The `video-frame` and `amap-layers` elements report internal content larger than
their clipped viewport. These are intentional media and map viewports, not
clipped text.

## Repeat The Audit

With the app running and its WebView debugging socket forwarded to port `9222`:

```bash
node scripts/accessibility-audit.mjs
```

The script restores the app's original theme after switching between light and
dark checks.

## Editor Overlay Focus

Phase 178 adds a separate real-device check for editor overlays:

- Opening Add while the keyboard is visible hides the keyboard and expands the
  editor body without allowing the tray to cover it.
- Closing Add restores the ProseMirror focus, the previous text selection and
  the keyboard.
- Android Back closes the topmost editor sheet, menu or tray before closing the
  editor.
- The same focus path is reused by Details, Style, Template, Export and Polish
  surfaces.

The interaction was checked in portrait with the real keyboard and in
landscape at a `1.3` system font scale.

## Navigation And System Back

Phase 179 routes Escape and Android Back through one deterministic stack:

- The topmost dialog, sheet, menu or editor tray closes before the page behind
  it.
- Calendar closes only after its date-note composer has closed.
- Conflict, draft-recovery and place-picker surfaces participate in the same
  order as the other app overlays.
- When the software keyboard is visible and no overlay needs dismissal, the
  first Back press hides only the keyboard.

The nested order was checked on the connected foldable device. After the audit,
the system font scale, rotation and night mode were restored.

## Places And Routes Index

Phase 180 adds Map and Index tabs plus All, Places and Routes filters to the
existing journal map. Every control uses at least a 44px touch target. Each
index row exposes the saved note name and date, while route rows also include
real distance and duration. The index remains usable when Amap is unavailable.

## Ying Danger Confirmation

Phase 181 adds a visible review card for sensitive Ying actions. The card states
what will change, shows bounded targets and explains whether Undo remains
available. The action button uses the normal 44px touch target and requires a
second explicit tap before applying the change.

## Model Health

Phase 183 adds per-model health controls and a live results panel in Phone AI
settings. Model actions and the health close control use 44px touch targets.
Status text is paired with per-check labels, messages and latency so the result
does not depend on color alone.
