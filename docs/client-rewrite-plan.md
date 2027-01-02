# Client rewrite plan (#292)

Planning document for [Romanica-MC/RomanicaClient#292](https://github.com/Romanica-MC/RomanicaClient/issues/292) ("Client rewrite plan: baseline, rename, replace subsystems"). Grounded in the current `main` source (this branch was created from `origin/main`). This is a plan only: no code rename, no subsystem replacement, and no Minecraft/gametest run was performed for this doc.

Related issues (open, on hold per labels/comments): [#207](https://github.com/Romanica-MC/RomanicaClient/issues/207) Stage B rename/migration, [#208](https://github.com/Romanica-MC/RomanicaClient/issues/208) Stage C subsystem replacement, [#210](https://github.com/Romanica-MC/RomanicaClient/issues/210) Stage D measured performance work. #207/#208/#210 reference `docs/independence-roadmap.md`, but that file is not present on `main` (it exists in git history, e.g. commit `1f413b95b`, not in the current tree).

## 1. Current baseline (measured / known)

### Performance measurement harness (M3 method)

- Benchmark harness: `versions/latest/src/test/java/io/github/axolotlclient/PerformanceBenchmarkGameTest.java` (`FabricClientGameTest`). It is opt-in only (`-Dimperiumclient.gametest.subset=benchmark`, gated by `ImperiumGametestSubsets.benchmark()`); not a release gate.
- Method (matches `docs/roadmap.md` M3): create singleplayer world, wait for chunks, settle 100 ticks, disable vsync and raise framerate limit (`260`), then per feature warm `100` frames and measure `300` frames OFF then ON using `Minecraft.getFrameTimeNs()` via `FrameTimeSampler` (`versions/latest/src/main/kotlin/io/github/axolotlclient/util/FrameTimeSampler.kt`, sampled from `versions/latest/src/main/kotlin/io/github/axolotlclient/mixin/GameRendererMixin.kt`).
- Output: JSONL written to `benchmarks/performance-benchmarks.jsonl` under the gametest run directory (`FabricLoader.getInstance().getGameDir().resolve(...)`); file is deleted/recreated per run. No benchmark JSONL is committed in the repo.
- Evidence built into the test: each ON phase asserts the feature path fired (`PerformanceStats` counters / `HudFrameCache` evidence) and that expected frames arrived.

### Known measured/recorded status (from repo docs, not re-measured here)

`docs/roadmap.md` ("M3: Performance layer") records the shipped/known state:

- `hud_frame_limit`: record/replay HUD cache (`common`/`latest` `HudFrameCache` / `HudManager` wiring; `versions/latest/src/main/kotlin/io/github/axolotlclient/util/HudFrameCache.kt`, `versions/latest/src/main/kotlin/io/github/axolotlclient/modules/hud/HudManager.kt`). Default off. Roadmap notes local measurements were within noise on the dev machine (example: avg frame `0.835 -> 0.861 ms`, delta ranged `-0.06..+0.37 ms` across runs; one slower-clock pass showed a larger gain). Treat as locally measured but not a stable win claim.
- `text_render_distance`: shipped; roadmap records a local measured win in its test scene (`1.190 -> 0.656 ms`, `-45%`, repeat runs saved `0.35-0.65 ms`).
- Frame limiter / cheap render-hide toggles / other M3 items: listed as shipped in `docs/roadmap.md` with per-feature counters asserted by `PerformanceBenchmarkGameTest`.
- Open M3 chunk-level items (per roadmap): hopper *block* hiding + lazy chunk loading; chest simplification (no honest win).

### Baseline gaps to close before/with #292 work

- No committed "same scene, client OFF vs ON" baseline artifact in repo; roadmap carries narrative measurements only.
- No dedicated baseline doc for machine/scene/settings. #292 Step 1 requires frame time, memory and CPU with and without the client, same scene (#22) before later steps are compared.
- `PerformanceBenchmarkGameTest` measures feature OFF/ON deltas in-client; it is not the same as "with vs without the mod/client" baseline.

## 2. Rename / migration status (#207)

### Current identity (verified)

| Area | Current value | Evidence |
|---|---|---|
| Java/Kotlin package root | `io.github.axolotlclient` (still upstream root) | `common/src/main/kotlin/io/github/axolotlclient/...`, `versions/latest/src/main/java/io/github/axolotlclient/...`, `versions/latest/src/main/kotlin/io/github/axolotlclient/...` |
| Latest mod id | `imperiumclient` | `versions/latest/src/main/resources/fabric.mod.json` (`"id": "imperiumclient"`) |
| Latest mod name/icon | `Romanica Client`, icon `assets/imperiumclient/icon.png` | `versions/latest/src/main/resources/fabric.mod.json` |
| Common mod id | `axolotlclient-common` | `common/src/main/resources/fabric.mod.json` |
| Provides / compat | provides `axolotlclient` | `versions/latest/src/main/resources/fabric.mod.json` |
| `MODID` constant (asset namespace) | `"axolotlclient"` | `common/src/main/kotlin/io/github/axolotlclient/AxolotlClientCommon.kt` (`MODID`, `BADGE_PATH`) |
| Config dir constant | `"imperiumclient"` (separate from MODID) | `common/src/main/kotlin/io/github/axolotlclient/AxolotlClientCommon.kt` (`CONFIG_DIR`) |
| Maven group / archives | group `io.github.axolotlclient`, archives `RomanicaClient` | `gradle.properties` |
| Access widener | `axolotlclient.classtweaker` | `versions/latest/src/main/resources/axolotlclient.classtweaker`, referenced by latest `fabric.mod.json` |
| Mixin configs | `axolotlclient.mixins.json`, `axolotlclient-bridge.mixins.json`, `axolotlclient.e4mc.mixins.json`, `imperiumclient-enforcement.mixins.json` | `versions/latest/src/main/resources/` and latest `fabric.mod.json` |
| Mixins package | `io.github.axolotlclient.mixin` / `io.github.axolotlclient.bridge.mixin` (Java) | `versions/latest/src/main/java/io/github/axolotlclient/mixin/`, `.../bridge/mixin/` |
| Entrypoints | `io.github.axolotlclient.AxolotlClient`, imperium package Kotlin entrypoints | `versions/latest/src/main/resources/fabric.mod.json` |
| Upstream config dependency | `io.github.axolotlclient:AxolotlClient-config` / `AxolotlClientConfig-common` | `common/build.gradle.kts`, `versions/latest/build.gradle.kts`, `gradle.properties` (`config=3.1.16`) |

### Naming already using Imperium/Romanica (partial)

- Config directory name is already `imperiumclient` (`AxolotlClientCommon.CONFIG_DIR`); config path resolves under `config/imperiumclient/`.
- Latest mod id/name/branding are Imperium/Romanica (`imperiumclient`, "Romanica Client").
- `io.github.axolotlclient.imperium.*` package exists on latest for Romanica-specific features (menu/theme/changelog/enforcement/media/online/waypoints integration points, etc.).
- Some HUD/resource IDs use `imperiumclient` namespace (e.g. stopwatch/playtime/potion/obsidian HUD IDs in `common/.../modules/hud/gui/hud/simple/*Hud.kt`).
- User-visible/docs branding is Romanica in README/docs/gradle archives name.

### Still AxolotlClient-named (needs #207-style migration/rename planning)

- Package/root namespace: `io.github.axolotlclient` across common and latest (Java + Kotlin).
- `MODID`/asset namespace constant is `axolotlclient` (`AxolotlClientCommon.MODID`); most assets/lang paths are under `assets/axolotlclient/`.
- Common mod id is `axolotlclient-common`; latest provides `axolotlclient`.
- Mixin config filenames and access widener filename keep `axolotlclient` name.
- Build coordinates keep `io.github.axolotlclient` group; upstream config artifact name remains AxolotlClient-config.
- Class/type names still use AxolotlClient prefix (`AxolotlClient`, `AxolotlClientCommon`, `AxolotlClientConfig`, `AxolotlClientConfigManager`, etc.).
- Mixed brand segments remain (`imperium` package/name segments inside axolotlclient root).

### Config / waypoint migration (current behavior)

- Config manager: `VersionedJsonConfigManager` with schema migrations `V2`-`V11` (`common/src/main/kotlin/io/github/axolotlclient/config/migration/ConfigMigration.kt`, `impl/V*Migration.kt`), config version `11`.
- Main config file: `axolotlclient.json` under the active profile path (`AxolotlClientCommon.mainConfigFile` / `Profiles.resolveProfileFile`).
- Legacy file move on init: if profile config missing, moves `config/imperiumclient/axolotlclient.json` (same dir, legacy filename/location) to the profile config path (`AxolotlClientCommon.initConfig`).
- Profile storage/migration: `common/src/main/kotlin/io/github/axolotlclient/config/profiles/Profiles.kt` stores profiles under `config/imperiumclient/profiles/...`; it can move old root files (`axolotlclient.json`, `custom_hud.json`, `keystrokes.json`) into the current profile.
- Waypoints: stored as config option `waypoints_data` (JSON string) in `versions/latest/src/main/kotlin/io/github/axolotlclient/modules/waypoints/WaypointManager.kt`; saved via `AxolotlClientCommon.saveConfig()`. No separate waypoint-file migration path was found.
- Gap for #207 as written: no migration found from old config directory name to a future renamed directory (e.g. `imperiumclient/` -> `romanicaclient/`) and no explicit "copy old dir on first run" logic. Current code only migrates within `CONFIG_DIR`.

## 3. Subsystem replacement map (#208, actionable slices)

#292 order (keep): 1 social API/RPC, 2 config framework, 3 HUD framework (#196), 4 menu shell (UI v4: #211/#213/#214), 5 feature modules, 6 bridge layer/mixins/entry points. Each PR should be one subsystem/slice with before/after evidence and no settings/waypoint loss.

| Order | Subsystem | Current owner files (main) | Dependency notes | Suggested PR slice / acceptance focus |
|---|---|---|---|---|
| 1 | Social API + RPC | `common/src/main/kotlin/io/github/axolotlclient/api/**` (HTTP/social API client), `common/src/main/kotlin/io/github/axolotlclient/modules/rpc/DiscordRPC.kt`, `common/.../modules/rpc/gameSdk/**`; API options in config; startup/shutdown hooks in `AxolotlClientCommon.kt` | Already partly disabled by product direction (see roadmap/issue notes); Discord SDK/native bits and HTTP API are separable. Removing API affects auth/chat/remote features if still referenced. | PR A: inventory & delete/disable dead social API surface; PR B: remove Discord RPC module + assets/hooks. Prove no startup regressions / no missing-class at join. |
| 2 | Config framework | `common/build.gradle.kts` + `versions/latest/build.gradle.kts` dep on `io.github.axolotlclient:AxolotlClient-config*`; `AxolotlClientConfig*`, `AxolotlClientConfigCommon.java`, config UI resources (`common/src/main/resources/assets/axolotlclientconfig/`), option usage across modules | Highest coupling: every module/HUD/profile migration depends on it. Replacing requires data model + UI + migration compatibility. | PR C: introduce thin config abstraction over existing impl; PR D+: migrate option registration/persistence; final PR: drop upstream config jar. Must preserve profile files and schema migration behavior. |
| 3 | HUD framework (#196) | `common/src/main/kotlin/io/github/axolotlclient/modules/hud/**` (`HudManagerCommon`, entries/components), `versions/latest/src/main/kotlin/io/github/axolotlclient/modules/hud/HudManager.kt`, HUD edit/menu integration (`imperium/hud/*`, `imperium/menu/*`) | Depends on config/options and rendering bridge; many feature modules register HUD entries. | PR E: isolate HUD entry contract/render pipeline; PR F: replace editor/render core while keeping entry IDs/settings stable. Gametest for HUD render/edit path. |
| 4 | Menu shell (UI v4 #211/#213/#214) | `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/menu/**`, `imperium/theme/**`, menu hooks in `HudManager.openScreen()` and `AxolotlClient.kt`/screens | Blocked by config/HUD decisions to avoid rebuilding twice (per #292). Also touches branding/assets. | PR G: shell/navigation scaffold on chosen framework; PR H+: migrate module cards/settings pages. Include screenshots for changed UI. |
| 5 | Feature modules | `common/src/main/kotlin/io/github/axolotlclient/modules/**` (freelook, snaplook, zoom, tnttime, scrollableTooltips, particles, screenshotUtils, rpc, hypixel/mcci, etc.) and `versions/latest/src/main/kotlin/io/github/axolotlclient/modules/**` (hud impls, waypoints, minimap, etc.) | Many are small and parallel after framework contracts stabilize. Some are server-gated/imperium-specific. | One PR per module/group. Keep module IDs/config keys stable or add migration. Add/keep focused gametest or manual evidence per module. |
| 6 | Bridge/mixins/entry points | `common/src/main/kotlin/io/github/axolotlclient/bridge/**`, `versions/latest/src/main/java/io/github/axolotlclient/bridge/mixin/**`, `versions/latest/src/main/java/io/github/axolotlclient/mixin/**`, entrypoints `AxolotlClient.java/kt`, `AxolotlClientCommon.kt`, fabric.mod.json mixin/entrypoint wiring | Touches everything; version-specific and fragile. Mixin rules from AGENTS apply (`@Shadow` private, no real shadow initializers). | Final slices: move entrypoints, then bridge packages, then mixin configs/classes with minimal behavior change. Gametest join-world/no `Reported exception` for each risky slice. |

### Suggested first executable planning tickets (after this doc)

1. #292/#210 baseline capture ticket: define "same scene" for with/without-client baseline (F3 metrics + benchmark JSONL) and store evidence location (not committed binaries).
2. #207 rename inventory ticket: produce file-by-file rename/migration checklist (packages, mod ids, assets, mixin JSON, access widener, config dir migration `imperiumclient` -> `romanicaclient`, waypoint/profile carryover).
3. #208 tracker ticket: convert the table above into issue checklist with owners/dependencies and "before/after evidence" requirement per PR.

## 4. Related open PRs / branches (checked)

Open PRs relevant to #210/#292 area (no #207/#208/#292 PRs open):

- [#319](https://github.com/Romanica-MC/RomanicaClient/pull/319) `codeden/capy-romanicaclient-210-4373` — "test: benchmark every Stage D performance toggle with per-feature counters (#210)" (open). Overlaps #210 benchmark coverage; do not duplicate benchmark harness work.
- [#313](https://github.com/Romanica-MC/RomanicaClient/pull/313) — performance-layer options (#9), open.

Branches present locally/remotely that reference #207/#208/#210/#292 (not merged PRs): `codeden/207-config-dir-migration`, `codeden/capy-romanicaclient-210-4373`, `codeden/freebuff-romanicaclient-207-208-dae9`, `codeden/deepai-romanicaclient-199-207-208-4105`, `codeden/nemotron-romanicaclient-207-208-f9cf`, `codeden/beam-romanicaclient-208-210-211-b089`, `codeden/freebuff-romanicaclient-210-211-213-8bb9`, `codeden/profile-client-performance-baseline-*`, `codeden/beam-romanicaclient-292-12-23-ca88`, `codeden/freepi-romanicaclient-292-12-23-15f5`, `codeden/beam-romanicaclient-235-267-292-f605`, `codeden/beam-romanicaclient-277-292-76f5`. I did not evaluate their diffs for duplication beyond names; before implementing #207/#208/#210/#292, inspect these branches/PRs first.

## 5. Verified / Not verified

### Verified

- Repository identity/structure inspected locally: `gradle.properties`, `common/build.gradle.kts`, `versions/latest/build.gradle.kts`, `settings.gradle` presence, `common/src/main/kotlin`, `versions/latest/src/main/java` + `src/main/kotlin`.
- Current naming/status inspected from source: `AxolotlClientCommon.kt` (`MODID=axolotlclient`, `CONFIG_DIR=imperiumclient`), latest/common `fabric.mod.json`, mixin/access-widener resource names, package roots.
- Config migration/profile/waypoint storage inspected: `ConfigMigration.kt`, `Profiles.kt`, `WaypointManager.kt`.
- Performance harness/method inspected: `PerformanceBenchmarkGameTest.java`, `FrameTimeSampler.kt`, `HudFrameCache.kt`, `docs/roadmap.md` M3 section.
- Issue/PR/branch context inspected via `gh issue view` (#292/#207/#208/#210) and `gh pr list` / `git branch -a`.
- Local cheap check run: `python scripts/gen-parity.py` (see PR/commit verification notes for output).

### Not verified

- No Minecraft client launch, no `runClient`, no `runClientGameTest` was run (agent-machine constraint per AGENTS.md).
- No GitHub Actions were run or triggered (Actions are off / not used by agent).
- No in-game baseline (frame time/memory/CPU with and without client, same scene) was measured.
- No benchmark JSONL was generated in this environment.
- Did not inspect all `codeden/*207/208/210/292*` branch diffs for overlap; only names were checked.
- Did not confirm whether `docs/independence-roadmap.md` should be restored; issues reference it, but it is absent on `main`.
