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

### 0.2.0-beta.28

- Account and store: the menu now has a Store button and an Account screen that shows the cosmetics you own and your Denarius, Tokens, Beacons and Golden Coins balances, with a Refresh button and clear messages when you are offline or the account service cannot be reached. When a purchase is delivered, you'll see a message telling you what arrived and where to find it in your Account screen.
- Title screen and first join: the title screen has Singleplayer and Multiplayer buttons, a navy-and-gold backdrop, an account pill that shows Microsoft or Offline, and a "What's new" entry with an unread dot. On a Romanica server, a one-time first-join guide shows your key hints and where to find your rank, perks and the store; you can turn it off or show it again under First join in the client settings.
- Chat: type a sum like `=2*(3+4)` to see and send the result, right-click a chat line to copy it as text, formatted text or an image, drag over lines to select them and screenshot just that range, and use the new screenshot-chat keybind. Timestamps, compact counters, mentions and chat background are polished, and a damaged saved chat file no longer crashes the game when you join.
- Menu and HUD: the menu stays usable at GUI scale 3 and on narrow windows, with readable contrast on every panel tint and clearly different hover, focus, pressed and disabled states. Search finds settings by name, scrolls to the first match and keeps the full matched name on narrow and pinned cards. You can choose the Romanica or Minecraft UI font, HUD settings show a live preview, All Settings opens inside the menu and collects every client-wide option in one place, and the pause screen has Romanica Client and HUD Editor buttons.
- HUD editor and waypoints: edge handles resize in one direction while the opposite edge stays put, hovering an element shows its outline and name, holding Alt turns off snapping, and the editor has a new look. The Waypoints screen has a new theme, an add/edit form with "Use current position", redesigned rows with colour, location and distance plus show/hide, edit and delete buttons, and This world / All filters.
- More client pages: Profiles now live inside the client menu (switch, create, copy, delete, import/export and presets), along with a Legion page (name, level, members, power and member list when the server reports it), a Mods page listing every loaded mod, a Social section with a coming-soon message, and a Themes screen with Imperial, Dark and Light themes, custom themes and a colour picker.
- New options: Rank HUD with a toast when your rank changes, zoom smoothing and hide hand, chunk borders (mode, radius, Y offset, lock Y, see-through), block outline voxels and fade, TNT colour stage thresholds, a Macros module with saved slots that fire once per key press, a High-Detail Textures toggle in Render settings that saves your launcher preference, and performance options: an AFK frame limiter mode, a menu frame-rate cap, a HUD frame-rate cap on by default at 60, skipping rendering, muting sound or collecting memory while the game window is minimized, and visual hides or simplifications for holograms, mobs, sign text, chests, water, lava, hopper blocks, primed TNT and falling blocks.
- Fixes: the minimap no longer crashes after a size or shape change, keeps its textures after you disconnect, clamps out-of-range waypoints, and its fullscreen cursor no longer jumps. Nether coordinate conversion now leaves Y alone. Breadcrumbs stay keyed by server or world, bad server data no longer shows blank names or negative HUD numbers, rank perks load correctly, Romanica HUDs start in separate slots, empty Boosts and Legion HUDs shrink away, emotes reset on disconnect, and the Action bar time, title background and Shift-scroll settings now work.
- More fixes: Auto-fish and auto-click show a one-time AFK notice per server and turn off on disconnect, death or loss of window focus; blocked modules show the server's reason; sign and book edits the server refuses now show a short message; quality-of-life modules only show as blocked when the server actually denies them; the classic-theme Store and Account buttons are no longer hidden behind menu cards; the French menu is complete; keyboard users can move through menu cards and categories with a gold focus ring, and the focused card stays in view; the farming veto shows a "Kept the bottom block" toast; opening an element's settings from the HUD editor now always works, whichever menu category you viewed last; and a corrupt custom HUD layout file no longer stops the game from starting.
- Look, performance and cleanup: reusing a server resource pack no longer reloads every texture, menu hover fades are shorter (and off with reduced motion), menu, settings and title icons are sharp vector icons, the client no longer talks to the old upstream social service and its unused title-screen buttons and settings category are gone, the Frame Limiter steps aside when Dynamic FPS is installed, and HUDs and menus do less work each frame.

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
