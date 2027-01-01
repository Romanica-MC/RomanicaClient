# Changelog

All notable changes to Romanica Client are documented in this file. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/): an `Unreleased` section on top,
then one section per release, newest first. Release headings are plain `### <version>`
(with no date suffix) so a section extractor for the old `### <version>` shape keeps
working; each release's bullets must follow its heading directly, one `- ` bullet per
line, with no wrapped continuation lines.

Only releases from `0.2.0-beta.25` onward are listed here. Earlier Romanica betas carried
no entries, and the pre-Romanica upstream AxolotlClient history (formerly in this file) is
not reproduced — see the upstream project for it. Romanica Client is built on
[AxolotlClient](https://codeberg.org/AxolotlClient/AxolotlClient-mod) by moehreag and
contributors, and is licensed under the LGPL-3.0 like upstream (see `LICENSE`); Romanica
names, logos and artwork are not covered by the LGPL. Romanica Client is not an official
Minecraft product and is not approved by or associated with Mojang or Microsoft.

## Unreleased

### Added
- Added Imperium Client and HUD Editor buttons to the pause screen

- A "What's new" entry on the title screen with an unread dot (issue #28).
- A rank HUD showing your donor rank on Romanica, with a toast when your rank changes (issue #84).
- A one-time first-join guide on the Romanica server: your key hints and a short card on rank, perks and the store, shown once per player and server (issue #85).
- New performance options in the Performance settings: an AFK frame limiter mode, a menu frame-rate cap, skipping rendering, muting sound or collecting memory while the game window is minimized, a HUD frame-rate cap on by default at 60, and visual hides or simplifications for holograms, mobs, sign text, chests, chest lids, water, lava, hopper blocks, primed TNT and falling blocks.

### Changed

- Rejoining a server whose resource pack did not change no longer reloads every texture: the identical pack stays loaded between sessions until a server sends a different one (issue #125).
- Upstream AxolotlClient social API is hard-disabled at compile time (`Constants.ENABLED=false`): no socket or HTTP traffic to `api.axolotlclient.com`, and its config category is no longer shown. The upstream news/version-check button, if ever shown, now links to romanica.net.

### Fixed

- The server's rank-perks packet is now read into the session (donor rank and unlocked perks) instead of being treated as an empty feature grant that replaced the module grants it precedes.
- The gametest gate now fails when fewer client gametests run than the suite registers.
- Searching for a setting keeps its full name on the module card's tag, even on narrow cards.
- A pinned module's card now names the setting a search matched; the pin stays marked by its own icon.
- Keyboard users can now see which menu button is selected: focused buttons draw a distinct 2 px gold focus ring.

### 0.2.0-beta.27

- Sign-in now uses Romanica's own Azure app instead of upstream AxolotlClient's.
- Stored sign-in tokens are now encrypted with Windows DPAPI.
- Romanica client channels now stay off other servers.
- The client now reports the plain Fabric client brand to servers.
- Fixed a crash when a packet went out before the connection had an address.
- Fixed the minimap not refilling edges exposed by movement at the full budget.
- Release pipeline: tagged releases are gated on the jar-version check and the full client gametest suite, and a release can also be run by hand from `main`.

### 0.2.0-beta.26

- Completed the German, Spanish and Brazilian Portuguese translations, and stopped shipping the incomplete 3-key French file.
- Compact item counts now compose with ViaFabricPlus.
- The signed-in player's head is now drawn on the title screen.
- Missing skins are no longer refetched on every frame.
- Perf: menu icons resolve once per entry at first render instead of ~80 substring checks per visible card per frame.
- Perf: the cannon live-TNT scan moved from the render hook to the client tick.
- Perf: the minimap uses a rolling refresh instead of the 40-tick rescan burst.
- Perf: `ImperiumMenu` text is cached per frame instead of re-translated, and the HUD render-order list is reused instead of copied per frame.
- Branding/metadata: mod-menu source and issue links point at Romanica-MC/RomanicaClient, log lines and the legion highlight tooltip say Romanica, and the jar is built as `RomanicaClient`.
- Release hygiene: stopped publishing builds to upstream AxolotlClient's Modrinth and CurseForge projects, checks that the release jar's version equals the tag, and fails the build when a test task discovers no tests.

### 0.2.0-beta.25

- Fixed sign-in failing to unwrap the backend's `{data:{...}}` response envelope.
- The build version now tracks the `0.2.0-beta` release line (it reported `0.1.0-alpha.1` while releases were already on beta.24).
