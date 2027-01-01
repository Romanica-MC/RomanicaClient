# Alpine signed-chat compatibility on Minecraft 26.4

**Status: RESEARCH.** No code changes, no mitigation. Owner decision pending.
**Date:** 2026-12-20
**Context:** Owner work order 2026-12-19, item 1; tracked under #66 (26.4 preparation).
**Symptom as reported:** Alpine Client crashes on Minecraft 26.4 when a signed chat message arrives with custom formatting. Alpine is a third-party client; players on our server see the crash and may attribute it to us.

Every file:line below was checked against `main` at `88fabe072` (2026-12-19). Line numbers in the work order came from an older revision and have moved. The Minecraft facts were checked against the 26.4 client artifact cached by Fabric Loom (`net.minecraft:minecraft-merged-deobf:26.4`) and compared with 26.3 by the same `javap` dump; the method is in §6.

Labels used below: **[verified]** = read in this repo or in the 26.4 jar; **[inferred]** = reasoned from verified facts; **[not verified]** = open.

---

## 0. Summary

- In modern chat the signature covers the player's plain message content and message metadata (timestamp, salt, last-seen), **not** the display formatting. Colors, hover, click, insertion and font live in components the client builds for display. **[verified]** (§2)
- This client rewrites chat for display (timestamp, compact counter, own-name highlight) but passes the original `MessageSignature` through untouched. Its rebuilds preserve the original `Style`, and `Style.withColor` copies click/hover/insertion/font. **[verified]** (§1)
- So display-only compatibility options (B, C, E) do not weaken chat reporting **provided** the signed line keeps the full signed content and its signature, and any extra line contains decoration only. The original `PlayerChatMessage` is logged independently of the display component. **[verified]** (§2.3)
- Recommendation: **A now** (upstream report), **optionally C behind a config flag** once the owner captures Alpine's brand. Nothing built until the owner chooses. (§4)

---

## 1. What this client does with chat (facts from this repo)

### 1.1 The receive/rebuild path

`ChatHudMixin` wraps vanilla's `ChatComponent.addMessage(Component, MessageSignature, GuiMessageSource, GuiMessageTag)`:

| Location | What happens |
|---|---|
| `versions/latest/src/main/java/io/github/axolotlclient/mixin/ChatHudMixin.java:149-150` | `@WrapMethod(method = "addMessage")` / `onChatMessage(..., MessageSignature signature, GuiMessageSource source, ...)` |
| `ChatHudMixin.java:151` | Fires `ReceiveChatMessageEvent(false, contents.getString(), contents)` — the event carries the text and the component, **not** the signature |
| `ChatHudMixin.java:155-157` | A module may replace `contents` with `event.getNewMessage()` |
| `ChatHudMixin.java:161-163` | Optional empty-message filter drops blank lines |
| `ChatHudMixin.java:167` | Own-name ping runs on the untouched text |
| `ChatHudMixin.java:172-178` | Compact-chat stacking decision |
| `ChatHudMixin.java:182` | Own-name highlight |
| `ChatHudMixin.java:184-189` | Optional timestamp prefix |
| `ChatHudMixin.java:191-194` | Optional compact counter |
| `ChatHudMixin.java:196` | `original.call(contents, signature, source, tag)` — the signature is passed through unchanged |

### 1.2 The formatting we add

- **Timestamp** (`chat_timestamps`): `Component.literal("[" + LocalTime.now()... + "] ").withStyle(ChatFormatting.GRAY)` at `ChatHudMixin.java:186`, appended as a separate sibling before the message at `:187`.
- **Compact counter** (`compact_chat`): `Component.literal(" (x" + count + ")").withStyle(ChatFormatting.GRAY)` at `ChatHudMixin.java:193`, appended at `:192-194`.
- **Own-name highlight** (`name_highlight`): recursive rebuild of the component tree; matched literal segments get `style.withColor(ChatFormatting.GOLD)` at `ChatHudMixin.java:438`.
- Config definitions: `common/src/main/kotlin/io/github/axolotlclient/AxolotlClientConfigCommon.kt:386` (`compactChat`), `:402` (`chatTimestamps`), `:417` (`chatTimestampFormat`), `:421` (`chatNameHighlight`); registration at `:581-591`.

Everything above is client-side display work. It runs in our client only; it never reaches the server and cannot run inside Alpine.

### 1.3 Style and event preservation in the rebuild

- `ChatHudMixin.java:414`: `rebuilt = Component.empty().withStyle(component.getStyle());`
- `ChatHudMixin.java:417`: `rebuilt = MutableComponent.create(component.getContents()).withStyle(component.getStyle());`
- `ChatHudMixin.java:404`: untouched siblings are kept as `sibling.copy()`.
- `ChatHudMixin.java:436` and `:442`: non-matched text keeps the original `style`.
- `ChatHudMixin.java:438`: matched text uses `style.withColor(ChatFormatting.GOLD)`.
- **[verified]** in the 26.4 jar that `Style.withColor(TextColor)` constructs a new `Style` with the new color and copies `shadowColor`, `bold`, `italic`, `underlined`, `strikethrough`, `obfuscated`, `clickEvent`, `hoverEvent`, `insertion` and `font` (`javap -c ... net.minecraft.network.chat.Style`). Hover and click events therefore survive the highlight; only the color changes.
- The timestamp and counter are new gray literals without events, appended as siblings, so the original message's own style and events are not merged into them.

**Test coverage gap:** `versions/latest/src/test/java/io/github/axolotlclient/ChatGameTest.java` checks the timestamp is a gray sibling (`:90-95`) and that highlight keeps the visible text and tints it gold (`:118-123`), but no test asserts that click/hover events survive the rebuild. The suite's own coverage note is at `ChatGameTest.java:49-52`.

### 1.4 Rendering rule

`docs/dev-notes.md:42`: "Draw `Component`s as `(AxoText) component`, not `component.getString()`, or colours and formatting are lost."

Same rule in component terms: keep the `Component` tree (and therefore its `Style`s and events) intact; flattening to a string drops formatting.

### 1.5 Persistence path

`versions/latest/src/main/kotlin/io/github/axolotlclient/modules/chat/ChatHistoryCodec.kt`:

- `:60` encodes `message.content()` with `ComponentSerialization.CODEC` (`:131-133`), so styles and events round-trip; `:142-143` decodes with the same codec.
- `:135-137` falls back to plain `{text: ...}` if a component cannot be encoded (styling lost, line kept).
- `:89` restores `GuiMessage(..., content, null, source, null)` — the restored history has **no signature**, so it is display-only and cannot be reported.

---

## 2. What "signed chat with custom formatting" means on the wire (26.3/26.4)

### 2.1 Packet shape

`ClientboundPlayerChatPacket` in 26.4 **[verified]**:

| Field | Type | Covered by the signature? |
|---|---|---|
| `globalIndex` | `int` | No |
| `sender` | `UUID` | The sender UUID is in the `SignedMessageLink`, which is part of the signed payload |
| `index` | `int` | Yes, via the link |
| `signature` | `Optional<MessageSignature>` | It *is* the signature |
| `body` | `SignedMessageBody.Packed` | **Yes** |
| `unsignedContent` | `Optional<Component>` | No |
| `filterMask` | `FilterMask` | No |
| `chatType` | `ChatType.Bound` | No |

`SignedMessageBody` holds `String content`, `Instant timeStamp`, `long salt`, `LastSeenMessages lastSeen` **[verified]**. Its `updateSignature` feeds, in order: salt, timestamp (epoch seconds), the content's UTF-8 bytes with a length prefix, and last-seen **[verified]**. `PlayerChatMessage.updateSignature(Output, SignedMessageLink, SignedMessageBody)` is what verification uses **[verified]**.

So the signed part is: sender link + plain content string + timestamp + salt + last-seen. Styles are not in it.

### 2.2 Where the formatting comes from

- `PlayerChatMessage.decoratedContent()` returns `unsignedContent` when present, otherwise `Component.literal(signedContent())` **[verified]**.
- `ChatType.Bound.decorate(Component)` calls `ChatTypeDecoration.decorate(content, bound)` **[verified]**.
- `ChatTypeDecoration` is `translationKey` + `parameters` + `Style`; `decorate` builds `Component.translatable(translationKey, resolvedParameters...).withStyle(style)` **[verified]**.
- The parameters are selected from the bound `name` (sender display name) and optional `targetName`, plus the message content (`ChatTypeDecoration.resolveParameters`; `ChatTypeDecoration.Parameter` is the enum `SENDER`, `TARGET`, `CONTENT`) **[verified]**.
- The chat type's `Style` can carry click and hover events like any `Style`; vanilla's own chat types are minimal (`data/minecraft/chat_type/chat.json` has no style; `msg_command_incoming.json` is gray italic). A server can register a chat type with arbitrary style.
- `ChatListener.showMessageToPlayer` decorates the content first, then evaluates trust, then displays it **[verified]**.

The chat type is referenced as a `Holder<ChatType>` in the packet; the decoration itself lives in the `ChatType` registry entry. That the registry contents are synced from the server is **[inferred]** from the holder reference and the normal dynamic-registry design (not separately traced here).

### 2.3 Trust level and chat reporting

- `ChatTrustLevel.evaluate(message, decorated, now)`: no signature or expired → `NOT_SECURE`; `isModified` → `MODIFIED`; else `SECURE` **[verified]**.
- `isModified`: the decorated plain text must contain `signedContent()`; if `unsignedContent` is present, `containsModifiedStyle` only counts a **non-default font** as a modified style. Color, bold, hover and click do **not** make a message "modified" **[verified]**.
- `ChatListener.showMessageToPlayer` calls `ChatComponent.addPlayerMessage(decorated, signature, tag)` (`ChatListener` bytecode offsets 140-146 / 187-197) and then `logPlayerMessage(PlayerChatMessage, GameProfile, ChatTrustLevel)` (offsets 207-213) **[verified]**. The log gets the original `PlayerChatMessage`, independent of what the display component looks like.
- `LoggedChatMessage.Player` stores that `PlayerChatMessage` (`message()`), and `ChatReportContextBuilder.collectAllContext(ChatLog, ...)` / `trackContext(PlayerChatMessage)` build reports from the log **[verified]**.
- `ChatComponent.addServerSystemMessage` passes a `null` signature; `addPlayerMessage` passes the message signature **[verified]**.

Consequence **[inferred from the above]**: changing only the displayed component's styles or splitting decoration onto a separate system line does not remove anything from the report log, as long as the signed line still carries the full signed content and its signature.

### 2.4 26.3 versus 26.4

Comparing the same `javap` dumps for `PlayerChatMessage`, `SignedMessageBody`, `ChatType.Bound`, `ChatTypeDecoration`, `MessageSignature`, `GuiMessage`, `ChatComponent`, `ChatListener`, `ClientboundPlayerChatPacket` and `ClientboundSystemChatPacket` **[verified]**:

- No differences in the signed-chat classes or packets.
- The only differences are render-side in `ChatComponent`: 26.3 has `extractRenderState(GuiGraphicsExtractor, Font, int mouseX, int mouseY, int, DisplayMode, boolean)` and two restricted-message fields; 26.4 has `extractRenderState(GuiGraphicsExtractor, Font, int, DisplayMode, boolean)` and those fields removed.

This repo currently targets 26.3 (`versions/latest/build.gradle.kts:15`, `versions/latest/src/main/resources/fabric.mod.json:54`); 26.4 work is #66.

### 2.5 Explicit inferences and open points

- **Alpine's crash cause is [not verified].** Alpine is closed source and not in this workspace; we have no stack trace. Which component shape it chokes on is unknown.
- **The server's chat formatting pipeline is [not verified] here.** The ImperiumMC plugin is in another repo. We do not know whether its formatting arrives as a chat type style, as `unsignedContent`, or as separate system messages.
- **Alpine's client brand is [not verified].** See option C.
- The signature/decoration split above is verified for vanilla 26.4; plugins can only add components on top of the same packet fields.

---

## 3. Options

Each option is server-side unless stated otherwise. No option is implemented by this document.

### A. Do nothing server-side; report upstream to Alpine

**Status: FEASIBLE** (owner action; no repo change).

- **What changes where:** nothing. The owner reports the crash to Alpine through their support (their site is `alpineclient.com`; a quick web search found no public issue tracker). No client or plugin change.
- **Chat reporting/moderation:** unchanged.
- **Cost:** none for us.
- **Risk:** Alpine players stay broken until Alpine ships a fix, and may blame us meanwhile. But it ships no unverifiable mitigation.
- **Why it is viable:** the signed-chat wire format did not change between 26.3 and 26.4 in the classes checked (§2.4), so the crash is most likely in Alpine's own 26.4 handling of formatting it already receives. That is an inference, not a diagnosis.

### B. Keep the signature, strip risky style extras from the signed line only; render extras as a separate unsigned line

**Status: NEEDS SERVER-SIDE CHECK.**

- **What changes where:** the plugin's chat pipeline. The signed player line must be sent with plain decoration (simple chat type and/or no styled `unsignedContent`); the fancy formatting is sent as a separate `ClientboundSystemChatPacket`. Whether the plugin can do both, and which of the two channels currently carries its formatting, is unknown here.
- **Chat reporting/moderation weakened? No**, by argument: the signed line keeps the full signed content and the original `MessageSignature`; the original `PlayerChatMessage` is logged by `ChatListener` regardless of display (§2.3); reports are built from that log (`ChatReportContextBuilder`). The unsigned line carries decoration only, never the player's content. If any player content moved to the unsigned line, this answer would flip.
- **Cost:** medium (plugin work, chat-type configuration, a second message per line).
- **Risk:** formatting split across two lines; ordering and interleaving; the unsigned line cannot be deleted with the signed message (`ChatComponent.deleteMessage` matches `GuiMessage.signature` by equality) **[inferred from verified code]**; a blocked player's name in the unsigned line is not tied to the sender's signature; and it may not address the actual crash trigger.

### C. Per-client compatibility: simplify formatting only for Alpine clients

**Status: NEEDS OWNER** (capture Alpine's brand, decide on a heuristic) **and NEEDS SERVER-SIDE CHECK** (plugin branch).

- **What changes where:** server plugin only. It reads the joining player's brand and picks a simplified chat format for that player. No change in this repo.
- **Is the brand visible to the server?** Yes. The client sends `BrandPayload(ClientBrandRetriever.getClientModName())` in the configuration phase (`ClientHandshakePacketListenerImpl` bytecode) **[verified]**, and the server stores it (`ServerCommonPacketListenerImpl` → `ClientDebugInfo.setBrand`) **[verified]**. Paper exposes it as `Player#getClientBrandName()` (server-side API; **[not verified]** in our plugin repo).
- **This repo's brand state:** current `main` has **no `ClientBrandRetrieverMixin`**. `versions/latest/src/test/kotlin/io/github/axolotlclient/imperium/privacy/ClientBrandTest.kt:41-42` asserts it must stay absent and that the brand is "the loader's own (fabric)"; the test's comment (`:31-35`) says a previous brand singled players out and that the Romanica server uses `imperiumclient:` channels instead. Historical mentions of the old mixin are in `docs/reviews/2026-10-24-nitpicks.md:78` and `docs/reviews/2026-10-23-code-review.md:121`. `minecraft:brand` is an allowed channel in `LocalEnforcementGameTest.java:321`.
- **Spoofability:** the brand is a plain client-sent string. Any client can claim any value, and a player can hide or change it. It is a compatibility hint, not identification. It must never gate security or moderation.
- **Alpine's actual brand value:** unknown, **NEEDS OWNER** (join with Alpine and read it server-side, or from the server log/plugin).
- **Chat reporting/moderation weakened? No**, same argument as B: display-only, signature and log untouched.
- **Cost:** low-medium (one branch plus config).
- **Risk:** misclassification; breaks when Alpine changes its brand; a player can opt in or out; only worth it behind a default-off config flag.

### D. Server-wide compat-chat toggle

**Status: FEASIBLE** (plugin config; owner decides default).

- **What changes where:** plugin config flag; when on, all players get the simplified format. No client detection.
- **Chat reporting/moderation:** unchanged (display only).
- **Cost:** low implementation; high UX cost (everyone loses custom formatting).
- **Risk:** owner/player acceptance. Useful as a temporary switch if the crash becomes widespread.

### E. Signed plain text + decoration as an unsigned system line

**Status: NEEDS SERVER-SIDE CHECK.**

- **What changes where:** plugin sends the signed player chat with a plain chat type (full signed content, signature intact) and sends the decoration as a separate `ClientboundSystemChatPacket`.
- **Chat reporting/moderation weakened? No**, under the same constraint as B: the signed line must keep the full signed content and signature, and the unsigned line must contain decoration only. Under that constraint the report log is untouched (§2.3). Moving any player content to the unsigned line would weaken moderation and must not be done.
- **Cost:** medium-high (two packets per message, ordering, lifecycle).
- **Risk:** doubled lines; ordering; the decoration line survives message deletion (same signature-matching reason as B); system lines are not tied to the signed message's report context; players may copy the unsigned line; may not fix the crash.

---

## 4. Recommendation

1. **A now.** Report it to Alpine. It is the only action with no unverified server-side change and it fixes the bug at its source.
2. **Optionally C behind a config flag** (default off), only after the owner captures Alpine's brand and accepts that it is a spoofable heuristic.
3. **Do not build B, D or E yet.** B and E need server-side work and a reproduction that shows what Alpine actually chokes on; D penalizes every player. Any of them could still not fix the crash.

Nothing is to be built until the owner chooses.

---

## 5. Not verified

- Alpine's crash stack trace, the exact triggering component, and whether 26.4 specifically changed the failing path. No Alpine code, no 26.4 client run.
- Alpine's client brand string.
- The ImperiumMC plugin's chat formatting pipeline (chat type style vs `unsignedContent` vs system messages) and whether it can send companion system lines.
- Paper's exact API surface for reading the brand and for deleting/replacing chat lines.
- Registry sync of `ChatType` (inferred, not traced).

---

## 6. How the 26.4 facts were checked

Against the Fabric Loom cache artifact `net.minecraft:minecraft-merged-deobf:26.4`:

```
javap -p    -classpath <26.4 jar> net.minecraft.network.chat.PlayerChatMessage
javap -p    -classpath <26.4 jar> net.minecraft.network.chat.SignedMessageBody
javap -p    -classpath <26.4 jar> 'net.minecraft.network.chat.ChatType$Bound'
javap -p    -classpath <26.4 jar> net.minecraft.network.chat.ChatTypeDecoration
javap -p    -classpath <26.4 jar> net.minecraft.client.multiplayer.chat.GuiMessage
javap -p    -classpath <26.4 jar> net.minecraft.client.gui.components.ChatComponent
javap -p    -classpath <26.4 jar> net.minecraft.client.multiplayer.chat.ChatListener
javap -p    -classpath <26.4 jar> net.minecraft.network.protocol.game.ClientboundPlayerChatPacket
javap -p    -classpath <26.4 jar> net.minecraft.network.protocol.game.ClientboundSystemChatPacket
javap -c -p -classpath <26.4 jar> net.minecraft.network.chat.SignedMessageBody
javap -c -p -classpath <26.4 jar> net.minecraft.network.chat.Style
javap -c -p -classpath <26.4 jar> net.minecraft.client.multiplayer.chat.ChatTrustLevel
javap -c -p -classpath <26.4 jar> net.minecraft.client.multiplayer.chat.ChatListener
javap -c -p -classpath <26.4 jar> net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl
javap -c -p -classpath <26.4 jar> net.minecraft.server.network.ServerCommonPacketListenerImpl
```

The same dumps were made for `26.3` and compared line by line; the only differences are listed in §2.4. No Gradle run was needed for this document.
