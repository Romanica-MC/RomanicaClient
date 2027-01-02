# Romanica Client independence roadmap

This document tracks the move from the AxolotlClient/Imperium codebase to a
Romanica-owned client. It is the tracker referenced by #207 (Stage B) and #208
(Stage C).

## Principles

- **No player data loss.** Config, profiles and waypoints migrate forward; old
  config directories are copied (never moved/deleted) on first run.
- **Small PRs.** Stage B renames land as small PRs per top-level package.
- **Evidence, not claims.** Each replacement/rename PR includes local build/test
  evidence and notes what was not verified (in-game checks require the owner's
  PC / CI gametest).
- **Attribution stays until gone.** AxolotlClient's LICENSE, copyright headers
  and upstream contributor credits remain untouched until the last
  upstream-derived code or asset is actually removed (§1).

## §0.1b — Imperium / Axolotl naming inventory (current)

Known naming surfaces (non-exhaustive; update as slices land):

| Surface | Current | Target |
| --- | --- | --- |
| Java/Kotlin package | `io.github.axolotlclient` | `io.github.romanicaclient` |
| Main mod id | `imperiumclient` | `romanicaclient` |
| Common mod id | `axolotlclient-common` | `romanicaclient-common` |
| Asset namespaces | `axolotlclient`, `imperiumclient` | `romanicaclient` (consolidated) |
| Lang keys | `imperium.*` (and legacy `axolotlclient.*` where present) | `romanica.*` |
| Mixin JSONs | `axolotlclient*.json`, `imperiumclient-enforcement.mixins.json` | `romanicaclient*.json` |
| Access widener | `axolotlclient.classtweaker` | `romanicaclient.classtweaker` |
| Config dir | `imperiumclient/` (legacy) -> `romanicaclient/` (new) | `romanicaclient/` |
| Maven group/artifact | `io.github.axolotlclient*` | `io.github.romanicaclient*` |
| Class-name prefixes | `Imperium*` / `AxolotlClient*` | `Romanica*` (where it names the product) |

## §0.5 — Config / data migration

- Legacy config dir: `config/imperiumclient/` (copy source, left intact).
- Target config dir: `config/romanicaclient/`.
- Migration: on first run, if the target dir does not exist and a legacy dir
  exists, copy the whole tree (profiles, settings, waypoints, cached data).
  Never overwrite an existing target. On copy failure, remove the partial target
  and leave the legacy dir intact.
- Waypoints live inside profile/config JSON; the whole-dir copy preserves them.
- Upstream `axolotlclient` config dir is **not** imported (separate product).

## Stage A — player-visible rebrand (done, #206 / PR #264)

- Player-visible "AxolotlClient"/"Imperium" strings replaced with Romanica.
- No package/mod-id/asset-namespace/config-dir rename.
- Copyright headers, LICENSE and upstream contributors left untouched.

## Stage B — package / mod-id / asset rename + migration (#207)

Status: **in progress (sliced)**. Stage A is closed; this stage lands as small PRs.

Acceptance target (end state):
- Old configs load from `imperiumclient/` and are written to the new location;
  waypoints preserved (migration tested).
- Gametest joins world; no `Reported exception`.
- Grep for the old package, `imperiumclient` and `Imperium` class names in source
  is empty except compat shims.
- Copyright headers, LICENSE and upstream contributors remain untouched.

Slices:

| Slice | Status | PR | Notes |
| --- | --- | --- | --- |
| Config dir migration (`imperiumclient/` -> `romanicaclient/`, copy) | done (this PR) | (this PR) | Unit-tested; no in-game verification. |
| Package rename per top-level package (`api`, `bridge`, `config`, `modules`, `util`, entry classes) | todo |  | Small PRs per package. |
| Mod ids / `provides` / dependency ids | todo |  | Keep `provides axolotlclient` compat shim for one release cycle. |
| Asset namespaces + mixin JSON + access widener rename | todo |  | Update fabric.mod.json entrypoints/mixins. |
| Lang key rename (`imperium.*` -> `romanica.*`) + class-name prefix cleanup | todo |  | Mechanical; keep player-visible text correct. |

## Stage C — subsystem rewrite (#208)

Blocked by Stage B. Replace each upstream-derived subsystem with a
Romanica-native implementation one PR at a time. Each PR includes before/after
behaviour evidence and updates this table. Remove orphaned attribution only for
parts whose upstream-derived implementation is fully gone.

### §0.7 Subsystem tracker

| Subsystem | Current state | Upstream dep / coupling | Stage C plan | Status |
| --- | --- | --- | --- | --- |
| Social API (`io.github.axolotlclient.api`, chat/friends/channels/online status) | Present but compile-time/runtime disabled; handlers and requests still in tree | Uses internal HTTP/Gson plumbing; tied to upstream AxolotlClient service | Delete outright once confirmed unused (no player-facing value for Romanica) | todo (candidate: delete) |
| Discord RPC (`modules.rpc`) | Optional feature module | `DiscordIPC` / junixsocket | Replace with Romanica-owned RPC integration or keep as optional isolated module | todo |
| Bridge layer (`bridge` + version impls) | Core abstraction over MC/version APIs | Upstream-shaped API surface | Rewrite/rename to Romanica-owned bridge; shrink surface to what modules use | todo |
| HUD framework (`modules.hud`) | Core feature | Tightly coupled to modules and config | Rework into Romanica HUD framework; keep behaviour parity | todo |
| Feature modules (`modules.*`) | Mixed (Hypixel, particles, scrollable tooltips, screenshots, etc.) | Some depend on bridge/HUD/config | Replace/trim module-by-module with parity tests | todo |
| Config framework | Uses `AxolotlClient-config` library + local config code | External `io.github.axolotlclient:AxolotlClient-config` dependency | Vendor or rewrite config framework, then drop upstream jar | todo |
| Mixin layer + entry classes | Upstream-shaped names/ids | Fabric entrypoints + mixin JSONs | Rename in Stage B, then rewrite/trim mixins as subsystems are replaced | todo (rename in B) |
| Auth / Microsoft login (`modules.auth`) | Present | Sensitive area; talks to real services | **Protected area** — do not rewrite/merge without explicit owner direction and real-service verification | hold (protected) |

## Notes

- "Not verified" items belong in PR bodies, not as silent assumptions.
- In-game/gametest verification is recorded by the owner/CI gametest job; this
  environment does not launch Minecraft.
