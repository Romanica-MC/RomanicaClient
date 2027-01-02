# Issue #23 readability/layout audit (menus)

Audit date: 2026-06-13
Branch/PR: `codeden/23-readability-audit` (this doc only; no gameplay/UI code changed)
Scope: Imperium menu/title screen code in `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/`.

This is a code-level audit against the #23 checklist. No Minecraft client was launched and no gametest was run on the agent machine (per AGENTS.md). Items marked "Verified (code/test)" are supported by source/tests only; visual confirmation on a real client is still required.

## Readability

| #23 item | Status | Evidence (code/test) |
|---|---|---|
| Body text contrast >= 4.5:1, secondary >= 3:1 | Verified (code/test) | `imperium/theme/Contrast.kt` computes WCAG contrast with alpha compositing. `imperium/theme/ThemeTokens.kt` defines the default token ramp. `src/test/.../imperium/theme/ContrastTest.kt` asserts body tokens (`TEXT`, `TEXT_SECONDARY`, `TEXT_ACCENT`, `BLOCKED_TAG`) >= 4.5:1 and secondary (`TEXT_TERTIARY`, `TEXT_DISABLED`) >= 3.0:1 on flat and composite surfaces (panel/field/surface/card/row/sidebar/layer/primary/chip/hover). |
| Min size/weight | Verified (code) | Menu text uses `ImperiumFonts` (Barlow/semibold helpers) rather than ad-hoc scaling; e.g. `ImperiumButton` draws with `ImperiumFonts.semibold(...)`, settings section headings use `V3SettingsLayout.SECTION_HEADING_FONT = ImperiumFonts.BARLOW_SEMIBOLD` (`menu/V3SettingsLayout.kt`). Not visually measured in-game here. |
| Spacing / row height >= 20px at scale 2 | Verified (code/test) | `menu/MenuMetrics.kt` pins `SETTINGS_ROW_HEIGHT_PX = 22` and floor `SETTINGS_ROW_MIN_HEIGHT_PX = 20`. `menu/V3SettingsLayout.kt` binds `ROW_H` to `MenuMetrics.SETTINGS_ROW_HEIGHT_PX`. `src/test/.../menu/MenuMetricsTest.kt` and `MenuReadabilityTest.kt` pin the >=20 GUI px floor. |
| Hover/focus/pressed/disabled states visibly different | Verified (code/test) | `menu/ButtonVisualState.kt` resolves distinct styles for focused/hovered/pressed/disabled (fill/border/ring/text). `menu/ImperiumButton.kt` applies it and draws focus ring/border/fill/text from state. `src/test/.../menu/ButtonVisualStateTest.kt` asserts pairwise distinct states, focus-over-hover/press precedence, disabled precedence, ring only on focus. `MenuReadabilityTest.kt` asserts distinct card body/border tokens and distinct button states on the real Imperium palette. |
| Keyboard focus rings | Skipped (covered by open PR) | Open PR #308 (`codeden/133-keyboard-focus-ring-and-screenshots`) covers keyboard focus ring/return (#133) and touches `ImperiumMenuScreen.kt` + gametest. Not changed here to avoid conflict. `ButtonVisualState` already models a 2px focus ring (`FOCUS_RING_WIDTH = 2`). |

## Layout

| #23 item | Status | Evidence (code/test) |
|---|---|---|
| Sidebar categories | Verified (code) | `menu/MenuCategory.kt` defines categories; `ImperiumMenuScreen.kt` renders/selects category sidebar (`selectCategory`, category/filter logic in `refilter()`). |
| Module grid cards with icon/name/on-off | Verified (code) | `menu/MenuEntry.kt` holds id/name/category/settings/toggle state; `menu/MenuGrid.kt` provides grid geometry; `ImperiumMenuScreen.kt` builds visible entries and renders cards with icon/name/toggle state (card rendering in menu screen; icon cache on `MenuEntry.cachedIcon`). |
| Settings in-shell with live preview | Verified (code) | `ImperiumMenuScreen.openSettings()` opens settings inline (builds settings rows/widgets inside the shell, parks search box, sets focus, scrolls to first hit). For HUD modules it sets `previewHudEntry` for a live preview (`settingsPreviewHudId()` exposes it). "General" opens inline via `openGeneralSettings()`. Macros opens dedicated `MacrosScreen` (not old AxolotlClient screen). |
| Search matches settings | Verified (code) | `ImperiumMenuScreen.refilter()` resolves translated setting labels on query change and passes them to `MenuEntry.matches(...)` / `settingMatchLabel(...)`. `MenuEntry.matches()` matches module name/id, translated setting label, or raw setting name; `settingMatchLabel()` picks best label for tag. `src/test/.../menu/MenuEntrySearchTest.kt` exists. |
| Module settings must NOT open old AxolotlClient screen (#15 item 8) | Verified (code) | `openSettings()` keeps settings inline in the Imperium shell; comment in `openGeneralSettings()` states "opens the general client options page inline, inside this shell ... old screens are a hidden fallback only". No `OptionCategoryWidget`/standalone AxolotlClient settings screen opened from module cards. |

## Title screen

| #23 item | Status | Evidence (code/test) |
|---|---|---|
| Full-bleed Romanica background, navy vignette/gradient behind button column, emblem/wordmark crisp, reasonably sized asset loaded once | Verified (code/test), already closed (#174) | `menu/TitleBackdrop.kt` computes full-bleed sky/glow/vignette and `columnPanel()` scrim (navy gradient `PANEL_TOP`/`PANEL_BOTTOM`) plus `coverCrop()` for key art. `menu/ImperiumTitleScreen.kt` draws key art cover-cropped over the backdrop (fallback to generated sky), then vignette, then centred button-column scrim (`TitleBackdrop.columnPanel(...)`). `TitleArt` provides the texture (loaded once/cached by `TitleArt`). `src/test/.../menu/TitleBackdropTest.kt` covers banding/vignette/column panel/cover-crop stability. `TitleArtAssetTest.kt` exists. Issue #174 is closed; not redone. |

## Motion

| #23 item | Status | Evidence (code/test) |
|---|---|---|
| Transitions <=150ms ease-out and none when reduced motion is set | Verified (code) | `menu/ImperiumButton.kt`: hover/press fades use `HOVER_MS = 0.15f`, `PRESS_MS = 0.1f`, `easeOut()`; when `AxolotlClient.config().menuReduceMotion.get()` is true it snaps fades/scale (no animated transition). `menu/ImperiumTitleScreen.kt`: hover/press fades use 150ms/100ms (`dt / 0.15f`, `dt / 0.1f`) and `easeOut()`; `fade()`/`pressFade()` return 0/1 when reduce motion is on and `advanceFades()` returns early. `ImperiumMenuScreen.kt` contains `reduceMotion()` checks for menu animations (not modified here because PR #308 touches that file). |

## Items intentionally not changed

- PR #308 (`codeden/133-keyboard-focus-ring-and-screenshots`, #133) covers keyboard focus ring/return; avoided touching focus-ring behavior and `ImperiumMenuScreen.kt`.
- PR #316 (`fix/211-shell-token-colours`, #211) covers Macros/ColorPicker token colours.
- PR #307 covers waypoints form theme (#130).
- PR #313 covers perf options (#9).
- #174 (title-screen background) is closed; implementation verified, not redone.

## Not verified

- Not verified: no Minecraft client launch, no `runClient`/`runClientGameTest`, no GitHub Actions/gametest run (agent-machine constraint per AGENTS.md). Visual/readability confirmation on a real GUI scale 2 client, including actual contrast perception, hover/focus/pressed/disabled rendering, and title-screen composition, was not performed here.
- Not verified: screenshots (would require running the game / CI artifact).
