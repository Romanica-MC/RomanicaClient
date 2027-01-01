# Stage D performance benchmarks (#210)

Stage D of the independence roadmap ("performance work measured by benchmarks before and
after") and the M3 performance layer in [roadmap.md](roadmap.md). This page is the
measurement record: the method, how to run and commit a benchmark, which shipped
performance option each benchmark scene covers and which counter proves the ON phase fired.

**Agents never launch the client or measure FPS** (AGENTS.md). The numbers come from an
owner run on real hardware; CI's software renderer makes FPS meaningless. The committed
results file is therefore always an owner run, never an agent estimate.

## Method

`PerformanceBenchmarkGameTest` (opt-in subset, never a release gate) creates a singleplayer
world per scene, turns vsync off and raises the vanilla framerate limit to 260, warms
`100` frames, then measures `300` frames with the feature **OFF** and again with it **ON**,
using `Minecraft.getFrameTimeNs()` through the `FrameTimeSampler` hook (the debug-FPS
source). Every scene is built on its own 91x91 platform so the OFF and ON phases see the
same geometry. Each ON phase asserts the feature's counter in `PerformanceStats` advanced
(or the HUD cache served frames), and every phase asserts the frames actually arrived.
Results are appended as one JSON object per feature to
`versions/latest/build/run/clientGameTest/benchmarks/performance-benchmarks.jsonl`.

Run it (local machine with a real GPU):

```
./gradlew :latest:runClientGameTest -Pimperium.benchmarkGametests
```

Commit the run:

```
copy versions\latest\build\run\clientGameTest\benchmarks\performance-benchmarks.jsonl
     docs\benchmarks\performance-benchmarks.jsonl
python scripts/performance_benchmarks_report.py docs/benchmarks/performance-benchmarks.jsonl
```

The committed `docs/benchmarks/performance-benchmarks.jsonl` holds the owner-run results;
`scripts/performance_benchmarks_report.py` renders them as a Markdown table and fails on a
malformed or empty file. Run-to-run variance at these frame rates (0.4-1.6 ms frames) is
roughly ±0.3 ms, so a delta inside that band is "no measurable gain", not a win.

## Coverage

Every performance option shipped for M3 (#188-#192) and whether its path is measured and
proven:

| Feature | Benchmark scene | Counter proving the ON phase | Status |
| --- | --- | --- | --- |
| `hud_frame_limit` | 4 cacheable item HUDs + FPS/CPS live @ 30 Hz | `HudFrameCache` records/replays | measured (owner run, see below) |
| `text_render_distance` | 14 signs + 14 named armor stands at 22-40 blocks, limit 16 | `signTextSkipped`, `nameTagsSkipped` | measured (-45%) |
| `disable_tnt_expansion` | 24 long-fuse primed TNT | `tntSwellSuppressed` | measured (within noise) |
| `optimize_spawners` | 16 monster spawners in an 8-block ring | `spawnerEntitiesSkipped` | measured (no measurable gain) |
| `disable_enchant_table_books` | 16 enchanting tables, books open | `enchantBooksSkipped` | measured (-10%) |
| `disable_tnt_flash` | 24 long-fuse TNT + 24 falling sand, NoGravity | `tntFlashDisabled` | benchmarked, awaiting owner run |
| `hide_tnt` | 24 long-fuse TNT + 24 falling sand, NoGravity | `tntHidden` | benchmarked, awaiting owner run |
| `hide_sand` | 24 long-fuse TNT + 24 falling sand, NoGravity | `fallingBlockHidden` | benchmarked, awaiting owner run |
| `minimal` | 24 long-fuse TNT + 24 falling sand, NoGravity | `tntMinimal`, `fallingBlockMinimal` | benchmarked, awaiting owner run |
| `hide_hoppers` (dropped items + minecarts) | 16 hopper items + 16 hopper minecarts | `hopperEntitiesHidden` | benchmarked, awaiting owner run |
| `hide_distant_entities` + `entity_render_distance` | 24 cows at 22-40 blocks, limit 16 | `distantEntitiesHidden` | benchmarked, awaiting owner run |
| `hide_holograms` | 24 named armor stands at 22-40 blocks | `hologramsHidden` | benchmarked, awaiting owner run |
| `hologram_render_distance` | 24 named armor stands at 22-40 blocks, limit 16 | `hologramsDistanceHidden` | benchmarked, awaiting owner run |
| `optimize_holograms` | 24 named armor stands at 22-40 blocks | `hologramBodiesOptimized` | benchmarked, awaiting owner run |
| `hide_mobs` | 24 named Dinnerbone cows at 22-40 blocks | `mobsHidden` | benchmarked, awaiting owner run |
| `mob_render_distance` | 24 cows at 22-40 blocks, limit 16 | `mobsDistanceHidden` | benchmarked, awaiting owner run |
| `hide_mob_nametags` | 24 named cows at 22-40 blocks | `mobNameTagsHidden` | benchmarked, awaiting owner run |
| `disable_upside_down_checks` | 24 named Dinnerbone cows | `upsideDownChecksSkipped` | benchmarked, awaiting owner run |
| `optimize_display_name` | 24 named cows | `displayNameCacheHits` | benchmarked, awaiting owner run |
| `optimize_entity_collisions` | 24 cows ticking client-side | `entityCollisionsSkipped` | benchmarked, awaiting owner run |
| `hide_sign_text` | 24 glowing signs at 22-40 blocks | `signTextHidden` | benchmarked, awaiting owner run |
| `hide_off_screen_sign_text` | 24 glowing signs ringing the player | `signTextOffScreenSkipped` | benchmarked, awaiting owner run |
| `disable_sign_text_glow` | 24 glowing signs at 22-40 blocks | `signTextGlowDisabled` | benchmarked, awaiting owner run |
| `disable_sign_text_outline` | 24 glowing signs + one sign targeted in front of the player | `signTextOutlineDisabled` | benchmarked, awaiting owner run |
| `sign_render_distance` | 24 glowing signs at 22-40 blocks, limit 16 | `signTextSkipped` | benchmarked, awaiting owner run |

Hot-spot scenes (not a feature toggle; bound the mod's own cost): `minimap_hud`,
`hud_tree`, `menu_screen`, `chat_hud`.

### Not frame-benchmarked, and why

| Feature | Counter | Why there is no OFF/ON frame benchmark |
| --- | --- | --- |
| `limiter`, `background_fps`, `afk_fps`, `afk_delay`, `long_afk_fps`, `long_afk_delay`, `menu_fps`, `skip_rendering_when_minimized`, `mute_sound_when_minimized`, `gc_when_minimized` | — | Frame pacing caps, not frame-time reductions: they deliberately lower FPS. Covered by `PerformanceLimiterTest` (state machine) and the `PerformanceGameTest` limiter checks. |
| `hide_lightning_bolts` | `lightningBoltsHidden` | A vanilla lightning bolt lives 2 ticks, too short to hold 400 measured frames. The same visibility gate as `hide_hoppers` / `hide_distant_entities` is benchmarked above. |
| `hide_water`, `hide_lava`, `hide_hoppers` (placed hopper blocks) | `waterSkipped`, `lavaSkipped`, `hopperBlockSkipped` | Chunk-mesh work: the skip happens on the chunk-build worker threads at compile time and toggling re-meshes the world. Counted in the functional path; not a per-frame render delta the frame harness can isolate. |
| `optimize_chests` | `chestStaticPose` | Visual approximation (closed-lid pose until fully open); the chest still submits every frame, so no gain is claimed and none is measurable here. |

## Recorded results

Transcribed from the owner runs documented in [roadmap.md](roadmap.md) M3 (average frame
time only; p95/max were not recorded for those runs) and committed in
`docs/benchmarks/performance-benchmarks.jsonl` for the report script:

| Feature | Scene | OFF avg (ms) | ON avg (ms) | OFF fps | ON fps | Delta fps | Delta % |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| hud_frame_limit | cacheable=armor,inventory,ip,icon + live=fps,cps @30Hz | 0.835 | 0.861 | 1197.6 | 1161.4 | -36.2 | -3.0 |
| text_render_distance | 14 signs + 14 named armor stands at 22-40 blocks, limit 16 | 1.190 | 0.656 | 840.3 | 1524.4 | 684.1 | 81.4 |
| disable_tnt_expansion | 24 primed TNT, fuse 160 | 0.710 | 0.579 | 1408.5 | 1727.1 | 318.7 | 22.6 |
| optimize_spawners | 16 monster spawners in an 8-block ring | 0.426 | 0.509 | 2347.4 | 1964.6 | -382.8 | -16.3 |
| disable_enchant_table_books | 16 enchanting tables, books open | 0.945 | 0.847 | 1058.2 | 1180.6 | 122.4 | 11.6 |

Verdicts follow [roadmap.md](roadmap.md) M3: `hud_frame_limit` and `disable_tnt_expansion`
are within machine noise, `optimize_spawners` showed no measurable gain, `text_render_distance`
is the clear win and `disable_enchant_table_books` a real but noisy one. The remaining
rows in the coverage table still need an owner run; no gain is claimed for them until the
JSONL contains that run.
