# Romanica UI v4 — clean, modern, our own rendering

**Direction (owner, 2026-12-28): the client UI must look clean, professional and modern — not blocky.
Romanica-branded end to end: no Imperium theming, no traced reference-client code or assets.** Alpine
Client's current UI is the benchmark for *look and usability only*; everything here is drawn by our own
renderer from our own tokens. This spec supersedes the Imperium direction in
[`README.md`](README.md) (kept for reference); that shell's structure — sidebar, cards, keyboard
navigation — is reused and re-skinned, not thrown away.

## Mockups (rendered, 1920×1080)

Source HTML lives next to each PNG; re-render with
`chrome --headless --window-size=1920,1080 --screenshot=<out.png> file://…/<page>.html`.

| File | Screen |
|---|---|
| [`mockups/romanica/01-main-menu.png`](mockups/romanica/01-main-menu.png) | **Main menu** — emblem and wordmark, Play with live player count, account chip top-left, round icon buttons top-right (Modules, Mods, website, Discord, vanilla menu), Options/Quit row, footer with the Mojang disclaimer |
| [`mockups/romanica/02-mods.png`](mockups/romanica/02-mods.png) | **Mods** — new screen: every loaded mod with version, author, state tags and toggles for optional ones; an "Add your own mods" banner with **Open mods folder**, drag-and-drop hint and a problem count |
| [`mockups/romanica/03-settings.png`](mockups/romanica/03-settings.png) | **Settings** — client-wide settings page in the shell: grouped rows (sliders, selects, toggles), per-row reset, search with a highlighted hit, account card |
| [`mockups/romanica/04-hud-editor.png`](mockups/romanica/04-hud-editor.png) | **HUD editor** — soft glass HUD elements, gold selection frame with round handles, snap guides with a hint pill, right-click context menu, bottom toolbar (Add element, scale stepper, Snap, Reset, Done) |

## What makes it "not blocky"

The current shell reads blocky because of hand-drawn 1-pixel glyph icons, hard rectangles and the
carved/tracked-caps styling. v4 replaces all three:

1. **Icons are rounded-stroke vectors**, 24 px, stroke 1.8, round caps and joins — drawn with our
   renderer's rounded-rect/line primitives, never pixel patterns. The pixel-glyph set is deleted.
2. **Everything has depth**: surfaces are layered translucent navy with backdrop blur, 1 px hairline
   borders (`rgba(255,255,255,.08)`), soft shadows, and radii of 12 px (controls), 16 px (cards),
   22 px (panels). No sharp-cornered panels anywhere.
3. **Typography is the Barlow family** we already ship: sentence case, weight 500–700, no
   uppercase-with-letter-spacing headings except tiny section labels.

## Tokens

Authoritative values are in [`mockups/romanica/romanica-ui.css`](mockups/romanica/romanica-ui.css);
the in-game theme object mirrors them one-to-one (extending the token system from #176).

- **Brand:** accent `#E4C182`, hot `#F4E3B8`, deep `#C9A45C`; button gradient `#EED9A4 → #D9B473`.
- **Surfaces:** dim `rgba(11,17,33,.86)` over the world; panels `rgba(16,25,47,.92)`; hover layer
  `rgba(255,255,255,.045)`; fields `rgba(4,8,18,.65)`; hairline border `rgba(255,255,255,.08)`.
- **Text:** `#F2F5FB` body, 72 % secondary, 55 % tertiary (raised from the mockup's 50 % so the
  WCAG 4.5 floor in the token audit holds over both panels), `#EFD9A4` accent-on-dark.
- **Status:** success `#62D98C`, error `#EF6A52`.
- **Contrast floors from #172/#203 stay binding**: 4.5:1 body, 3:1 secondary, distinct
  default/hover/pressed/disabled/focused states.

## Screen notes

- **Main menu.** Keep the pause-screen entries from #209 wired to the same screens. Play shows the
  live player count from the server status endpoint; if it can't be fetched, show plain "Play"
  (never a placeholder number). Account chip opens the account switcher.
- **Mods (new screen).** Lists mods from the mod loader (name, version, authors, our state tags:
  Core, Rendering, Utility, Disabled, Your own mod). Toggles only for mods we can safely
  enable/disable. The banner is the point of the screen: **Open mods folder**, a one-line guide, and
  a drag-and-drop affordance; anything wrong (missing dependency, wrong loader) shows as the banner's
  problem count with details on click. The launcher side of "easy own mods" is filed in
  RomanicaLauncher.
- **Settings.** Client-wide settings move into the shell as a page (modules keep their own settings
  pages from #173). Every row has a reset affordance; search highlights matches; reduced-motion
  disables transitions.
- **HUD editor.** Same behaviour as the current editor, new chrome: rounded selection frame with
  four round handles, snap guides with a "Snapped to …" pill, a right-click context menu (anchor,
  scale, edit style, hide) and a single bottom toolbar. Existing snap/scale semantics don't change.

## Build-out (factory issues, smallest first)

1. **v4 token ramp + vector icon set** (#211) — mirror `romanica-ui.css` in the theme object; delete the
   pixel glyphs; re-skin existing components (builds on #176; the shells from #173 and the screens
   from open PRs #209/#200/#186/#185 inherit the new look automatically).
2. **Main menu per mockup** (#213) — account chip, round quick buttons, Play with live count, footer.
3. **Mods screen per mockup** (#214) — loader-backed list, filters, Open mods folder, drag-and-drop,
   problem reporting; gametest that opens the screen and captures it. Launcher side: RomanicaLauncher#226.
4. **Settings page per mockup** (#215) — grouped client-wide rows, search, per-row reset.
5. **HUD editor chrome per mockup** (#216) — handles, snap guides, context menu, toolbar.

Naming/branding work must ride the rebrand stages: #206 (player-visible names) then #207
(package/mod-id/asset namespace). Don't rename files twice; re-skin first, rename per those stages.

## Not verified

- In-game appearance and readability at GUI scales 2–4, and blur performance on real hardware: these
  are static mockups. Each build-out issue includes a gametest that boots, joins a world and captures
  the screen (per AGENTS.md, CI provides the evidence).
