# "High-detail textures" — client ↔ launcher contract

The toggle has two halves that cannot change at the same moment:

- **Pack side (live):** enabling the EFFECTS pack above BASE in the resource pack
  selection, with a resource reload, while the game runs. The client owns this.
- **Mod side (next launch):** the OptiFine-feature mods (Entity Texture Features,
  Entity Model Features, PolyTone, Skyboxify; Continuity excluded by owner directive
  2026-10-25, Animatica has no 26.3 build yet) can only load at launch. The launcher
  owns this.

This doc is the contract both sides implement. The client half ships in
`versions/latest/.../imperium/textures/HighDetailTextures.kt`, pinned by
`HighDetailTexturesGameTest`. Written 2026-12-13; issue RomanicaClient#28 /
RomanicaLauncher#15.

## Client config key (in-game source of truth)

- Category: `rendering.highDetailTextures`, option `high_detail_textures.enabled`
  (`BooleanOption`, **default `false`**).
- Stored in the client's JSON config (`config/imperiumclient/axolotlclient.json`,
  profile-resolved) like every other option; survives restarts and config reloads.
- Shown in the Romanica menu as the "High-Detail Textures" card (Render category)
  and in All Settings under Rendering. Toggling it from either place takes the
  same path: the option's change listener calls
  `AxolotlClientConfigCommon.onHighDetailTexturesChanged(...)`, which the
  version side overrides to record the preference (below) and queue the pack
  application for the client tick.
- A missing or unreadable stored value leaves the default (`false`) in place —
  a fresh install is therefore off.

## Launcher preference file

On every change (including the value applied by a config load at startup) the
client writes, atomically (temp file + move in the same directory):

```
<gameDir>/romanica/high-detail-textures.json
```

```json
{"highDetailTextures":true}
```

Rules:

- **Client writes, launcher reads.** The launcher reads this file at launch; when
  it is present and holds a boolean, that value wins over the launcher's own
  stored `settings.game.highDetailTextures` and is adopted as the toggle state
  for resolving the feature mods (and, once the packs gate opens, the EFFECTS
  pack entry in `options.txt`).
- **Launcher toggle writes the same file** when it changes the setting from its
  own Settings UI, so the two never drift whichever side the player used last.
- Absent or malformed file → the launcher's stored setting stands (default off).
  The file is written on the next in-game toggle or load either way, so a
  malformed file is self-healing.
- The launcher must never write the client's JSON config; this file is the whole
  cross-process surface.

## Pack-side behaviour (client)

- Pack matching: a pack id whose file name (after the last `/`) contains
  `EFFECTS` (case-insensitive) is the high-detail pack; `BASE` likewise. Both are
  `file/<name>.zip` ids from the packs the launcher/server installs.
- On: EFFECTS is inserted directly above BASE in the selected list (appended
  last when no BASE is selected); off: EFFECTS is removed. Every other pack and
  its relative order is preserved. Resources reload only when the selection
  actually changed.
- Toggling on with no EFFECTS pack installed changes nothing mechanically; the
  player gets a "no high-detail pack found" notice (the launcher adds the pack
  at launch, gated on the packs-repo metadata fix).
- Toggling on while any of the feature mods is missing shows "takes full effect
  after a restart" — mods cannot load mid-game. Changes applied from a config
  load at startup are silent (no toast on every launch).
- The client does not touch the server-sent pack cache or the player's other
  pack choices.

## Status / leftovers

- Client: done (this change) — toggle, live pack apply, preference file,
  restart notice, gametest. **Not verified on a real PC:** the live reload
  against the real EFFECTS pack and its ordering above BASE, and the FPS/memory
  cost (issue item 5; CI renders in software).
- Launcher: the toggle and mod resolution already ship
  (`settings.game.highDetailTextures`, `app/assets/js/highdetail.js`); reading
  `romanica/high-detail-textures.json` at launch and writing it from the
  launcher Settings toggle is the remaining launcher-side work.
- Packs repo: BASE/EFFECTS metadata (`supported_formats`) still gates the
  launcher's `options.txt` writes; unchanged by this contract.
