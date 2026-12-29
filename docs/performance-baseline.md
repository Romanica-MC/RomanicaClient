# Performance baseline

Owner-run profiling plan and code-side hot-spot audit for issue #165 (split from #22 / #9).
This document defines one reproducible measurement so that later performance work (#166 and
beyond) can quote a before/after against the same scene, per the vision's "Measured
performance" goal: every performance option ships with same-scene numbers (avg frame, 1% lows)
or it does not ship.

**Who runs what.** The measurements below are run by the owner on a real PC. Agents never
launch the client (`runClient`, interactive play) and never measure FPS; CI uses software
rendering so its numbers are meaningless (AGENTS.md). The code-side audit in section 4 is
static and can be done by an agent; its hypotheses are confirmed by the owner's profiler run.

## 1. Scene and settings (fixed, do not change between arms or runs)

- Server: `play.romanica.net` (spawn hub). Join, walk to the documented spawn-hub anchor
  point (the centre of the hub plaza, facing the server's spawn beacon), and stand still
  for the settle period.
- Render distance: `12`.
- Simulation distance: `12`.
- Vsync: **off**.
- Framerate limit (video settings): `260` (raised; "Unlimited" is fine if the monitor caps it).
- GUI scale: `2`.
- Fullscreen: on (or a fixed window of at least 1920x1080; record which).
- Graphics: Fancy (or Fast; record which). Mipmap levels: 4. Entity shadows: on.
- Clouds: Fancy. Particles: All. Smooth lighting: Maximum.
- Shader packs: none (vanilla renderer; Iris/Complementary are out of scope for the baseline).
- Other mods: identical between the two arms except for the one under test (see section 2).
- HUD: default Romanica HUD layout (all modules enabled as shipped), chat open/closed as
  recorded (default: closed). Do not open the menu during the measured window.

## 2. Measurement arms

- **Arm A - full Romanica pack**: the launcher's normal pack, including `imperium-client`
  (RomanicaClient) and every bundled mod.
- **Arm B - pack without imperium-client**: the identical pack with `imperium-client.jar`
  removed from the mods folder. Nothing else changes (same mod list, same config, same
  world/scene, same settings).

**Mod-specific cost** is defined as the delta `Arm A - Arm B` on each metric (section 3).
A negative delta on FPS or a positive delta on frame time is a cost introduced by
RomanicaClient. Record the absolute per-arm numbers *and* the delta so a later fix can be
compared against the same delta definition.

## 3. Procedure

1. Cold start the client, join `play.romanica.net`, walk to the spawn-hub anchor, then
   **settle for 60 s** (let chunks, shaders-of-the-day, JIT and texture uploads finish;
   do not measure during settle).
2. Run the **20 s look-around path**: slowly yaw 360 degrees over 20 s (about 18 deg/s)
   at constant pitch 0, keeping the camera inside the hub plaza. No movement keys, no
   sprint, no jumping.
3. Repeat steps 1-2 for **3 runs per arm** (6 runs total). Drop the first run of each arm
   as warm-up; report the median of the remaining 2. If a run shows an obvious hitch
   (GC, chunk load, notification), discard it and re-run.
4. Record the spawn-hub anchor coordinates and the exact mod list + versions in the
   results table (section 5) so the scene can be reproduced.

## 4. Profiling commands

### 4.1 spark (in-game, preferred for hot-spot attribution)

spark must be installed in the pack (it is a common bundled mod; if absent, add it to the
baseline run only, not to the shipped pack). Commands, typed in chat:

```
/spark profiler start --timeout 60
# (perform the 20 s look-around path during the 60 s window)
/spark profiler stop
/spark health
```

- Output: spark writes the profile to `logs/spark/` (a `.sparkprofile` / HTML viewer link
  printed in chat and in `logs/latest.log`). Archive the whole `logs/spark/` folder and the
  chat-printed viewer URL for each run.
- `/spark health` prints TPS, MSPT and a thread summary; paste its output into the results
  table.
- Confirm which mod owns each hot method by reading the flame graph: methods whose package
  starts with `io.github.axolotlclient` are RomanicaClient; everything else is vanilla or
  another mod.

### 4.2 JFR (JVM-level, for allocation and GC)

Launch the client with a flight recording enabled (owner's launcher JVM args; agents do not
run this):

```
-XX:StartFlightRecording=filename=romanica-baseline.jfr,duration=120s,settings=profile
```

Or attach to an already-running client:

```
jcmd <pid> JFR.start name=romanica settings=profile filename=romanica-baseline.jfr
# after the run:
jcmd <pid> JFR.stop name=romanica
jcmd <pid> JFR.dump name=romanica filename=romanica-baseline.jfr
```

- Output: `romanica-baseline.jfr` in the working directory (or the path given). Inspect with
  Java Mission Control (JMC) or `jfr print --events jdk.ExecutionSample romanica-baseline.jfr`.
- Useful events: `jdk.ExecutionSample` (CPU hot methods), `jdk.ObjectAllocationInNewTLAB` /
  `jdk.ObjectAllocationOutsideTLAB` (allocation hot spots; ties to the "zero steady-state
  allocation in render/tick" budget), `jdk.GarbageCollection` (GC pauses -> frame spikes).

### 4.3 Frame-time capture (for 1% lows and spikes)

spark's `/spark tps` and the in-game F3 overlay give avg FPS; for per-frame data use either:

- spark's frame-time sampler if the pack exposes it, or
- the client's own `FrameTimeSampler` (see `versions/latest/.../util/FrameTimeSampler.kt`,
  sampled from `GameRendererMixin.axolotlclient$frameSampler` at
  `versions/latest/src/main/kotlin/io/github/axolotlclient/mixin/GameRendererMixin.kt:84-90`),
  which a gametest or a small probe can install via `FrameTimeSampler.install(...)`. The
  owner may install it from a debug build; production builds leave it idle (no consumer).

## 5. Metrics and formulas

Let `frameTime[i]` be the duration of frame `i` in milliseconds, captured over the 20 s
measured window (target ~1200 frames at 60 FPS).

- **Average FPS** = `1000 / mean(frameTime)` (equivalently frames / seconds).
- **1% low** = `1000 / percentile(frameTime, 99)` (the FPS equivalent of the worst 1% of
  frames; lower is worse). Report both the FPS figure and the underlying frame time.
- **p99 frame time** = `percentile(frameTime, 99)` ms.
- **Frame-time spike** = any frame whose `frameTime > max(2 * median(frameTime), 50 ms)`.
  Report spike count and the worst spike's duration. A single > 100 ms frame is always a
  spike regardless of median.
- **MSPT** (milliseconds per server tick) from `/spark health` or F3; relevant only on
  integrated/singleplayer, on multiplayer it reflects the client's tick handling.

**Thresholds for a "pass" on a change (per vision #9 / #3 budgets):**

- HUD render budget: all HUDs together <= 0.25 ms/frame.
- Menu open budget: <= 50 ms.
- A change is worth shipping only if it moves avg FPS or 1% low by a measurable amount on
  this scene; "no errors seen" is not a pass.

## 6. Results table template (owner fills in)

Status: **Not verified - numbers below are filled in by the owner on real hardware.** Agents
do not run the client and do not populate this table.

| Metric | Arm A (full pack) | Arm B (minus imperium-client) | Delta (A - B) |
|---|---|---|---|
| Average FPS | _ | _ | _ |
| 1% low (FPS) | _ | _ | _ |
| p99 frame time (ms) | _ | _ | _ |
| Frame-time spikes (count) | _ | _ | _ |
| Worst spike (ms) | _ | _ | _ |
| MSPT (ms) | _ | _ | _ |
| Settle/notes | _ | _ | _ |

Runs (median of 2 measured runs per arm): Arm A run2 = _, run3 = _; Arm B run2 = _, run3 = _.
Warm-up run discarded per arm.

Environment record: GPU _, CPU _, RAM _, driver _, OS _, launcher version _, pack version _,
spawn-hub anchor coords _, render distance 12, GUI scale 2, vsync off, framerate limit 260,
fullscreen/window _, graphics mode _, run date _.

Profiler artifacts: spark profiles (`logs/spark/`) and JFR files (`romanica-baseline.jfr`)
archived alongside this table when the owner completes the run.

## 7. Code-side hot-spot audit

Static audit of the main-thread / render-thread paths. Each entry: location, hypothesis,
and the profiler signal that would confirm or refute it. Package prefix
`io.github.axolotlclient` in spark flame graphs identifies RomanicaClient code.

### 7.1 HUD rendering

- `versions/latest/src/main/kotlin/io/github/axolotlclient/modules/hud/HudManager.kt:91-98`
  (`HudManager.render`): pushes a profiler section "Hud render" and, when enabled and not in
  the HUD editor, walks `sortedRenderOrder()` through `HudFrameCache.render`. Hypothesis: the
  z-sort plus per-entry `getTrueBounds`/signature work runs every frame even when nothing
  changed. Confirm: spark shows `HudManager.render` / `HudFrameCache.signature` high self-time.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/util/HudFrameCache.kt:96-140`
  (`HudFrameCache.render`): computes an EMA of frame time, a signature over all entries,
  and either records (re-runs every entry's render and captures state) or replays (re-submits
  captured runnables). Hypothesis: the record path dominates on cache invalidation (signature
  change, resize, expiry) and allocates the bucket lists; the replay path is cheap but still
  iterates all entries. Confirm: spark self-time split between `record` and `replay`; JFR
  allocation samples in `HudFrameCache.capture*`.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/mixin/InGameHudMixin.kt:83-90`
  (`onHudRender`, injected into `Hud.extractRenderState`): the single entry point that calls
  `HudManagerCommon.getInstance()!!.render(...)` every frame. Hypothesis: unavoidable per-frame
  cost; magnitude is what matters. Confirm: spark parent of all HUD time.

### 7.2 Per-frame / packet mixins

- `versions/latest/src/main/kotlin/io/github/axolotlclient/mixin/GameRendererMixin.kt:63-90`
  (`axolotlclient$worldMotionBlur`, `axolotlclient$hudBlur`, `axolotlclient$frameSampler`):
  three injections at `applyPostEffects` per frame; HUD blur runs `HudBlur.getInstance().render`
  unconditionally inside the injection (guarded only inside). Hypothesis: blur work runs every
  frame even when disabled. Confirm: spark shows `HudBlur.render` time when the option is off.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/mixin/TitleScreenMixin.kt:138-154`
  (`imperiumclient$v3TitleShell`): cancels vanilla `TitleScreen.init` and swaps to
  `ImperiumTitleScreen` on every title open. Hypothesis: one-shot cost on title open, not
  per-frame; low priority. Confirm: only shows in title-open samples.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/menu/ImperiumMenuScreen.kt:1644-1660`
  and `2051-...` (`extractRenderState` / `extractRenderStateV3`): large per-frame render
  with many small draw calls, hover-fade advancement, card layout. Hypothesis: menu-open
  cost; budget is <= 50 ms open. Confirm: spark during menu open only.

### 7.3 Title / menu rendering

- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/menu/ImperiumTitleScreen.kt:185-260`
  (`extractBackground` / `extractRenderState` / `drawBackdrop`): backdrop + account switcher +
  wordmark + circles + big buttons per frame on the title screen. Hypothesis: title screen is
  heavier than vanilla; confirm against vanilla title screen in Arm B.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/menu/ImperiumTitleScreen.kt:661-685`
  (`fetchPlayerCount`): fires once per process on a worker thread via `ThreadExecuter.scheduleTask`,
  HTTP GET to `https://romanica.net/api/server/status` with a 4 s timeout. Hypothesis: off-thread,
  should not affect frame time, but the `HttpClient` build and the parse run on the worker pool
  shared with other work. Confirm: spark thread view shows `HttpClient.send` on a worker thread,
  not the render thread; if it appears on the render thread, that is a bug.

### 7.4 ImperiumOnline

- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/online/ImperiumOnline.kt:79-110`
  (`onInitializeClient`): registers `ClientTickEvents.END_CLIENT_TICK` which runs every client
  tick (20/s) and, after init, every `SESSION_WATCH_TICKS` (100) ticks calls
  `watchSessionChange` (cheap reads of `Minecraft.getInstance().user`). Hypothesis: tick handler
  itself is cheap; cost is in the auth path. Confirm: spark shows `ImperiumOnline` tick time
  near zero except during auth.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/online/ImperiumOnline.kt:162-175`
  (`refreshLegionFallback`): calls `api.fetchLegion()` (HTTP) and on completion dispatches
  `Minecraft.getInstance().execute { ... }` to the client thread. Hypothesis: the client-thread
  dispatch is cheap but happens on the main thread; the HTTP runs on the worker pool. Confirm:
  spark shows the dispatch on the render thread at most once per disconnect/session change.

### 7.5 HTTP work

- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/menu/ImperiumTitleScreen.kt:661-685`
  (title player-count fetch) - see 7.3.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/changelog/ChangelogService.kt:82-120`
  (`refresh`): one-shot HTTP GET to `https://api.romanica.net/api/v2/changelog/list?product=client`
  on a worker thread with a 4 s timeout; parses with Gson. Hypothesis: off-thread; only runs
  when the title screen's "What's new" is interacted with. Confirm: no spark time on the render
  thread; worker-thread time only.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/media/SpotifyLocalPoller.kt:164-210`
  (`poll` / `scan` / `fetch`): when the Now Playing HUD is enabled, polls 9 loopback ports
  every 5 s, each with a 1.5 s timeout, on a dedicated single-thread scheduler + a
  `ThreadPoolExecutor(1,1,...)`. Hypothesis: default-off, so zero cost unless enabled; when
  enabled, the scan can block a worker thread for up to ~13.5 s (9 * 1.5 s) on a machine
  without Spotify. Confirm: spark shows `SpotifyLocalPoller.poll` only when the toggle is on.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/online/ClientApi.kt:168-200`
  (`authorizedGetSync`): blocking authorized GET on the worker executor, with a 401 re-auth
  retry. Hypothesis: runs only on explicit fetches (legion/cosmetics/balances/changelog); not
  per-frame. Confirm: spark shows it only around session/auth events.
- `common/src/main/kotlin/io/github/axolotlclient/util/ThreadExecuter.kt:14-46`: shared
  `ForkJoinPool(5, ...)` used by all of the above plus `NetworkUtil`. Hypothesis: a 5-thread
  pool shared across HTTP, auth and changelog can serialize if several fire at once, but does
  not affect the render thread. Confirm: spark thread-contention view; JFR thread-park events.
- `common/.../util/NetworkUtil.kt` (`createHttpClient`): builds a Methanol `HttpClient` per
  caller (title screen builds its own; ChangelogService builds its own; ImperiumOnline uses
  one per transport). Hypothesis: repeated `HttpClient` construction leaks selector threads;
  check `SpotifyLocalPoller` which was specifically fixed for this (one client per start cycle).
  Confirm: JFR shows selector-thread count growth across title-screen opens.

### 7.6 Other render-thread candidates

- `versions/latest/src/main/kotlin/io/github/axolotlclient/mixin/GameRendererMixin.kt` blur
  injections (see 7.2) and `versions/latest/src/main/kotlin/io/github/axolotlclient/modules/blur/HudBlur.kt`.
- `versions/latest/src/main/kotlin/io/github/axolotlclient/mixin/HandledScreenMixin.kt`,
  `ScreenMixin.kt` if the menu is open during measurement (it should not be).
- `versions/latest/src/main/kotlin/io/github/axolotlclient/modules/minimap/MinimapHud.kt` and
  `modules/hud/gui/hud/simple/WaypointsHud.kt`: per-frame world sampling / projection; likely
  the largest single HUD cost. Confirm: spark self-time in these classes.

## 8. Prioritized follow-up list (for #166)

Priority is by expected frame-time impact on the spawn-hub scene, highest first. Items are
candidates only; each must be validated by the owner's profiler run before work is scheduled.

1. **Minimap + Waypoints HUD per-frame cost** (7.6): largest expected single HUD cost; check
   whether `HudFrameCache` can cache the minimap (it reports `dynamicContent()` today? verify)
   or whether tile/entity sampling can be throttled.
2. **HUD cache record-path allocation** (7.1): reduce bucket-list allocation and signature
   recomputation; consider a cheaper fingerprint or dirty flag.
3. **Blur injection running when disabled** (7.2): guard `axolotlclient$hudBlur` with an
   enabled check before calling `HudBlur.render`, matching the motion-blur guard.
4. **Shared worker pool sizing / HttpClient reuse** (7.5): consolidate `HttpClient` instances
   and confirm 5 threads suffice; avoid selector-thread growth on title opens.
5. **Title screen render cost vs vanilla** (7.3): quantify; defer non-essential draws
   (player count line, unread dot) until data arrives.
6. **Spotify poller scan blocking** (7.5): only relevant when enabled; consider per-port
   shorter timeouts or async scan, but keep default-off.
7. **Menu open cost** (7.2): keep under 50 ms; profile `extractRenderStateV3` if the menu is
   opened mid-session.

## 9. Out of scope / not done here

- No code, build, CI or protected-area changes. No client launch, no FPS measurement by an
  agent. The results table in section 6 is intentionally empty pending the owner's run.
- Live measurement, spark/JFR execution and any optimisation are tracked by #166 and later
  issues; this document only establishes the plan and the audit.
