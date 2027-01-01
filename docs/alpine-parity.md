# Alpine parity spec

Imperium Client targets feature and UX parity with Alpine Client 1.8.0 (26.3), rebuilt on the
AxolotlClient codebase. Alpine's code and art are proprietary; this document records *behaviour and
settings* as observed in its config, and every feature here is implemented independently.

Source: the user's Alpine `profiles.json` (70 modules). Full per-module settings: [module-settings.md](module-settings.md). **Bold** = enabled in the user's profile, built first.

## Shared HUD settings

Almost every HUD module in Alpine carries the same style block. Implement once in a shared
`HudStyle` and attach it to every text HUD:

`draw_background`, `brackets`, `background_color`, `corner_radius`, `blur_radius`, `draw_border`,
`border_color`, `border_thickness`, `text_color`, `text_shadow`, `width`, `height`, `hide_in_debug`,
`position` (anchor + offset), `z_level`.

Axolotl's `BoxHudEntry`/`TextHudEntry`/`SimpleTextHudEntry` already cover background, outline, corner
rounding, padding, brackets (now via the label wrap style), minimum width/height, text colour, shadow,
justification and positioning.
M1 added border thickness (`hud.outline_width`), hide in F3 (`hud.hide_in_debug`) and z-level (`hud.z_level`).
~~Still missing: background blur~~ (shipped wave 6 per `roadmap.md` M1 — the two docs disagreed; verified 2026-10-24, regenerate this status column from the module registry).

Text rows are shared too (issue #196): `<Label>: <value>` by default, with the label position
(`simple_text_hud.label_position`: before/after/hidden) and label wrap style
(`simple_text_hud.label_wrap`: colon/brackets/dash/none) configurable per entry, the label drawn
in its own (muted) colour and the value in the entry's text colour. The formatted row (parts and
measured width) is cached per (label, value) and rebuilt only when either changes; a language
reload clears the cache.

## Client options (Alpine "client" module)

Menu key, menu scale, menu theme, menu/HUD frame limits, tooltip position, frame limiter
(`NONE`/`MINIMIZED`/`UNFOCUSED`/`AFK` with background/AFK/long-AFK FPS and delays), no fog, minimal view
bob, fire/shield height, pumpkin/spyglass/frost opacity, toggles for advancement and toast rendering,
plus the performance group: hologram/mob/sign render distances and hiding, lazy chunk loading,
chunk update limit, hopper/water/lava hiding, chest/spawner optimisation, enchant table book,
display-name optimisation, lightning, cannon (TNT/sand) minimal rendering, font shadow toggle,
model stitching fix, culling fix.

## Module map

Status: ✅ exists in Axolotl (needs Alpine-style settings), 🟡 partial, ❌ build new, 🔒 server-gated,
? mapping not verifiable from the code.

The status column of this table is generated — run `python scripts/gen-parity.py` after changing
the module registry instead of editing statuses by hand. The generator walks the real registry
(`AxolotlClient.addBuiltinModules`, the common `registerModule` list and both `HudManager` add
lists), flips open rows whose subject is registered, and marks rows it cannot verify with `?` plus
an HTML comment. `gen:` comments flag rows worth a human look; they are regenerated, not prose.

| Alpine module | Axolotl equivalent | Status |
|---|---|---|
| **cps** | CPSHud | ✅ add right-click toggle |
| **fps** | FPSHud | ✅ |
| **tps** | TPSHud | ✅ adaptive colour tiers, configurable per-tier colours (M6) |
| **compass** | CompassHud | ✅ waypoint markers, direction arrow, yaw degrees (M2) |
| **scoreboard** | ScoreboardHud | ✅ server-HUD-safety, score toggle (M2) |
| **boss_bar** | BossBarHud | ✅ add health/text toggles |
| **titles** | TitleHud (PR #1, merged on `main`) | 🟡 merged on `main` (`b1e35f933`); re-review Alpine parity <!-- gen: TitleHud registered; re-review partial note --> |
| **info_hud** | InfoHud | ✅ configurable multi-line info lines: coords/facing/biome/fps/time/day/playtime (M2) plus title line, brace style and header colour (M6) |
| **cooldowns** | — | ✅ <!-- gen: CooldownsHud registered --> |
| **toggle_sneak_sprint** (+ status HUD) | ToggleSprintHud | ✅ double-tap sneak toggle (window ms), fly boost via sprint key while flying, fly_boost_hold (boost without hold), vertical_boost (climb/sink impulse via LocalPlayer), fly_while_swimming (boosted swim movement) |
| **fullbright** | `fullBright` option | ✅ add keybind toggle |
| **environment** | `timeChanger` option | ✅ fixed time, weather state/intensity override, time multiplier |
| **chat_settings** | ChatHudMixin + ChatScreenMixin (`chatSettings` category) | ✅ background toggle, smooth chat (200 ms default), timestamps (all 4 formats), persistent chat, hover highlight, peek, screenshot keybind/button (file + clipboard + toast), copy context menu (plain/`§`/image), chat algebra (`=expr` hint, Tab inserts, Enter never sends the expression), IGN highlight/ping (independent; ping sound + volume selectable; own messages never ping), empty filter — audited against issue #8 |
| chat_settings/compact_chat | `compactChat` option | ✅ stack duplicate messages as ` (xN)`, time-window/ignore-blank/ignore-line-breaks, visible-text comparison |
| **tab_editor** | — | ❌ numeric ping + self highlight pre-exist in PlayerTabOverlayHud; group highlight built (M6) from legion member names (API `members` + optional channel `members` array via LegionStateRegistry) |
| **nametag_editor** | `nametagOptions` | ✅ own nametag, shadow, background (none/translucent/opaque), scale; client icon via existing badges |
| **waypoints** | WaypointsHud + WaypointManager | 🟡 per-dimension waypoints, death points (limit/max/colour, M6), add keybind (B), list screen; on-screen arrows not 3D tracers (no projection math in codebase) <!-- gen: WaypointsHud registered; re-review partial note --> |
| **inventory_tweaks/inventory_search** | InventorySearch | ✅ search bar with slot highlight |
| **inventory_tweaks/scrollable_tooltips** | ScrollableTooltips | ✅ smooth scroll (eased offsets), activation key (none/shift/control/alt) |
| inventory_tweaks | InventoryTweaks | ✅ hide potion effects (`hide_vanilla_potion_hud`, HUD corner + inventory panel), keep centred (`keep_centered`, panel suppressed + leftPos recompute), compact item counts (1.2k) |
| **factions** (+ breadcrumbs, cannon_playback, cannon_view, explosion_boxes, patchcrumbs, status HUD) | Legions tooling: LegionHud + LegionStateRegistry, BreadcrumbsHud + BreadcrumbManager, ExplosionBoxes | 🟡 reimplemented for ImperiumMC Legions (docs/legions-tooling.md): status HUD shell (waits on `imperiumclient:legion` channel), breadcrumbs with age/auto-expire, explosion boxes; cannon_view/cannon_playback built (M5: `CannonTrajectory` — vanilla-accurate TNT arc while holding TNT + live primed-TNT prediction, blast box at the landing site; frame-stepped playback wired with keybinds, ghost markers and cached HUD line), patchcrumbs ride the breadcrumb mechanism once sieges exist <!-- gen: BreadcrumbsHud, CannonTrajectory, ExplosionBoxes, LegionHud registered; re-review partial note --> |
| **enchantedmc** / boosts | BoostsHud + BoostRegistry | 🟡 HUD shell (registry waits on the server boost channel) <!-- gen: BoostsHud registered; re-review partial note --> |
| **enchantedmc/fishing** | AutoFish | ✅ server-gated (`auto_fish`) |
| enchantedmc/clicking | AutoClick | ✅ server-gated (`auto_click`) |
| zoom | Zoom | ✅ scroll, cinematic, smooth, sensitivity, 1.5-50x divisor range, zoomSmoothDuration (250 ms default), zoomHideHand |
| keystrokes | KeystrokeHud | ✅ display_space, full_space (filled bar), display_mouse_buttons, display_cps, key_size (default grid unit) |
| armor_status | ArmorHud | ✅ durability formats (number/max/percent/bars) and colours incl. gradient (start/end + bar base), display_name + name_color, low_effect tint with threshold |
| potion_status | PotionsHud | ✅ blink/collapsed/dynamic colour, show_icon (text-only override), display_vanilla (keep the vanilla effect HUD) |
| coordinates | CoordsHud | ✅ biome, cardinal, direction colour, axis-label toggle, dynamic biome colour (stable per-biome hue), middle-click pick-block announcement (chat + clipboard) |
| block_coordinates | — | ✅ <!-- gen: BlockCoordinatesHud registered --> |
| ping, memory, speed, reach_display, combo_count, pack_display, server_display | PingHud, MemoryHud, SpeedHud, ReachHud, ComboHud, PackDisplayHud, IPHud | ✅ |
| clock, day_counter | IRLTimeHud, DayCounterHud | ✅ |
| playtime, stopwatch, entity_count, potion_count, obsidian_count | — | ✅ <!-- gen: EntityCountHud, ObsidianCountHud, PlaytimeHud, PotionCountHud, StopwatchHud registered --> |
| crosshair | CrosshairHud | ✅ friendly/enemy dynamic colour (M6): dynamic_color gate + friendly colour on allied targets |
| block_overlay | block outline options | ✅ highlight fill mode, voxels (VoxelShape) mode, target-change fade, chroma colours |
| hit_color | `hitColor` option | ✅ armour toggle, trim toggle (`hit_color_on_trims` — the trim submitModel in EquipmentLayerRenderer) |
| tnt_timer | TntTime | ✅ fuse colour stages, configurable thresholds (early 2 s / critical 1 s defaults) |
| particles | Particles | ✅ disabled list, crit/sharpness multipliers |
| perspective_mod | Freelook | ✅ hold mode, invert pitch, smooth |
| snap_look | SnapLook | ✅ hold + toggle modes, composes with Freelook, smooth_transition with animation_duration (cosine ease in/out, interruption-safe) |
| minimap | MinimapHud (M3) | 🟡 chunk-colour square/circle map, north-lock/follow-camera rotation, zoom, waypoint dots; fullscreen map view built (M5: `FullscreenMap`/`FullscreenMapScreen` — M keybind, shared sampler at coarser zoom, drag pan, scroll zoom, waypoint dots + labels) <!-- gen: MinimapHud registered; re-review partial note --> |
| hurt_cam | `hurt_cam` option (M3) | ✅ FULL/SUBTLE (30%)/OFF enum replacing `noHurtCam` (V11 config migration), composes with the vanilla damage-tilt accessibility slider, `tilt_scale` (0-2) for FULL mode |
| low_hp_tint | `lowHpTint` options (M3) | ✅ vignette-texture or flat tint, linear ramp from threshold (default 6 hp) to 1 hp, colour alpha = peak intensity, adaptive_opacity gate + min_opacity floor |
| clear_water | `clear_water` option (M3) | ✅ water fog start/end pushed to the render distance in `WaterFogEnvironment`, disable_liquid_fov (Camera fluid-FOV lerp skipped), overlay_transparency (underwater overlay alpha, 10 = vanilla), disable_lava_fog + lava_overlay_transparency |
| farming | `farming` options (M3) | ✅ crop growth stage as "3/8" text or progress bar near the crosshair, optional hoe-only mode (hoes are data-driven in 26.3, detected by vanilla `*_hoe` ids), "Kept the bottom block" toast on bottom-block veto |
| chunk_borders | `chunkBorders` options (M3) | ✅ world-space gizmo lines (the vanilla F3+G path): current chunk 16x16 outline plus optional 512-block region outline, configurable colours and line thickness, toggle keybind, radius 1-8, mode (horizontal/vertical/both), y_offset, lock_y, see_through |
| worldedit_cui | WorldEditCui module | ✅ `worldedit:cui` protocol client (cuboid + ellipsoid), gizmo-rendered grid, convex selections parsed; server guide: docs/wecui-server.md |
| spotify_state | NowPlayingHud (W5-B) | 🟡 registry shell + best-effort Spotify desktop local-endpoint poller (default off, loopback only, no OAuth); display_timestamp (elapsed/total) and scrolling track name (marquee, configurable speed); docs/media-and-emotes.md <!-- gen: NowPlayingHud registered; re-review partial note --> |
| discord_rpc | DiscordRPC | 🟡 server IP toggle <!-- gen: DiscordRPC registered; re-review partial note --> |
| emotes | Emote wheel (W5-A) | 🟡 full client shell: carved radial wheel, 8 config slots, 4 built-ins, dispatcher seam; animation + broadcast wait on the `imperiumclient:cosmetics` channel |
| — (HUD entries beyond Alpine's audited list) | ActionBarHud, ArrowHud, CannonPlaybackHud, DebugCountersHud, HotbarHud, IconHud, InventoryHud, ItemUpdateHud, MouseMovementHud, PlayerCountHud, PlayerHud, SubtitlesHudHud, XPHud | ✅ HUD entries with no Alpine counterpart to audit, styled by the shared HUD style block |
| motion_blur | MotionBlur | ✅ ; auto-skipped when Iris shaders are in use |
| — (client modules beyond Alpine's audited list) | APIOptions, Auth, AutoArmor, AutoEat, AutoReconnect, AutoTool, AutoWalk, BeaconBeam, BetterTabCompat, ChatPersistence, ClickInputTracker, Hitboxes, HudBlur, HudManager, HypixelMods, Macros, QuickPhrases, ScreenshotUtils | ✅ client-side modules with no Alpine counterpart to audit; settings live in the menu search |

## Menu

Alpine-style layout: full-screen overlay on the menu key (default Right Shift), category sidebar, module
search, module cards with an enable toggle and a gear that opens the settings page, profile switcher
(Alpine profiles: named, auto-switch per server/world/version), and a "HUD editor" button that
drops into drag-and-snap positioning. Theme: Roman/ImperiumMC palette, not Alpine's art.
