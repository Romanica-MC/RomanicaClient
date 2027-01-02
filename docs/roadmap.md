# Roadmap

Milestones run in order; each ends with a build that works in game.

## Current status (0.2.0-beta.27)

The authoritative backlog and current priorities are the work order in
[issue #12](https://github.com/Romanica-MC/RomanicaClient/issues/12) (latest comment). Read it
before starting anything new. The milestone table that used to live here went stale on
2026-10-18 and is replaced by that pointer; the milestone sections below are kept as history.

- Client version: `0.2.0-beta.27` (`gradle.properties`).
- GitHub Actions were disabled by the owner on 2026-10-30. The local gate is now
  `scripts/local-check.sh` (build, DPAPI token-storage tests, client gametest suite).
- Module completeness is tracked in [alpine-parity.md](alpine-parity.md), regenerated from
  the real module registry with `python scripts/gen-parity.py`.
- Client rewrite planning (baseline/rename/subsystem map) is tracked in
  [client-rewrite-plan.md](client-rewrite-plan.md) (#292).

History note: PR #1 (titles HUD + handshake) landed on `main` together with its two review fixes
(NBT-codec handshake that would disconnect players, and the clipped titles HUD); branch
`review/pr-1` is kept for reference only — merge `main`, never that branch.

## Next tasks

Work strictly in the order given in [issue #12](https://github.com/Romanica-MC/RomanicaClient/issues/12).
That issue is the single authoritative backlog; do not maintain a second task list here, where
it goes stale. The numbered list that used to live here (status as of 2026-10-20) is removed
for that reason.


## M0: Fork baseline

- Fork AxolotlClient `dev` (3.2.3-alpha.1), build only `common` + `latest` (26.3).
- Publish on GitHub under LGPL-3.0 with these plan docs.
- Rebrand: mod name, icon, menu title, config folder, so it can run next to upstream AxolotlClient
  without clashing. Keep upstream credits and license headers.

## M1: Alpine-style menu and HUD editor

**Status:** menu shell done. Right Shift (and the title/pause menu button) opens `ImperiumMenuScreen`:
category sidebar, search, module cards with toggle and gear, Edit HUD / Profiles / All Settings. Cards are
built by `MenuEntries` from every HUD entry plus every config category. The gear (or a right-click) opens
the module's settings inline inside the menu, as an overlay panel over the card grid. HUD elements can
blur the world behind their background (`background_blur`).
Covered by the `ImperiumMenuGameTest` client gametest (`./gradlew :latest:runClientGameTest`).


- Full-screen menu on Right Shift: category sidebar, search, module cards with toggle and gear,
  per-module settings page, ImperiumMC (Roman) theme.
- Shared `HudStyle` block on every HUD module: background, brackets, corner radius, background blur,
  border, text colour and shadow, width/height, hide in F3, z-level.
- Profiles: named setting bundles with auto-switch per server, world and game version.
- HUD editor with snapping (extends Axolotl's `HudEditScreen` / `SnappingHelper`).

## M2: The user's 23 enabled modules

The **bold** rows in [alpine-parity.md](alpine-parity.md): CPS, FPS, TPS, compass, scoreboard,
boss bar, titles, info HUD, cooldowns, toggle sneak/sprint (+ status HUD), fullbright, environment,
chat settings, tab editor, nametag editor, waypoints, inventory search, scrollable tooltips,
factions, EnchantedMC boosts, EnchantedMC fishing (server-gated).

## M3: Performance layer

Built on top of Sodium/Lithium, not replacing them. Every shipped item below is measured by
`PerformanceBenchmarkGameTest` (`./gradlew :latest:runClientGameTest`): per feature it warms
100 frames, measures 300 frames with the feature OFF then ON using `Minecraft.getFrameTimeNs()`
(the debug-FPS source, via the per-frame `FrameTimeSampler` hook) with vsync off and the vanilla
framerate limit raised, and appends both phases to
`versions/latest/build/run/clientGameTest/benchmarks/performance-benchmarks.jsonl`. The numbers
are local truth from the dev machine (RTX 3060; the scenes run uncapped at ~800-2300 fps, whole
frames of 0.4-1.6 ms), not CI truth: at these frame rates run-to-run variance of roughly
±0.3 ms dominates anything small. The ON-phase asserts on per-feature counters prove each toggle
actually fires, and every phase asserts the expected frames arrived (rendering alive).
[performance-benchmarks.md](performance-benchmarks.md) lists every shipped performance
option with its benchmark scene, its proof-of-firing counter, the owner-run results
committed under `docs/benchmarks/`, and which options are deliberately not frame-benchmarked.

- HUD rendered at a capped rate (`hud_frame_limit`, 20-240 FPS, default 60, 0 = unlimited; issue #189). **Shipped** as a
  record/replay cache (`HudFrameCache`) rather than an offscreen texture: the GUI elements the
  HUD submits are immutable render-state snapshots, so cacheable entries re-RECORD into the
  `GuiRenderState` at most N times per second (frame-count pacing off the game's own frame-time
  source) and the recorded elements are re-submitted unchanged between records. Entries
  reporting `HudEntry.dynamicContent()` — every text readout (FPS, CPS, coordinates, timers),
  the minimap, keystrokes, the paperdoll — always render live and are never captured, so
  nothing dynamic can visibly freeze; the cacheable set is the event-driven item HUDs (armor,
  inventory, IP, icon). Measured (those four cached + FPS/CPS live, limit 30): avg frame
  0.835 -> 0.861 ms, i.e. **within noise on this machine**; across six runs the delta ranged
  -0.06..+0.37 ms with no consistent direction. The default was later raised to 60 FPS
  (issue #189); crosshair, hotbar, titles and open screens/editors always render live, and
  the option is still clamped to 20-240 FPS with 0 = unlimited. The -24% run came from a
  slower-clock pass of the same scene — the honest verdict is "no measurable gain locally".
- Frame limiter: none / minimised / unfocused / AFK, with background, AFK and long-AFK FPS caps.
  Replaces Dynamic FPS, which conflicts with a second limiter. **Shipped** as the `performance`
  category: `limiter`, `background_fps`, `afk_fps` + `afk_delay`, `long_afk_fps` + `long_afk_delay`.
  Hooks vanilla's `FramerateLimitTracker` (the same seam a limiter mod uses) so vanilla does the
  frame pacing; ours only ever lowers the limit, deferring to vanilla's inactivity throttle or the
  user's max FPS whenever that is stricter, and never applies during world loading or gametest runs.
  Issue #188 added the `AFK` mode (AFK tiers apply to a focused window too), `menu_fps`, and the
  minimized-window companions `skip_rendering_when_minimized`, `mute_sound_when_minimized` and
  `gc_when_minimized`; regaining window focus counts as activity.
- Mod detection and option ownership (issue #187, foundation): at client init the client
  snapshots whether Sodium, Lithium, EntityCulling, ImmediatelyFast, ModernFix, Sodium Extra,
  Iris and Dynamic FPS are loaded (mods cannot load mid-session) and maps each performance
  option to `Owned` or `HandledBy(mod)` from a declarative table of *genuine* duplicates only —
  complementary mechanisms (EntityCulling's occlusion culling vs the distance-based
  `hide_distant_entities`, ImmediatelyFast's draw batching vs `hud_frame_limit`'s re-record
  cache) stay owned. Today's only genuine duplicate is the frame limiter family vs Dynamic
  FPS: with it loaded, `limiter` reads OFF (force-off with a handled-by tooltip reason, chosen
  value kept) so the two limiters never fight — the fix for the two-limiter note below — and
  the FPS caps stay inert; Iris exposes `isIrisLoaded` plus a queryable `shadersActive` flag
  (default false) for dependent options.
- Cheap render-hide toggles. **Shipped:** `disable_tnt_flash` (primed TNT stays visible, only the
  white blink goes), `hide_lightning_bolts`, `hide_hoppers` (dropped hopper items + hopper
  minecarts — placed hopper blocks are chunk-meshed in 26.3 with no per-frame renderer, so the
  block form needs the chunk-compile work below), `hide_distant_entities` + `entity_render_distance`
  (horizontal distance from the camera; the camera entity and whatever the player rides are exempt).
  All gate `LevelExtractor.isEntityVisible` / `TntRenderer.submit`, so hidden entities skip render
  state extraction entirely.
- Render-distance limits for sign text and floating name tags. **Shipped** as
  `text_render_distance` (0-128 blocks, default 0 = vanilla): sign lettering
  (`AbstractSignRenderer.submitSignText`, distance from the block-entity pose translation) and all
  entity name tags including armour-stand holograms (`EntityRenderer.submitNameDisplay`, off
  `distanceToCameraSq`) are skipped beyond the limit; the sign wood and the entities themselves
  keep rendering. Measured (14 signs + 14 named armour stands at 22-40 blocks, limit 16): avg
  frame 1.190 -> 0.656 ms (**-45%, +684 fps**; repeat runs saved 0.35-0.65 ms). The clearest
  win of the tail.
- Cannon mode: minimal TNT rendering. **Shipped** as `disable_tnt_expansion`: the final-second
  swell scale in `TntRenderer.submit` is forced to 1 so primed TNT keeps its normal size (the
  entity stays fully visible), composing with `disable_tnt_flash`. Measured (24 long-fuse primed
  TNT): avg frame 0.710 -> 0.579 ms — within the machine noise, as expected for a visual toggle
  whose wrapped call only runs during the final fuse second; the swell-suppression counter
  proves the path fires on a short-fuse TNT.
- Spawner and enchanting-table simplification. **Shipped:** `optimize_spawners` skips the spinning
  display entity entirely — both `BaseSpawner.getOrCreateDisplayEntity` and the
  `TrialSpawnerRenderer.extractSpawnerData` extraction it feeds (vanilla monster spawners only;
  the cage is chunk-meshed and stays) — and `disable_enchant_table_books` cancels the
  enchanting-table BER submit (that BER is only the floating book; the table block itself is
  chunk-meshed). Measured: spawners avg frame 0.426 -> 0.509 ms (**no measurable gain** at 16
  spawners — the per-spawner extraction is too cheap to see locally); enchanting books avg frame
  0.945 -> 0.847 ms (-10%; an earlier run measured -24%), a real but noisy win for book-heavy
  scenes.
- Chest simplification. **Shipped as a visual approximation (issue #191):** in 26.3 the entire
  chest is a per-frame BER model submit (no static chest mesh exists), so `optimize_chests`
  forces the lid shut pose until the chest is fully open (normal, trapped and ender chests). It
  still runs the BER and saves no measurable frame time; the tooltip says so.
- Entity optimizations (issue #190): `hide_holograms`, `hologram_render_distance`,
  `optimize_holograms`, `hide_mobs`, `mob_render_distance`, `hide_mob_nametags`,
  `disable_upside_down_checks`, `optimize_display_name` (formatted name-tag cache) and
  `optimize_entity_collisions` (client-side entity-vs-entity collision skip).
- Block and block-entity optimizations (issue #191): `hide_sign_text`,
  `hide_off_screen_sign_text`, `disable_sign_text_glow`, `disable_sign_text_outline`,
  `sign_render_distance`, `optimize_chests`, `hide_water`, `hide_lava`, and placed hopper
  blocks through `hide_hoppers` (chunk-compiled; toggling water/lava re-meshes, hopper blocks
  leave on the next chunk rebuild).
- TNT/falling-block minimal rendering (issue #192): `hide_tnt`, `hide_sand` (all falling
  blocks) and `minimal` (a plain flat-coloured cube via custom geometry; visual only).
- Game improvements (issue #9, #4 section 9): `no_fog`, `render_advancements`, `render_toasts`,
  `disable_font_shadows` and `disable_open_gl_errors` in the `performance` category.
  `no_fog` pushes every fog boundary to a sentinel distance at the tail of
  `FogRenderer.setupFog`; the toast toggles filter `ToastManager.addToast`;
  `disable_font_shadows` clears the drop-shadow flag in both `Font.prepareText` overloads;
  `disable_open_gl_errors` silences the `GlDebug.printDebugLog` log writer. The rules live
  in `PerformanceLayer` and are pinned by `PerformanceLayerTest`.
- Lazy chunk loading. **Open:** chunk-mesh work — 26.3 exposes no per-block visibility
  predicate that avoids forcing chunk rebuilds.

Each item gets a before/after FPS measurement on the same scene before it's merged.

## M4: Remaining Alpine modules

The other ~47 rows of the parity spec, in batches of simple text HUDs, render tweaks, then the large
ones (minimap, WorldEdit CUI, Spotify, emotes).

## M5: ImperiumMC integration

- Server handshake channel (`imperiumclient:hello`) declaring client version and feature flags.
- Server-gated features protocol ([server-gated-features.md](server-gated-features.md)).
- Native rendering of ImperiumMC cosmetics, rank/Denarius HUD, story-state HUD, NPC (mannequin) safe
  rendering.
- Plugin side lives in the ImperiumMC plugin repo.

## M6: Launcher

Imperium Launcher, forked from HeliosLauncher. See [launcher-plan.md](launcher-plan.md).

## Known compatibility notes

From running Alpine 1.8.0-snapshot alongside Fabulously Optimized:

- Two frame limiters (Alpine + Dynamic FPS) fight over the vanilla inactivity option.
- Screenshot mixins from two mods (Alpine + renice-shot) break `Screenshot` class transformation.
- No Chat Reports checks signing keys once at startup. A client that swaps the session later must
  re-run that check, or secure-chat servers disable chat.
- Avatar renderers also draw `ClientMannequin`; never cast an avatar's entity to a player type unchecked.
