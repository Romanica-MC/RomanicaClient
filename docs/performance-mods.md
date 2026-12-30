# Performance mods evaluation

Evaluation of the performance mods in the Romanica launcher pack and the owner-suggested
candidates (issue #167, split from #22). This document records licences, gain evidence,
mixin/conflict analysis, server-flag risk and verdicts, plus the launcher handoff and the
owner-run measurement plan.

**Date of the verified data:** 2026-12-29.
**Status:** evaluation only. **No frame-time gain has been measured yet** - every gain row
below is `Not verified - owner measurement required` until the owner fills in the results
table on real hardware (`AGENTS.md`: agents never launch the client or measure FPS).
**Who owns the pack:** `RomanicaLauncher` owns `distribution/distribution.json`. The
RomanicaClient repository does not edit it. Pack list changes need owner sign-off and happen
in the launcher repository (see [Distribution handoff](#distribution-handoff)).

## Sources and labels

- **[verified]** - read in this repository (code, tests, mixins), in the live launcher
  distribution index, in the exact mod jars, or in the Modrinth API on 2026-12-29.
- **[published]** - the mod's own Modrinth project text / description. It is a claim, not a
  measurement on our scene.
- **[not verified]** - needs an owner run on real hardware; no number is claimed here.

Pack source: `https://raw.githubusercontent.com/Romanica-MC/RomanicaLauncher/master/distribution/distribution.json`
(read 2026-12-29; the file last changed in RomanicaLauncher commit
`b249808d7bf07a6c02bd5e63c183167d5df726ab` on 2026-12-13; launcher `master` HEAD at read
`f11ec8baf9700ec3a0213cbc49978bc92b019a1c`). The index is pack version `1.0.0`, server id
`Romanica`, Minecraft `26.3`, Fabric loader `0.20.1`, client pinned
`net.imperiummc:imperium-client:0.2.0-beta.27`.

The mod list in the pack is fixed by the owner directive of 2026-11-15
(`PERFORMANCE_MODS` / `QUALITY_MODS` / `OPTIONAL_MODS` in RomanicaLauncher
`scripts/generate-distro.cjs`); launcher `test/distro-packs.test.js` asserts the exact
on-by-default and off-by-default lists. Modrinth-project facts, versions and hashes below
come from the Modrinth v2 API (`project/<slug>`, `project/<slug>/version` filtered to
`fabric` + `26.3`), also read 2026-12-29. Jar facts (Fabric mod id, licence field, mixin
configs, class references) come from the exact jars the live index points at (or the
Modrinth 26.3 file for candidates not yet in the pack).

## Current pack state (verified 2026-12-29)

### Default-on performance mods

All seven are `required: { "value": false, "def": true }` in the live index (players can
switch them off in the launcher's Mods tab).

| Mod (slug) | Live module id | Version | Licence (jar / Modrinth) | Size (bytes) | MD5 | SHA-256 |
| --- | --- | --- | --- | ---: | --- | --- |
| Sodium (`sodium`) | `com.modrinth:sodium:mc26.3-0.9.4-fabric` | `0.9.4+mc26.3` | Polyform Shield 1.0.0 | 1918734 | `78f9fe3ce3ab0b5a27631b76cc8f4712` | `eaabe835d00c45d27fecdaeb41f4a1d8b2152882619f8732b0f4a8c79667462f` |
| Lithium (`lithium`) | `com.modrinth:lithium:mc26.3-0.26.6-fabric` | `0.26.6+mc26.3` | LGPL-3.0-only | 924614 | `d132b6d816531702c2110a110b1ce7c0` | `1105ac94bed633f32e5d79de00139dd2425dca322ba6da74550aceaa889695af` |
| ImmediatelyFast (`immediatelyfast`) | `com.modrinth:immediatelyfast:1.17.1-26.3-fabric` | `1.17.1+26.3` | LGPL-3.0-or-later | 99586 | `72773f07e9918a16f1f058c7e3aa8dea` | `4b346661cd0811d98a6df8c9faeb8fafd9326ab88248430e8bec845ef1ff6dca` |
| EntityCulling (`entityculling`) | `com.modrinth:entityculling:1.12.3` | `1.12.3` | tr7zw Protective License | 1525400 | `f646ee190b7e1c85f872097f4038c76b` | `dc282418f8204027b2b5e9ff803b392e45e8739c864c2928260708c731c5808f` |
| MoreCulling (`moreculling`) | `com.modrinth:moreculling:1.9.2` | `1.9.2` | GPL-3.0-only | 297119 | `2d7132d9060d383384f53665cbeded69` | `6e5cd977c5c588e26535bc03d898c5d2ebd3c204c8b45e2677ffd40b98d8eb3b` |
| FerriteCore (`ferrite-core`) | `com.modrinth:ferrite-core:9.0.0-fabric` | `9.0.0` | MIT | 72677 | `9d96f643cfd220b75f47c94ea56ebc2a` | `213966c72ed967acc7392beb28a866fba301ff56b9976c2e7801c2db7de6bf22` |
| Dynamic FPS (`dynamic-fps`) | `com.modrinth:dynamic-fps:3.11.11` | `3.11.11` | MIT | 189665 | `0dd8b69d2f3e7f779719432187f7270c` | `fc1926f38bae5ef3342993670bec440344634023273635dd964ab292c1481a2a` |

Quality helpers on by default and not performance mods: Mod Menu 21.0.3, Cloth Config
26.3.161 (a MoreCulling dependency), Placeholder API 3.2.0; Fabric API 0.169.0 and Fabric
Language Kotlin 1.14.4+kotlin.2.5.0 are required by the client.

### Optional mods (all off by default)

All five are `required: { "value": false, "def": false }` in the live index.

| Mod (slug) | Live module id | Version | Licence | Size (bytes) | MD5 | SHA-256 |
| --- | --- | --- | --- | ---: | --- | --- |
| Iris Shaders (`iris`) | `com.modrinth:iris:1.12.3-26.3-fabric` | `1.12.3+mc26.3` | LGPL-3.0-only | 3233440 | `59408305f4934ac4ee302babfd714a16` | `b05f37e8820296bdfcedd79951bc2ed47703289a9c6752d41ec2b533423b15b9` |
| No Chat Reports (`no-chat-reports`) | `com.modrinth:no-chat-reports:fabric-mc26.3-v2.21.3` | `26.3-v2.21.3` | WTFPL | 226791 | `3e9066e209eb33323d228fc2468ace0d` | `0f80630feb40d644b8fdef67be2fa56f3cf12ea53c0da356b5d931c8f2fe0355` |
| Sodium Extra (`sodium-extra`) | `com.modrinth:sodium-extra:mc26.3-0.9.7-fabric` | `0.9.7+mc26.3` | LGPL-3.0-only | 483057 | `6c1860f71805ce14a519dbab3cf92c31` | `c36a08cc9a5b1cab3c0063236e422491c4948ecfd70694eebc504a456dc49488` |
| Reese's Sodium Options (`reeses-sodium-options`) | `com.modrinth:reeses-sodium-options:mc26.3-2.2.9-fabric` | `2.2.9+mc26.3` | MIT | 269171 | `ae4c948294b30348262041cc2d052c45` | `cd4fee8282aedcd0b290913515df91e66abfe44b522719bc04bded1a4e5d7158` |
| Distant Horizons (`distanthorizons`) | `com.modrinth:distanthorizons:3.4.1-26.3` | `3.4.1` | LGPL-3.0-only | 29704393 | `03fdc63b40544c45fa36e7c1cbc13b39` | `d53d355248431f5cf41233bb3b4cd955d3dd114d0f5ee39d5f9d16d50d2d225f` |

**No shaders are bundled by default [verified].** Iris is `required: false, def: false`
(opt-in only) and the live index has no shader-pack module at all: every `File` module is
absent while the texture-pack gate is off (see RomanicaLauncher
`docs/distribution-index.md` section 4 and `test/distro-packs.test.js`). Modrinth lists
sodium-extra as `LGPL-3.0-only`; the jar's `fabric.mod.json` says `LGPLv3`.

## Candidate evaluation

Every row evaluates licence (with redistribution status), gain evidence, mixin/conflict
analysis, server-flag risk and verdict. Mixin counts and target-class references were read
from the exact jars (live index versions for packed mods, Modrinth 26.3 files for
candidates). Class overlap is normal for Mixin and is not proof of a conflict: two mods can
mix into the same vanilla class at different methods. Real method-level compatibility and
boot/join behaviour need a launch with the pack, which agents cannot do; that is in the
owner steps below.

### Current default-on mods

| Mod | Licence and redistribution | Gain evidence | Mixin / conflict analysis | Server-flag risk | Verdict |
| --- | --- | --- | --- | --- | --- |
| **Sodium** (`sodium` 0.9.4) | Polyform Shield 1.0.0 (`LicenseRef-Polyform-Shield-1.0.0`); source-available, forbids redistribution in a competing product; not embedded in the client jar, fetched from Modrinth CDN [verified] | Published: renderer replacement that "greatly improves frame rates and reduces micro-stutter" [published]. Not verified - owner measurement required | 84 mixins (76 common + 4 Fabric + 4 FRAPI). Same target classes as client mixins: `GameRenderer`, `LevelExtractor`, `LevelRenderer`, `EntityRenderer`, `Minecraft`, `Camera`, `ClientLevel`, `DebugScreenOverlay`, `GuiGraphicsExtractor`, `GuiRenderer`, `MouseHandler`, `Options`, `SectionCompiler`, `SingleQuadParticle`, `Window`. Boot/method-level check Not verified | No `minecraft:brand` / `ClientBrand` references; config strings `sodium:options` and `sodium:config_api_user`; no `PayloadTypeRegistry` / `CustomPayload` references found. `ChannelGuard` refuses non-allowlisted outgoing channels on Romanica scope; renderer only, no gameplay packets [verified] | Keep default |
| **Lithium** (`lithium` 0.26.6) | LGPL-3.0-only; copyleft; unmodified jar is redistributable with licence terms, but the pack fetches it from Modrinth CDN, not embedded [verified] | Published: game-logic optimisation for singleplayer and servers, works on client and server [published]. On a multiplayer server the game-logic work is mostly the server's; client gain on `play.romanica.net` Not verified - owner measurement required | 294 mixins (289 common + 5 Fabric), mostly world/entity/block logic. Overlaps `ClientLevel`, `ClientPacketListener`, `Entity`, `LivingEntity`, `Player`, `Inventory`, `Level`, `MinecraftServer`, `Enchantment`, `ProfilerFiller`; no client renderer target overlap [verified] | No brand/channel references; client side does not alter outgoing packets; server-side parts are not active on a multiplayer server [verified] | Keep default |
| **ImmediatelyFast** (`immediatelyfast` 1.17.1) | LGPL-3.0-or-later; copyleft; Modrinth CDN, not embedded [verified] | Published: speeds up immediate-mode rendering [published]. Not verified - owner measurement required | 22 common mixins (Fabric config empty). Overlaps `Minecraft`, `GuiGraphicsExtractor`, `GuiRenderer`, `AbstractSignRenderer`, `SubmitNodeStorage`, `Style`, `Font`, plus `GameRenderer` references. `MixinAbstractSignRenderer` is on the same class as client `SignTextDistanceMixin` (client cancels `submitSignText` HEAD); method-level interaction Not verified | No brand/channel references; client rendering only [verified] | Keep default; owner check sign-text interaction |
| **EntityCulling** (`entityculling` 1.12.3) | tr7zw Protective License (`LicenseRef-tr7zw-Protective-License`); custom source-available licence with redistribution restrictions; Modrinth CDN, not embedded [verified] | Published: async path-tracing hides blocks/entities that are not visible [published]. Not verified - owner measurement required | 12 mixins. Overlaps `EntityRenderer`, `LivingEntityRenderer` (accessor), `LevelExtractor` (through `WorldRendererMixin`), `Minecraft`, `ClientLevel`, `LocalPlayer`, `DebugScreenOverlay`. Client `LevelExtractorMixin` hides entities at `isEntityVisible` (distance/type toggles) and `EntityRendererMixin`/`NameTagDistanceMixin` skip name display; additive in intent, interaction Not verified | No brand/channel references; client culling only, no packets [verified] | Keep default; owner verify hidden-entity and name-tag interaction |
| **MoreCulling** (`moreculling` 1.9.2) | GPL-3.0-only; copyleft; Modrinth CDN, not embedded. Requires Cloth Config (in pack) [verified] | Published: changes multiple culling paths to improve performance [published]. Not verified - owner measurement required | 61 mixins (54 + 7 Fabric). Overlaps `LevelExtractor` (`LevelExtractor_frustumMixin`, `WeatherEffectRenderer_rainMixin`), `SubmitNodeStorage` (API mixin; client has `SubmitNodeCollectionMixin`/`SubmitNodeStorageMixin`), `AbstractSignRenderer` (`SignRenderer_textMixin` vs client `SignTextDistanceMixin`), `EntityRenderer`, `Minecraft`, `Camera`, `ClientLevel`, `OverlayTexture`, `WeatherEffectRenderer`, `LevelRenderer`, `ResourceManager`. Boot check Not verified | No brand/channel references; client rendering only [verified] | Keep default |
| **FerriteCore** (`ferrite-core` 9.0.0) | MIT; permissive; Modrinth CDN, not embedded [verified] | Published: reduces memory (heap/RAM) usage [published]. Memory optimiser with no frame-rate claim; frame gain Not verified - owner measurement required (measure heap as well as FPS) | 13 mixins in 5 configs (accessors, blockstate cache, fastmap, data components, thread detection). No overlap with the audited client mixin targets [verified] | No brand/channel references; memory/data structures only [verified] | Keep default (memory-only mod) |
| **Dynamic FPS** (`dynamic-fps` 3.11.11) | MIT; permissive; Modrinth CDN, not embedded [verified] | Published: reduces resource use while Minecraft is in the background, idle or on battery [published]. Not verified - owner measurement required. Duplicates the client's own frame limiter (`common/src/main/kotlin/io/github/axolotlclient/util/FrameLimiter.kt`; `docs/roadmap.md` M3; `docs/dev-notes.md`) | 1 mixin (`OptionsMixin` on `Options`/`KeyMapping`). `Options` is also targeted by the client's `GameOptionsMixin`. The conflict is functional: two frame limiters at the same vanilla seam. PR #241 landed detection (`PerformanceMods`), but the shipped jar id is `dynamic_fps` while `PerformanceMods.kt` uses `dynamicfps` (see below) | No brand/channel references; local FPS only, no outgoing packets [verified] | **Remove from default** (or fix the detection id first); do not ship two fighting limiters |

### Current optional mods (off by default)

| Mod | Licence and redistribution | Gain evidence | Mixin / conflict analysis | Server-flag risk | Verdict |
| --- | --- | --- | --- | --- | --- |
| **Iris Shaders** (`iris` 1.12.3) | LGPL-3.0-only; Modrinth CDN, not embedded [verified] | Not a performance gain: shader-pack loader; shaders add rendering cost [published]. Not applicable as a frame-rate win; stays opt-in | 195 mixins (158 main + 21 Sodium compat + 7 vertex + 4 Fabric + 4 DH compat + 1 fix; 0 in bettermipmaps). Broad overlap: `GameRenderer`, `LevelRenderer`, `Minecraft`, `Hud`, `TitleScreen`, `Camera`, `Screen`, `PostChain`, `AbstractSignRenderer`, `EquipmentLayerRenderer`, `GuiGraphicsExtractor` etc. Client `MotionBlur.render` skips when Iris reports an active shader pack (`MotionBlur.kt`); `PerformanceMods.isIrisLoaded` and `shadersActive` exist (`shadersActive` defaults false, no shader probe yet). Requires Sodium | No custom payload references (`iris:block_entity` / `iris:is_outline` are render identifiers); client visuals only [verified] | **Keep optional off**; no shader packs by default |
| **Sodium Extra** (`sodium-extra` 0.9.7) | LGPL-3.0-only (jar says `LGPLv3`); Modrinth CDN, not embedded [verified] | Published: OptiFine-style animations/particles/fog settings and extra performance options not in Sodium [published]; settings-dependent, no default gain. Not verified - owner measurement required if enabled | 49 mixins. Overlaps `GameRenderer`, `LevelRenderer`, `Minecraft`, `Hud`, `ParticleEngine`, `LivingEntityRenderer`, `PostChain`/`PostPass`, `EnchantingTableRenderer`, `WeatherEffectRenderer`, `ToastManager`, `Window`, `DebugScreenOverlay`. Requires Sodium; optional off | No brand/channel references; client visual settings only [verified] | Keep optional off |
| **Reese's Sodium Options** (`reeses-sodium-options` 2.2.9) | MIT; Modrinth CDN, not embedded [verified] | Not a performance gain: alternative Sodium options screen [published]. Not applicable | 3 mixins (`MixinSodiumOptionsGUI`, `MixinOption`) targeting `Screen`/`Minecraft`/`Identifier`/`Component` and the Sodium GUI; minimal client overlap. Requires Sodium | None found [verified] | Keep optional off |
| **Distant Horizons** (`distanthorizons` 3.4.1) | LGPL-3.0-only; Modrinth CDN, not embedded [verified] | Published: LOD distant terrain for extreme (256+) render distances at a low performance cost [published]; changes visuals and adds its own render cost, not a generic frame-rate boost. Not verified - owner measurement required if enabled | 23 mixins. Overlaps `GameRenderer`, `LevelRenderer`, `Minecraft`, `ClientLevel`, `ClientPacketListener`, `DebugScreenOverlay`, `OptionsScreen`/`Screen`; Iris has DH compat mixins. Live pin is 3.4.1 (Modrinth 3.5.0 exists, not evaluated). Optional off | Jar references `PayloadTypeRegistry` / `ClientPlayNetworking` and a plugin-channel API, so it registers its own custom payload type(s) [verified]. `ChannelGuard` refuses non-allowlisted outgoing channels on Romanica scope; verify if the option is enabled [not verified] | Keep optional off |
| **No Chat Reports** (`no-chat-reports` 2.21.3) | WTFPL; Modrinth CDN, not embedded [verified] | Not a performance mod ("makes chat unreportable where possible") [published]. Not applicable | 28 mixins. Overlaps `ChatScreen`, `ChatComponent`, `ClientPacketListener`, `Connection`, `Hud`, `TitleScreen`, `EditBox`, `Screen`, `ToastManager`, `ServerData`, `JoinMultiplayerScreen`; client targets `ChatHudMixin`, `ChatScreenMixin`, `ClientPlayNetworkHandlerMixin`, `ConnectionEnforcementMixin`. Known note: checks signing keys once at startup, session swaps need a re-check (`docs/dev-notes.md`, `docs/alpine-signed-chat-compat.md`) | Changes chat reporting/signing behaviour and is server-visible in chat session traffic; no custom channel strings; policy-sensitive, optional off [verified] | Keep optional off (not a performance mod) |

### Owner-suggested and low-priority candidates

Suggested by the owner in the issue #22 comments (ModernFix, BadOptimizations and
ScalableLux were seen together with Sodium, Lithium and ImmediatelyFast on 26.4; no per-mod
gain was measured; Krypton, VMP and C2ME were called low priority because they mostly help
servers and singleplayer worlds).

| Mod | Licence and redistribution | Gain evidence | Mixin / conflict analysis | Server-flag risk | Verdict |
| --- | --- | --- | --- | --- | --- |
| **ModernFix** (`modernfix`) | LGPL-3.0-only; would be Modrinth CDN, not embedded [verified from Modrinth project] | Published: all-in-one performance, memory and bug-fix mod compatible with other performance mods [published]. Modrinth API returned **zero Fabric versions for 26.3** on 2026-12-29 [verified]. Gain Not verified - owner measurement required once a 26.3 build exists | No 26.3 jar to inspect (nothing downloaded). `PerformanceMods` already knows mod id `modernfix` for future ownership detection [verified] | Not inspected: no 26.3 jar. Must be checked before adding | **Hold** (no 26.3 Fabric build on Modrinth; check upstream releases if wanted) |
| **BadOptimizations** (`badoptimizations` 3.0.3) | ISC; permissive; Modrinth CDN, not embedded [verified] | Published: optimisations outside rendering, mostly micro-optimisations (e.g. avoiding lightmap updates) [published]. 26.3 Fabric build 3.0.3 exists (version id `1Lk71gxV`, published 2026-12-29; jar named `BadOptimizations-3.0.3-26.1-4.jar` for 26.1-26.4) [verified]. Measured gain Not verified - owner measurement required | 16 mixins. Overlaps `GameRenderer`/`LightmapRenderStateExtractor`, `Hud`/`ToastManager`, `EntityRenderer` (5 mixins incl. mannequin/type/dispatcher), `Minecraft`, `ClientLevel`, `ClientPacketListener`, `ParticleEngine`, `Options`, `Camera`. Client targets include `GameRendererMixin`, `ToastManagerMixin`/`ToastMixin`, `EntityRendererMixin`/`NameTagDistanceMixin`, `LevelExtractorMixin`; boot/join and option check Not verified | No brand/channel references; `badoptimizations:cache_hooks` and `:incompatibilities` strings present, no `PayloadTypeRegistry`/`CustomPayload` references in jar [verified]; client-only tunings, no outgoing packet changes found | **Measure before adding** |
| **ScalableLux** (`scalablelux` 0.3.0-alpha.0.7) | LGPL-3.0-only; Modrinth CDN, not embedded [verified] | Published: Starlight-based faster light updates; "vanilla lighting engine is still a bottleneck for high-performance chunk generation" [published]. 26.3 alpha build `0.3.0-alpha.0.7+26.3` exists (version id `Rk0njkTn`, published 2026-11-27) [verified]. Spawn-hub frame gain Not verified - owner measurement required | 16 mixins. Overlaps `ClientPacketListener` (light packet handling), `ClientLevel`, `Connection`, `Minecraft`, `Level` (light engine/chunks). Client enforcement mixins target `Connection` and `ClientPacketListener`; verify enforcement with the pack. Alpha build adds risk | No brand/channel references; `scalablelux:incompatible` string present, no `PayloadTypeRegistry`/`CustomPayload` references found [verified]; client light engine only, no outgoing packet changes found | **Measure before adding** (alpha; boot/join check required) |
| **Krypton** (`krypton` 0.3.2) | LGPL-3.0-only; Modrinth CDN, not embedded [verified] | Published: optimises the Minecraft networking stack [published]. Owner note: mostly helps servers/singleplayer; low priority here. Not verified - owner measurement required if pursued | 10 mixins; 4 target `Connection` (compression, encryption, prepender, login), 1 targets server `Entity`. Client `ConnectionEnforcementMixin` hooks `Connection.send`; Netty pipeline changes vs outgoing packet interception need a dedicated test before shipping | Network pipeline changes could affect packet framing/encryption; no brand/channel references found [verified]; medium risk, low priority | **Hold / low priority** |
| **VMP** (`vmp-fabric` 0.2.0+beta.7.239+26.3) | MIT; Modrinth CDN, not embedded [verified] | Published: improves server performance at high playercounts [published]. Owner note: mostly server/singleplayer; low priority. Not verified - owner measurement required if pursued | 42 mixins, mostly `MinecraftServer`, entity tracking, chunk POI, commands and networking; 5 touch `Connection`, sharing a target class with client enforcement | `vmp:incompatible` string present, no brand/payload references found; networking/Connection mixins present; client benefit expected near zero [verified] | **Hold / low priority** |
| **C2ME** (`c2me-fabric` 0.4.2-alpha.0.134) | LGPL-3.0-only; Modrinth CDN, not embedded [verified] | Published: improves chunk performance and worldgen (body has worldgen benchmark tables) [published]. Owner note: mostly singleplayer/integrated server; low priority. Not verified - owner measurement required if pursued | Modrinth's 26.3 file is a meta mod (id `c2me`, `depends: c2me-base`, no mixins in the outer jar) [verified]. Adding it means multiple jars, while the launcher generator resolves one primary file per Modrinth project. No mixin analysis possible on the outer jar | No brand/channel strings in the outer jar; chunk generation only; no outgoing packet changes found [verified] | **Hold / low priority** |

Modrinth version ids and SHA-512/SHA-1 hashes for BadOptimizations, ScalableLux and the
held candidates are in [Candidate version pins and hashes](#candidate-version-pins-and-hashes-modrinth-api-2026-12-29)
below; BadOptimizations and ScalableLux are candidates for owner measurement, not proven
wins.

## Key findings

### Dynamic FPS conflicts with the client's own frame limiter, and #241 detection does not match the real mod id

[verified] RomanicaClient already ships its own frame limiter:
`common/src/main/kotlin/io/github/axolotlclient/util/FrameLimiter.kt` (state machine),
`versions/latest/src/main/kotlin/io/github/axolotlclient/mixin/FramerateLimitTrackerMixin.kt`
(hooks vanilla `FramerateLimitTracker.getFramerateLimit`), the `performance` config
category (`limiter`, `background_fps`, `afk_fps`, `afk_delay`, `long_afk_fps`,
`long_afk_delay`), and the notes in `docs/roadmap.md` (M3: "Replaces Dynamic FPS, which
conflicts with a second limiter") and `docs/dev-notes.md` ("Two frame limiters (ours and
Dynamic FPS) fight over the vanilla inactivity option; ship one"). The launcher pack ships
Dynamic FPS 3.11.11 default-on (`def: true`).

PR #241 (issue #187) merged `PerformanceMods` on `main` to make the client step aside when
Dynamic FPS is loaded: `PerformanceMods.kt` declares `PerformanceMod.DYNAMIC_FPS("dynamicfps", "Dynamic FPS")`,
`PerformanceModsCore.HANDLED_BY` maps the limiter family to it, and `applyToConfig` forces
`limiter` to OFF with a handled-by reason. **However**, the shipped Dynamic FPS 3.11.11 jar's
`fabric.mod.json` declares `"id": "dynamic_fps"` (with an underscore), not `"dynamicfps"`
[verified in the live jar]. The lang keys also use `imperiumclient.performance.handled_by.dynamicfps`
and `PerformanceModsTest` asserts `"dynamicfps"`. With the shipped jar, `isModLoaded(DYNAMIC_FPS)`
returns false, so the client limiter does not step aside and both limiters stay active.
`PerformanceModsGameTest` cannot catch this: the gametest environment loads none of these
mods, so both sides report false.

Resolution path (owner choice, in priority order):

1. **Launcher change (recommended):** remove `dynamic-fps` from `PERFORMANCE_MODS` in
   `RomanicaLauncher/scripts/generate-distro.cjs`, regenerate the index, update
   `test/distro-packs.test.js`, bump `PACK_VERSION`. The client already provides the same
   limiter; this also drops one default-on mod and one `Options` mixin overlap.
2. **Client follow-up (only if the owner wants to keep Dynamic FPS for the extra
   background features):** a separate code PR changes `PerformanceMod.DYNAMIC_FPS` to
   `dynamic_fps` (plus the lang keys and `PerformanceModsTest` / `PerformanceModsGameTest`
   so a real-loaded-mod check fails on the mismatch), then verifies with Dynamic FPS
   actually installed that `limiter` reads OFF with the handled-by reason.

This docs PR does not edit client code or the launcher pack.

### No shaders by default

[verified] Iris is optional and `required: { "value": false, "def": false }`; no shader
pack is listed in the live index. Keep it that way: Iris has dense mixins into
`GameRenderer`, `LevelRenderer`, `Minecraft`, `Hud`, `TitleScreen`, `PostChain` and more,
and `MotionBlur.render` explicitly skips when Iris reports an active shader pack
(`versions/latest/src/main/kotlin/io/github/axolotlclient/modules/blur/MotionBlur.kt`).
`PerformanceMods.shadersActive` exists but defaults false until a later probe feeds it.

### No clearly beneficial addition is proven yet

[verified] BadOptimizations and ScalableLux have 26.3 builds, but no same-scene measurement
exists for either on `play.romanica.net`; ScalableLux is an alpha and touches
`ClientPacketListener`/lighting; BadOptimizations overlaps our lightmap/entity renders.
ModernFix has no Modrinth 26.3 Fabric build. Per the vision ("every performance option ships
with same-scene before/after numbers or it does not ship"), none of them should be added to
the default pack before the owner's measurement and boot/join check. The handoff table below
records the pins and hashes so the launcher change is mechanical once the owner approves it.

### Server-flag baseline for all candidates

[verified] None of the scanned jars references `minecraft:brand` or `ClientBrandRetriever`
(`ClientBrandTest` already pins that the client's own brand stays the loader's default). On
the Romanica scope the enforcement layer (`imperium/enforcement/ChannelGuard.kt`,
`EnforcementService.processOutgoing`, `docs/enforcement-policy.md`) rebuilds `c:register`
and raw register payloads to the allowlist and refuses `ServerboundCustomPayloadPacket` on
non-allowlisted channels; non-allowlisted namespaces (e.g. `sodium:`) never reach the
server. Gameplay-neutral client mods cannot be flagged by the server's flag review, but any
mod that opens its own channels (Distant Horizons, BadOptimizations identifiers, ScalableLux
identifiers) should be treated as channel-review relevant until checked off-pack, and any
mod that touches chat signing (No Chat Reports) is policy-sensitive and stays optional off.

## Distribution handoff

**This RomanicaClient PR does not edit `distribution.json` or any launcher file.**
`RomanicaLauncher` owns the distribution index (`distribution/distribution.json`), its
generator (`scripts/generate-distro.cjs`) and its pack contract tests
(`test/distro-packs.test.js`). The pack list is fixed by the owner directive of 2026-11-15;
changing bundled/optional performance mods is a protected topic and needs owner sign-off.
The client repository flags candidates and records the evaluation, as the vision requires.
All changes below are for a separate `RomanicaLauncher` PR owned and approved by the owner.

### Recommended pack actions (for owner decision)

| Priority | Action | Why |
| --- | --- | --- |
| 1 | **Remove `dynamic-fps` from `PERFORMANCE_MODS`** (default-on), or fix the client detection id first (separate code PR) | Two frame limiters fight over `FramerateLimitTracker`; the client already ships its own limiter, and #241's id `dynamicfps` does not match the jar's `dynamic_fps` |
| 2 | **Measure `badoptimizations` and `scalablelux`** on the fixed scene, then add the proven one(s) to `PERFORMANCE_MODS` | Both have 26.3 Fabric builds and permissive/copyleft licences; neither has a measured gain yet |
| 3 | **Hold `modernfix`** | Modrinth has no 26.3 Fabric build (2026-12-29); no 26.3 jar to inspect |
| 4 | **Leave `krypton`, `vmp-fabric`, `c2me-fabric` out of the default pack** | Mostly server/integrated-server work; low priority; C2ME is a multi-jar meta mod; Krypton/VMP touch `Connection`, shared with enforcement |
| 5 | **Keep the optional list as is; keep Iris `def: false`; never ship a shader pack by default** | Shaders are opt-in; Iris mixin surface is broad; `MotionBlur` skips under active shaders |

### Candidate version pins and hashes (Modrinth API, 2026-12-29)

The launcher generator resolves the **newest** 26.3 Fabric file for each slug and computes
`size`, `MD5` and `sha256` itself. These Modrinth pins are the versions newest on 2026-12-29
(verify the downloaded file's SHA-512 against them before committing the regenerated
index); launcher generation will write the matching `size`/`MD5`/`sha256` into
`distribution/distribution.json`.

| Modrinth slug | 26.3 Fabric version | Version id | Published | File | Size | SHA-512 | SHA-1 |
| --- | --- | --- | --- | --- | ---: | --- | --- |
| `badoptimizations` | `3.0.3` | `1Lk71gxV` | 2026-12-29 | `BadOptimizations-3.0.3-26.1-4.jar` | 76534 | `a004b8f21a6f34086e094062a947b64ad4a3fdb1442c5594d4840a1373beeb4a57d23c6252aaacdcf6c6ef6835ca7ba95fb3dd74bc5da811f5cfb546e0c2a613` | `483298522b28c2248294211075c22edec227eaf4` |
| `scalablelux` | `0.3.0-alpha.0.7+26.3` | `Rk0njkTn` | 2026-11-27 | `ScalableLux-fabric-mc26.3-0.3.0-alpha.0.7-all.jar` | 192490 | `22a176c9ef8b939b5692fb820e7b2f051fe8d35be3799aa27f352ffb24e3320db1463bcf5dce970d0e8a0d3cf09b7cf200b78476fb81556cb6c35f157bc616af` | `b8e4e39123d40cb68cf1184aa14c0661da7c98a5` |
| `krypton` (hold) | `0.3.2` | `UugdIYJw` | 2026-09-30 | `krypton-0.3.2.jar` | 268849 | `d1d57ebd41395b75b01f130cd9503eb8d212212424a399ff9f367f50be8fbc1c6472442b33c686e777c3148f6a609520e8fb732c755157c358cb207fd4d1123a` | `21b21cb88e412f0bce73b6609de6dd6aca958d7d` |
| `vmp-fabric` (hold) | `0.2.0+beta.7.239+26.3` | `xuX8fZOf` | 2026-12-19 | `vmp-fabric-mc26.3-0.2.0+beta.7.239-all.jar` | 408026 | `93ae0295397778da34bc6808d9627cac9bc2a8e9ba9a40c86a07dab7d3b75416d070995de51f9827d06cfb8e33dbed8fda52d9c5c49e7b576a48c62f5e3f84a8` | `5daf43de47f33b90f758f796e86e4e6e84b8726a` |
| `c2me-fabric` (hold) | `0.4.2-alpha.0.134+26.3` | `JlCCrfKD` | 2026-12-23 | `c2me-fabric-mc26.3-0.4.2-alpha.0.134.jar` | 4949293 | `1212bbb3f9c82ef3357a49200662ab3226410d74462a32d2fc3f6edeb1300dca75d32853ae9edd057f7aa9850ef13fee58b5fd1141d322ab13bcadaad2f08818` | `cbc2fd25914f365d3879ab734c60c74603b5419e` |

`modernfix`: no 26.3 Fabric version on Modrinth; no hashes. The live default/optional
mods' current size/MD5/SHA-256 values are in the pack-state tables above. Because the
generator resolves the newest build per slug, a future regeneration can also bump existing
pins (for example ImmediatelyFast 1.17.2, Distant Horizons 3.5.0 and Cloth Config
26.3.172 existed on Modrinth on 2026-12-29); review and record those diffs in the launcher
PR rather than assuming the live pins stay unchanged.

### Launcher repo steps (owner)

1. Update the owner directive list in `RomanicaLauncher/scripts/generate-distro.cjs`:
   edit `PERFORMANCE_MODS` / `OPTIONAL_MODS` for the approved change (for example remove
   `dynamic-fps`; add a measured winner).
2. If the generator emits the gated texture-pack `File` modules again, remove them from the
   regenerated index while the pack gate is off (existing gate, `test/distro-packs.test.js`).
3. Run `node scripts/generate-distro.cjs`. The generator resolves the Modrinth 26.3 files,
   downloads each once into `.distro-cache`, and writes `size`, `MD5`, `sha256` and `url`
   into `distribution/distribution.json`. Before committing, confirm each added jar's
   SHA-512 matches the pin above.
4. Update `RomanicaLauncher/test/distro-packs.test.js` expectations (it asserts the exact
   on-by-default and off-by-default mod lists).
5. Bump `PACK_VERSION` in `scripts/generate-distro.cjs` and regenerate, so `server.version`
   matches the declared pack version (enforced by the launcher test).
6. Run `RomanicaLauncher/scripts/local-check.sh` and quote its output in the launcher PR.
   The live index is served from `master`, so committing the regenerated index publishes it.
7. Commit the regenerated index and test/doc updates in a launcher PR with owner sign-off.

No RomanicaClient jar contents or dependencies change from this evaluation; all mods stay
fetched from their upstream CDN, under their own licences, and are never committed here.

## Owner-run measurement plan and results table

**Status: Not verified - no owner measurement has been done yet.** Agents never launch the
client or measure FPS (`AGENTS.md`; owner correction on issue #22). Every metric cell below
is intentionally `_`; owner fills them in on real hardware. Use the fixed scene, settings,
formulas and profiler commands in [performance-baseline.md](performance-baseline.md)
(sections 1-5); this plan adds the per-mod arms and the pack boot/join check.

### Fixed scene (from `docs/performance-baseline.md`, do not change between arms)

`play.romanica.net` spawn hub, centre of the hub plaza facing the spawn beacon; render
distance 12, simulation distance 12, vsync off, framerate limit 260, GUI scale 2,
fullscreen or fixed window at least 1920x1080, Fancy graphics, mipmaps 4, entity shadows on,
clouds Fancy, particles All, smooth lighting Maximum, no shader packs (Iris stays off),
default Romanica HUD layout, chat closed, menu closed.

### Arms and procedure (one mod changed at a time)

- **Default-mod gain:** compare the full pack ("with") against the same pack with just that
  mod switched off in the launcher's Mods tab or removed from the test instance ("without").
  Everything else - client, other mods, settings, world/scene - stays identical.
- **Candidate addition:** compare the current pack ("without") against the same pack plus the
  single candidate jar ("with"). Use a separate test instance; do not add unreviewed jars to
  the live pack first.
- **Dynamic FPS removal:** compare the current default pack ("with Dynamic FPS") against
  the same pack minus Dynamic FPS ("without"). Also check the Performance settings: with
  Dynamic FPS loaded, the client's limiter must read OFF with the handled-by reason once the
  mod-id fix lands; if it does not, record that as a failed check.
- **Boot/join check for every arm:** launch with the arm's mod set, join `play.romanica.net`,
  confirm `joined the game` in `logs/latest.log`, no `Reported exception` and no Mixin
  transform/apply errors. Open the Romanica menu (Right Shift), check HUD elements render,
  check performance options (`text_render_distance`, `hide_distant_entities`,
  `disable_tnt_flash`, frame limiter), chat and sign/name-tag rendering, then disconnect and
  reconnect. For opt-in mods (Iris, Sodium Extra, Reese's Sodium Options, Distant Horizons,
  No Chat Reports), test only if the owner wants to enable them; their default stays off.
- **Runs:** per arm, cold start, join, settle 60 s, run the 20 s look-around path; 3 runs per
  arm, discard the first run as warm-up, report the median of the remaining 2; discard and
  rerun an obvious hitch (GC, chunk load, notification). Record the exact mod list and
  versions, pack commit, GPU/CPU/RAM/driver/OS, launcher version, date and anchor coordinates.
- **Metrics:** average FPS = `1000 / mean(frameTime)`; 1% low = `1000 / p99(frameTime)` FPS
  (report the p99 ms too); p99 frame time in ms; frame-time spikes (frame >
  `max(2 * median, 50 ms)`, and every frame > 100 ms); worst spike in ms; MSPT where
  relevant; for FerriteCore also record heap/RAM (JFR or the launcher's memory readout); for
  ModernFix (when a 26.3 build exists) also boot/join time.
- **Pass rule:** a candidate or removal ships only if it moves average FPS or 1% low by a
  measurable amount on this scene and does not increase spikes, with the boot/join check
  green; otherwise it stays out. The owner's verdict is recorded in the last column.

### Owner-PC steps (exact)

1. Start from a clean launcher instance (or a copy); for default mods use the launcher Mods
   tab to switch off one mod at a time (all ship `required: false, def: true`). For
   candidates, place the pinned jar from the handoff table into a separate test instance and
   record its SHA-256 (compare with the launcher-generated value after the pack update).
2. Apply the fixed scene settings above; verify Iris is off and no shader pack is selected.
3. For each row in the table: run the "without" and "with" arms (3 runs each), capture frame
   time with F3 or the client's `FrameTimeSampler` / spark / JFR as in
   `docs/performance-baseline.md`, and complete the boot/join check.
4. Fill the table and mark each candidate pass/fail. Apply approved pack changes using the
   [Distribution handoff](#distribution-handoff) steps in `RomanicaLauncher`.

### Results table (owner fills in)

| Mod / change | Arm comparison | Avg FPS (without -> with) | 1% low FPS (without -> with) | p99 ms (without -> with) | Spikes (without -> with) | Notes / owner verdict |
| --- | --- | --- | --- | --- | --- | --- |
| Sodium | full pack vs minus Sodium | _ | _ | _ | _ | Not verified |
| Lithium | full pack vs minus Lithium | _ | _ | _ | _ | Not verified |
| ImmediatelyFast | full pack vs minus ImmediatelyFast | _ | _ | _ | _ | Not verified |
| EntityCulling | full pack vs minus EntityCulling | _ | _ | _ | _ | Not verified |
| MoreCulling | full pack vs minus MoreCulling | _ | _ | _ | _ | Not verified |
| FerriteCore | full pack vs minus FerriteCore | _ | _ | _ | _ | Not verified; heap/RAM: _ |
| Dynamic FPS | pack with vs without Dynamic FPS | _ | _ | _ | _ | Not verified; limiter handled-by check: _ |
| Iris (optional off) | only if enabled; default stays off | _ | _ | _ | _ | Not verified; not default |
| Sodium Extra (optional off) | only if enabled; default stays off | _ | _ | _ | _ | Not verified; not default |
| Reese's Sodium Options (optional off) | only if enabled; default stays off | _ | _ | _ | _ | Not verified; not default |
| Distant Horizons (optional off) | only if enabled; default stays off | _ | _ | _ | _ | Not verified; not default |
| No Chat Reports (optional off) | not a performance mod; default stays off | _ | _ | _ | _ | Not verified; not default |
| ModernFix | blocked: no 26.3 Fabric build on Modrinth | - | - | - | - | Not verified; held |
| BadOptimizations 3.0.3 | current pack vs pack + BadOptimizations | _ | _ | _ | _ | Not verified |
| ScalableLux 0.3.0-alpha.0.7+26.3 | current pack vs pack + ScalableLux | _ | _ | _ | _ | Not verified |
| Krypton 0.3.2 | hold; measure only if revisited | _ | _ | _ | _ | Not verified; held |
| VMP 0.2.0+beta.7.239 | hold; measure only if revisited | _ | _ | _ | _ | Not verified; held |
| C2ME 0.4.2-alpha.0.134 | hold; multi-jar meta mod | _ | _ | _ | _ | Not verified; held |

### Explicitly not verified

- Real-hardware average FPS, 1% low, p99 frame time, spikes and memory for every row above
  on `play.romanica.net`: **Not verified** - owner runs the plan on their PC.
- Boot/join and method-level Mixin compatibility of the full pack with each candidate (and
  Dynamic FPS's real-loaded detection): **Not verified** - agents cannot launch the client,
  and the gametest environment loads none of these mods.
- ModernFix 26.3 Fabric build, compatibility and gain: **Not verified** - no 26.3 Fabric
  build on Modrinth on 2026-12-29.
- Iris rendering/shader-pack compatibility when opt-in: **Not verified** - only static
  mixin overlap and the `MotionBlur` skip check were read.
- Launcher distribution changes and new hashes: **not done in this PR** - `distribution.json`
  is launcher-owned and needs owner sign-off; the handoff table gives the pins.

## References

- `docs/performance-baseline.md` - fixed scene, settings, metrics, formulas, spark/JFR
  commands and results template.
- `docs/dev-notes.md` - "Two frame limiters (ours and Dynamic FPS) fight over the vanilla
  inactivity option; ship one"; No Chat Reports signing-key note.
- `docs/roadmap.md` - M3 performance layer (frame limiter, mod detection note) and known
  compatibility notes.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/performance/PerformanceMods.kt`
  and `versions/latest/src/test/kotlin/io/github/axolotlclient/imperium/performance/PerformanceModsTest.kt`,
  `versions/latest/src/test/java/io/github/axolotlclient/PerformanceModsGameTest.java`
  - mod detection (#187/#241) and the `dynamicfps` id mismatch.
- `common/src/main/kotlin/io/github/axolotlclient/util/FrameLimiter.kt`,
  `versions/latest/src/main/kotlin/io/github/axolotlclient/mixin/FramerateLimitTrackerMixin.kt`
  - the client's own frame limiter.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/modules/blur/MotionBlur.kt` - Iris /
  shader-pack skip.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/mixin/` (including
  `GameRendererMixin.kt`, `LevelExtractorMixin.kt`, `EntityRendererMixin.kt`,
  `NameTagDistanceMixin.kt`, `SignTextDistanceMixin.kt`, `DisableTntFlashMixin.kt`,
  `DisableTntExpansionMixin.kt`, `TntEntityRendererMixin.kt`, `SubmitNodeCollectionMixin.kt`,
  `ScreenshotRecorderMixin.kt`), `versions/latest/src/main/resources/axolotlclient.mixins.json`,
  `versions/latest/src/main/resources/imperiumclient-enforcement.mixins.json` - client mixin
  surface used for the target-class overlap analysis.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/enforcement/ChannelGuard.kt`,
  `EnforcementService.kt`, `docs/enforcement-policy.md` - channel allowlist and refusal of
  non-allowlisted outgoing plugin channels on Romanica scope.
- `versions/latest/src/test/kotlin/io/github/axolotlclient/imperium/privacy/ClientBrandTest.kt`,
  `OwnChannelsOffNetworkTest.kt`, `LocalEnforcementGameTest.java` - brand and channel
  behaviour.
- RomanicaLauncher: `distribution/distribution.json` (live index at commit
  `b249808d7bf07a6c02bd5e63c183167d5df726ab`, read 2026-12-29),
  `scripts/generate-distro.cjs`, `test/distro-packs.test.js`, `docs/distribution-index.md`
  (owner directive 2026-11-15; pack gate; launcher local-check).
- Modrinth API v2: `https://api.modrinth.com/v2/project/<slug>` and
  `/project/<slug>/version?loaders=["fabric"]&game_versions=["26.3"]`, read 2026-12-29.

