---
name: romanica-client-mixin
description: Use when writing or changing a Mixin in RomanicaClient (Java or Kotlin), a mixin config, or a bridge shim: @Shadow safety, injection patterns, registration and gametest verification.
---

# RomanicaClient Mixin

Binding repo rules live in [AGENTS.md](../../../AGENTS.md) (CLAUDE.md only imports it).
This skill adds the mixin-specific patterns actually used in this repo.

## Before you start

- **Never launch Minecraft on the agent machine**: no `runClient`, no `runClientGameTest`
  (AGENTS.md:48). In-game proof comes from the `ci.yml` gametest job
  (`gh workflow run ci.yml --ref <branch>`, AGENTS.md:49) or from the owner's PC via
  [scripts/local-check.sh](../../../scripts/local-check.sh). Link the run and paste the
  count of gametests that ran; zero or "skipped" is a failure.
- **Do not deploy, change prices or touch the live server without the owner's explicit
  approval.** This client repo never changes live server state; server work happens in the
  plugin repo.
- One logical change per commit, conventional format (`fix:`, `feat:`, `chore:`).

## Layout and registration

- Client mixins: `versions/latest/src/main/java|kotlin/io/github/axolotlclient/mixin/**`
  (package `io.github.axolotlclient.mixin`), registered in
  `versions/latest/src/main/resources/axolotlclient.mixins.json`.
- Enforcement mixins: `.../imperium/enforcement/mixin/**`, registered in
  `imperiumclient-enforcement.mixins.json`.
- Bridge shims: `versions/latest/src/main/java/io/github/axolotlclient/bridge/mixin/**`,
  registered in `axolotlclient-bridge.mixins.json`.
- Every mixin class must be listed in the config's `client` array, and every config in
  `fabric.mod.json` `"mixins"` (versions/latest/src/main/resources/fabric.mod.json:43-48).
  A class missing from the config silently never applies.
- Config conventions: `compatibilityLevel: JAVA_25`, `injectors.defaultRequire: 1`,
  `mixinextras.minVersion: 0.5.0` (axolotlclient.mixins.json).
- Subpackage classes are listed relative to the config `package`, e.g.
  `"api.JoinMulitplayerScreenMixin"` or `"skins.SkinTextureDownloaderAccessor"`.

## @Shadow rules (binding, from AGENTS.md:55-57)

- Kotlin shadow properties are **private**:
  `@Shadow private var nameEdit: EditBox? = null` (AddServerScreenMixin.kt:36-37).
- A public shadow generates getters/setters that Mixin merges into the target and that
  **replace real methods**: `setLevel` overwrote `Minecraft.setLevel` and crashed every
  world join (fixed in beta.21).
- No real initial values: shadow initialisers are merged into the target's constructors.
- `@JvmField` may stay public only with a comment saying why
  (GameOptionsMixin.kt:39, ToastManagerMixin.kt:55).
- When unsure, export the mixed classes (`-Dmixin.debug.export=true`) and inspect them
  with `javap` before claiming a mixin is safe.

## Injection patterns in use

- `@WrapOperation` is the default for call sites: wrap the call, fall through to
  `original.call(...)`. CompactItemCountMixin.kt:46 wraps `String.valueOf`; its comment
  (lines 39-41) records why: two `@Redirect`s on one call site are a hard Mixin failure
  that crashed every launch (2026-10-25).
- `@WrapMethod` wraps a whole method: CameraMixin.kt:96 on `calculateFov`, calling
  `original.call(partialTicks)`.
- `@Redirect` only when you intentionally do not call the original:
  ToastInstanceMixin.kt:45-52 (comment says why, returns a computed value).
- `@Inject` for hooks: CameraMixin.kt:105 (`At("INVOKE", ordinal = 0)`), cancellable when
  consuming: BossBarHudMixin.kt:37.
- `@ModifyArg` for one argument: MouseMixin.kt:52-56. `@ModifyExpressionValue` for a
  constant/expression: ToastInstanceMixin.kt:62.
- `@Accessor` / `@Invoker` for private state and methods: MinecraftClientAccessor.java:44
  (`@Accessor("fps")`), :54 (`@Invoker("startUseItem")`), `@Mutable` setters at :64-66.
  Interface accessor mixins need no class body: EditBoxAccessor.kt:32-33.
- `@Unique` on members you add, named with the `axolotlclient$` prefix:
  ToastInstanceMixin.kt:42-43 (178 such names in the Kotlin mixins).
- `@Shadow @Final` for final target fields: CameraMixin.kt:58-60.

## Bridge shim policy

- `common/` declares the stable bridge API; the version module fills it in with a mixin
  into that own class. Example: `AxoKeys` has placeholder values in common
  (`BridgeUtil.noImplValue()`), and AxoKeysMixin.java:36
  (`@Mixin(value = AxoKeys.class, remap = false)`) injects into `<clinit>` (lines 79-90) to
  set the 26.3 constants.
- `remap = false` is required because the target is ours, not a Minecraft class.
- `BridgeValidationPostprocessor` (config `plugin`, axolotlclient-bridge.mixins.json:5)
  validates in dev that every `@RequiresImpl` method is implemented; add the API in
  common and the implementation in the version mixin instead of leaking version-specific
  types into common.
- Keys are `InputConstants` (SDL codes), never GLFW.

## Version-specific traps (details in docs/dev-notes.md)

- Input is SDL-numbered: mouse left = 1, middle = 2, right = 3. Use
  `InputConstants.MOUSE_BUTTON_LEFT/RIGHT`, never `0`/`1` ([dev-notes.md](../../../docs/dev-notes.md) Input).
- Draw `Component`s as `(AxoText) component`, not `getString()`, or colours are lost;
  screens render through `GuiGraphicsExtractor` (dev-notes.md Rendering).
- Server plugin messages are bare UTF-8 JSON: read with `ImperiumIntegration.RAW_UTF8`,
  not a length-prefixed/NBT codec, or the player is disconnected (dev-notes.md Server protocol).
- The enforcement interceptor's replace-vs-refuse policy is
  [enforcement-policy.md](../../../docs/enforcement-policy.md); amend it in the same change
  when adding a replace case.

## Verify

- `./gradlew :latest:build` (Windows PowerShell: `.\gradlew.bat :latest:build`) compiles
  without launching the game (AGENTS.md:48).
- In-game proof: the `ci.yml` gametest job runs
  `./gradlew :latest:runClientGameTest` (.github/workflows/ci.yml:109), or
  `scripts/local-check.sh` on the owner's PC. The Loom run config is `clientGameTest`
  (versions/latest/build.gradle.kts:34).
- Never run `runClientGameTest` on the agent machine.
- `defaultRequire: 1` makes a missed injection fail loudly, but a green build still does
  not prove the mixin applied: check the gametest log for exceptions.
