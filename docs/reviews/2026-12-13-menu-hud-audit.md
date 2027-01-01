# Menu/HUD UI audit vs #15 items 4-10 and #23 (2026-12-13)

Scope: the remaining #15 design items and #23 that are **not** #42 (minimap sweep
crash), #43 (search matches settings) or #44 (grid columns at narrow widths) —
those are owned by other builders. Baseline `main` 3007d26fc. Spec of record is
`docs/design/README.md` + mockups 01-04 (which supersede parts of #15).

## Verified done on main (no change needed)

| Item | Evidence |
|---|---|
| #15.4 grouped ledger | **Superseded.** Owner decision 2026-10-19 (`docs/design/README.md:3-7`) and mockup 01 mandate the Alpine card grid that ships: 3-column cards, sidebar, segments (`ImperiumMenuScreen.kt` v3 path). The ledger wording in #15 conflicts with the current spec; close as superseded, do not build it. Leftover detail: cards have power/pin/gear, no keybind chip. |
| #15.5 empty icon slots | Strong gametest assertion exists (`ImperiumMenuGameTest.java:81-90`); every module resolves a specific item or the test names offenders. Account Management and ActionBar HUD both resolve (`CarvedTheme.kt:285,322`). |
| #15.7 vanilla bottom-bar buttons | Done in-menu: v3 footer pills are hand-drawn themed (`ImperiumMenuScreen.kt:1127-1168`), legacy footer uses `ImperiumButton`. Caveat (updated by #143): the pause screen still mixes in the vanilla API shortcut buttons and the legacy 20x20 badge (`GameMenuScreenMixin.kt`), but the themed "Romanica Client" and "HUD Editor" buttons under the vanilla grid are in place (`GameMenuScreenMixin.kt`). |
| #15.8 in-shell module settings | Gear/right-click open the inline panel (`openSettings`), hosted widgets mutate live; old screen not involved. |
| #15.9 Barlow | Barlow Regular/SemiBold ship as TTF providers with OFL (`assets/imperiumclient/font/`, `licenses/Barlow-OFL.txt`); labels measure through `ImperiumFonts`. |
| #15.10 CLASSIC out of default path | `menuTheme` defaults to IMPERIUM (`AxolotlClientConfigCommon.kt:514`); CARVED/CLASSIC are explicit fallbacks. Gametests screenshot scales 2 and 3. |
| #15.6 rounded frames | Default v3 path draws via the engine rounded-rect pipeline (`ImperiumTheme.roundRect` → `br$fillRectRound`), per `docs/design/README.md:107` — not fill loops. 9-slice sprites only ever applied to the CARVED fallback (fill-tiled, `CarvedTheme.kt:75-87`); dentil band belonged to that superseded theme. |
| HUD editor (mockup 03) | Snap guides, nudge 1px/Shift-10px, Delete-hide, Ctrl+Z/Y (64-step history, superset of spec's 50), right-click context menu with 3x3 anchor picker, selection handles, on-screen clamping, anchor+fraction persistence — all present (`ImperiumHudEditScreen.kt`, `HudEditorHistory.kt`). |
| States / reduced motion | Card hover/press/disabled-blocked states and `menuReduceMotion` exist across menu, buttons and title. |

## Fixed in this PR

| Item | Fix | Proof |
|---|---|---|
| #23 contrast | `TEXT_TERTIARY` α.70→.85 (4.08→5.23:1 on PANEL_RAISED) and `TEXT_DISABLED` α.75→.85 (3.32→3.87:1) in `ImperiumTheme.kt`. | WCAG assert in `ImperiumMenuGameTest` (body ≥4.5:1, secondary ≥3:1 on both panels). Seen failing pre-fix: `TEXT_TERTIARY contrast 4.08 is below the #4.5 floor on panel ff24365f`. |
| #23 title readability | Full-screen navy gradient over the panorama (`Theme.roundGradient`, transparent top → 65% #0A1428 bottom); wordmark gains a text shadow. | `imperium-title` / `imperium-title-scale3` gametest screenshots next to mockup 04. |
| #15.9 UI font option | New `menu.ui_font` option (Romanica/Barlow or Minecraft), consulted per call in `ImperiumFonts.label`, so open screens switch live. | Gametest measures a paragraph in both modes and screenshots `imperium-menu-minecraft-font`. |
| #15.8 live preview + in-shell All Settings | HUD modules' settings pages show a sticky live preview (element re-rendered over checkerboard); All Settings (footer pills, legacy button, title client circle) opens the `general` page inside the shell via `openGeneralSettings()` / `requestGeneralSettings()`. | Gametest asserts preview hook + screenshots `imperium-menu-fps-preview`, `imperium-menu-general-settings`, `imperium-title-client-settings`. |
| #4 §3 Alt disables snapping | `HudEditScreen.mouseDragged` skips the snap block while Alt is held; help panel gains the Alt row. | `HudEditorGameTest.dragWithAltSkipsSnap` (3px off centre: unsnapped with Alt, snapped without). |
| #15.5 icon test in every subset | New logic-only `MenuIconsGameTest` (no rendering, no `ci()` early-return) runs the strong all-modules assertion headless; `CarvedThemeGameTest` strengthened from the tautological fallback check to `specificIconFor`. Explicit `auth` needle so Authentication never falls to the generic book. | Runs in the full gametest count (34 suites). |
| #23 emblem crispness | `icon.png` replaced with the 512² emblem downscaled to 256² (≈30 KB quantized), so the 125px title emblem no longer upscales ~2× at GUI scale 2. | `imperium-title` screenshot. |

## Remaining (not in this PR, not silently dropped)

- **Cinzel TTF**: wordmark stays tracked-caps Minecraft (documented stand-in, `ImperiumTheme.kt:123-126`). Ship Cinzel + OFL or amend the spec.
- **Title key art**: still the vanilla panorama (deferred by design, `docs/design/README.md:120`); #23's launcher-art option remains open. The gradient above covers readability meanwhile.
- **Keyboard card navigation + focus rings** (#4 §2): hand-drawn cards/nav have no arrow-key focus model; widgets only. Bigger build, separate PR.
- **Pause screen restyle** (#4 §5): vanilla layout/buttons remain, plus the existing Imperium buttons.
- **Legacy editor Enter key** (`HudEntryWidget.kt:119-122`) still opens the old screen; legacy fallback path only.
- **CARVED fallback** keeps fill-drawn frames and no 9-slice sprites; accepted as fallback-only per README acceptance.
- **Grid/reset-all toolbar chips** (#4 §3 text) not built; mockup 03's toolbar is Snapping/Undo/Modules/Done (+Redo shipped), which the editor matches.
- Transition timings: hover fades are 200 ms (README spec) vs #23's ≤150 ms wording — spec conflict to resolve in #23, code follows README.
