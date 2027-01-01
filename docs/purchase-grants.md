# Purchase grant delivery (client half)

Status (2026-12, issue #98): the client half is implemented defensively. The plugin does not
emit a grant channel yet (RomanicaPlugin owns the grant); this document is the proposed contract
so both sides can converge. Until the plugin sends it, nothing is delivered in-game.

## Channel

- **Name:** `imperiumclient:grant` (Bukkit plugin-messaging channel, namespace `imperiumclient`,
  path `grant`), clientbound.
- **Codec:** bare UTF-8 JSON, same as the other `imperiumclient:*` data channels (see
  `ImperiumChannels` / `ImperiumIntegration.RAW_UTF8`).
- **Parsing:** lenient — a malformed packet is logged and dropped, never a disconnect. Unknown
  JSON fields are ignored.

## Proposed payload

```json
{"type":"grant","id":"<unique-id>","item":"<display name>"}
```

Fields:

| field | required | meaning |
|---|---|---|
| `type` | no (but if present must be `"grant"`) | message kind; unknown types are ignored |
| `id` | yes, non-blank string | unique delivery/grant id, used for de-duplication |
| `item` | yes, non-blank string | player-facing item/product name shown in the toast |
| `name` | alias | accepted as an alias for `item` |

Examples the client accepts:

```json
{"type":"grant","id":"order-123:line-1","item":"Romanica+ Monthly"}
{"id":"abc","name":"2x Loot Key"}
```

Examples the client ignores (no toast): malformed JSON, missing/blank `id`, missing/blank
`item`/`name`, `{"type":"something-else",...}`.

## Client behaviour

- On a valid, **new** grant the client shows a toast: "Your purchase arrived" with the item name
  and a prompt to open the Account screen (issue #87) to view it.
- **De-duplication:** grants are de-duped by `id` for the lifetime of the connection. The same
  `id` received twice in one session shows one toast.
- **Disconnect/reconnect reset:** the seen-id set is cleared on disconnect (`ImperiumChannels`
  resets `PurchaseGrantReceiver`), so a reconnect starts fresh and does not replay old toasts.
  (A server that re-sends an already-delivered grant after a reconnect would show it again; the
  server side should therefore only send a grant once per delivery, and the id should be stable
  per delivery so in-session retries are harmless.)
- No purchase, no mutation, no acknowledgement is sent by the client; this is a display-only
  receiver.

## Ownership / cross-repo

- **Plugin (RomanicaPlugin):** owns the actual grant and is the source of truth. It should emit
  this payload after a grant is delivered (see `docs/buying-flow.md` hop 4 / gap 3). The channel
  name and payload shape above are the client's proposed contract; coordinate there before
  changing either side.
- **Client (this repo):** `io.github.axolotlclient.imperium.grants.PurchaseGrantReceiver`
  (parse/dedup/reset) wired in `ImperiumChannels`.
- **Backend/frontend:** unchanged by this client half.

## Verification

- Unit tests: `PurchaseGrantReceiverTest` (payload parsing, de-duplication, disconnect/reset).
- Not verified here: in-game toast rendering/click behaviour (no `runClient` on the agent
  machine; needs owner-PC / manual verification) and end-to-end delivery against a real plugin
  channel (plugin channel not defined yet).
