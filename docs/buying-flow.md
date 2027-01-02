# Buying flow: store → delivery → grant → display

One written map of the real-money buying flow across the Romanica repos, from the #12
audit of 2026-12-22 ([audit comment](https://github.com/Romanica-MC/RomanicaClient/issues/12#issuecomment-7935508156)).
The owner priority is that buying works end to end; this map is the shared baseline
before code changes.

The chain, and who owns each hop:

```
romanica-frontend  romanica.net/store  ──►  PayNow hosted checkout
                                                  │  signed webhook
                                                  ▼
romanica-backend   /api/webhooks/paynow ──► fulfillment ──► delivery ledger
                                                  │  signed Redis-bus command
                                                  ▼
RomanicaPlugin     WebPanelCommandHandler ──► grant (PurchaseRegistry,
                                                  PendingGrantService, refunds)
                                                  │  no push channel yet
                                                  ▼
RomanicaClient     display (store link only today; no receipt, no toast)
```

## How to read the references

References are `repo path:line`, relative to each repo's root. They were checked on
2026-12-22 against these revisions:

| Repo | Branch | Commit inspected |
|---|---|---|
| [RomanicaClient](https://github.com/Romanica-MC/RomanicaClient) | `main` | `54b9fc45b` |
| [romanica-backend](https://github.com/Romanica-MC/romanica-backend) | `master` | `96b6e4a84` |
| [RomanicaPlugin](https://github.com/Romanica-MC/RomanicaPlugin) | `master` | `3687ff356` |
| [romanica-frontend](https://github.com/Romanica-MC/romanica-frontend) | `main` | `7eea1803e` |

Line numbers drift; the symbol or sentence named next to each reference is the
authoritative part. When this document and the code disagree, the code wins.

---

## 1. Store / purchase

**Owner:** romanica-frontend (storefront and checkout UX), romanica-backend (checkout
session and webhook intake), RomanicaPlugin (in-game `/store` entry).

### What exists

- The web storefront is `romanica-frontend src/app/store/page.tsx:1` (catalog, cart,
  legal copy, order history). Its checkout proxy is
  `romanica-frontend src/app/api/store/checkout/route.ts:4-38`, which forwards to the
  backend's `POST /api/store/checkout`.
- The backend creates the PayNow checkout session at
  `romanica-backend src/api/routes.ts:2149` (`api.post('/store/checkout', ...)`).
  Cart and gift checkouts sit beside it:
  `romanica-backend src/api/routes.ts:2373` (cart), `:2307` (gift),
  `:2149` (single product).
- PayNow calls back to `romanica-backend src/api/routes.ts:2463`
  (`POST /api/webhooks/paynow`), signature-verified by
  `romanica-backend src/paynow/webhookVerify.ts:8-41`.
- In game, the plugin's `/store` command opens the store GUI or falls back to the web
  store: `RomanicaPlugin src/main/java/net/imperiummc/economy/StoreGUI.kt:44-56`
  (API base + web-store URL), `:68-86` (`/store` command), `:218-266` (in-game
  checkout call to `/api/store/checkout` with the player's UUID).
- In the client, the only store entry is the title-screen icon:
  `RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/menu/ImperiumTitleScreen.kt:373`
  (opens the link), `:593` (`STORE_URL = "https://romanica.net/store"`), `:605` (the
  circle entry).

### What is missing

- The client opens a bare store URL and never hands over the player's name or account:
  `RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/menu/ImperiumTitleScreen.kt:373,593`.
  There is no in-game entry from the client beyond the title screen (same lines;
  #12 gap 5).
- No client-side order history: `ClientApi` knows only four paths,
  `RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/online/ClientApi.kt:64-67`
  (legion, cosmetics, balances, changelog) and the backend orders API is not reachable
  with a client token (hop 2).
- The storefront already promises an in-game confirmation:
  `romanica-frontend src/app/store/page.tsx:1697` ("You will see a confirmation
  message in-game") and `:1744`. The client cannot show one yet (hop 4).

---

## 2. Delivery

**Owner:** romanica-backend for the ledger and dispatch; RomanicaPlugin executes the grant.

### What exists

- The PayNow order webhook enters `fulfillPaynowOrder`
  (`romanica-backend src/paynow/fulfillment.ts:395`) from
  `romanica-backend src/api/routes.ts:2499-2505`. A dispatch failure returns HTTP 500
  so PayNow retries.
- Per order line, fulfillment claims the line, writes the delivery-ledger row, sends the
  signed Redis-bus command and records the outcome:
  `romanica-backend src/paynow/fulfillment.ts:307` (`claimOrderLine`),
  `:457` (claim), `:481` (`ledgerLineQueued`), `:493` (`sendCommandWithResponse`),
  `:502` (`ledgerLineExecuted`), `:507` (`ledgerLineFailed`).
- The delivery ledger vocabulary is
  `romanica-backend src/db/deliveryLedger.ts:137` (queued), `:198` (executed),
  `:203` (failed). Its schema and the M-01 warning are
  `romanica-backend src/db/migrations.ts:58`:
  `executed_at` set with `grant_verified_at` still null means "the command ran and we
  have NOT proven the player got the thing".
- Staff read and re-verify deliveries at
  `romanica-backend src/api/v2/deliveries.ts:117` (`GET /admin/deliveries`) and `:245`
  (`POST /admin/deliveries/{order_id}/reverify`). The header explains why
  `grant_verified_at` is the field that matters: `:5-9`, `:200-212`.
- The orders API is `romanica-backend src/api/v2/storeOrders.ts:55`
  (`GET /api/v2/store/orders`), reading `web_queue` web-shop rows plus PayNow history.
  It is gated by `requireSelfOrDelegated` at `:31`.
- Client tokens cannot call it. The exact-match allowlist is
  `romanica-backend src/middleware/gates.ts:270-278` and contains no store or orders
  route; `romanica-backend src/api/v2/me.ts:11-13` states that no `me/*` route is on
  that allowlist. An `mc_client` token gets `403 CLIENT_TOKEN_NOT_ALLOWED`
  (`gates.ts:295`).
- The outbound webhook fan-out is **not** the player delivery path:
  `romanica-backend src/webhooks/tailer.ts:1-5` describes best-effort pushes,
  `romanica-backend src/webhooks/deliver.ts:52` fans an event out to subscribers, and
  `romanica-backend src/webhooks/store.ts:174` queues the rows. Event types are in
  `romanica-backend src/webhooks/types.ts:9-29` (`order.delivered`, `subscription.updated`, ...).
  It is notification fan-out to subscribers, not the grant.
- The Denarius web-shop path is separate from real money: the plugin polls
  `web_queue` (`RomanicaPlugin src/main/java/net/imperiummc/web/WebQueueConsumer.kt:70,80,144`)
  and grants through
  `RomanicaPlugin src/main/java/net/imperiummc/web/WebGrantSinksImpl.kt:63,86`.

### What is missing

- Automatic proof of the grant. The ledger marks a line delivered when the plugin
  accepted the command (`romanica-backend src/db/deliveryLedger.ts:9-16`); verifying the
  player actually received the goods is a staff attestation through the reverify
  endpoint, not an automatic check
  (`romanica-backend src/api/v2/deliveries.ts:5-9,200-212`).
- Client access to its own order history while the orders API exists: blocked by the
  allowlist above (`romanica-backend src/middleware/gates.ts:270-278`,
  `romanica-backend src/api/v2/storeOrders.ts:31`).
- A failed claim-release can leave an orphan claim that suppresses a retry; the code
  reports it in the failure list rather than silently declaring success
  (`romanica-backend src/paynow/fulfillment.ts:467-470,489-509`).

---

## 3. Grant

**Owner:** RomanicaPlugin.

### What exists

- The signed bus commands are dispatched in
  `RomanicaPlugin src/main/java/net/imperiummc/network/WebPanelCommandHandler.kt:156-160`
  (`STORE_PURCHASE_AUREUS`, `STORE_PURCHASE_RANK`, `STORE_PURCHASE_CRATE_KEY`,
  `STORE_PURCHASE_BOOSTER`, `STORE_REFUND`).
- `PurchaseRegistryService` claims each transaction before granting, so a replayed
  command is a duplicate and moves no money: Aureus
  `RomanicaPlugin src/main/java/net/imperiummc/network/WebPanelCommandHandler.kt:683-691`,
  crate keys `:743-751`, rank `:817`.
- Offline buyers are covered by `PendingGrantService`
  (`RomanicaPlugin src/main/java/net/imperiummc/economy/PendingGrantService.kt:29`):
  queue at `:82`, flush on join at `:130,137`, atomic claim at `:179`, claim release
  when delivery fails at `:195`, per-type apply at `:212`. A paid grant is not dropped
  when a service is unavailable; it retries on the next join.
- Refunds and chargebacks revoke the original grant exactly once:
  `RomanicaPlugin src/main/java/net/imperiummc/economy/PurchaseRefundService.kt:40`
  (class), `:67` (claim → load → revoke → audit), `:89-93` (per-type revocation; an
  unrevokable product type is logged SEVERE for manual review).

### What is missing

- No push to the client that a grant happened. There is no grant or receipt channel
  (hop 4), so the player sees only the plugin's own chat/economy feedback.
- No automatic grant evidence into the backend delivery ledger. The plugin completes
  the command; the ledger's `grant_verified_at` stays null until staff attest it
  (`romanica-backend src/api/v2/deliveries.ts:5-9`).

---

## 4. Display

**Owner:** RomanicaClient (this repo). The backend owns the token allowlist and the
plugin owns any future push channel.

### What exists

- The store link:
  `RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/menu/ImperiumTitleScreen.kt:373,593,605`.
- A fetch layer for player data:
  `RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/online/ClientApi.kt:64-67`
  (paths), `:125-132`
  (`fetchCosmetics`, `fetchBalances`), `:225` (cosmetics parser).
- A cosmetics dispatcher seam, not a channel: `EmoteDispatch` holds the swap point
  (`RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/emotes/EmoteDispatch.kt:28-38`),
  the interface documents the future `imperiumclient:cosmetics` receiver
  (`RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/emotes/EmoteDispatcher.kt:26-29`),
  and the shell is described in
  `docs/media-and-emotes.md:28-44`.
- The live data channels are legion, boosts, cooldowns and a proposed grant channel:
  `RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/ImperiumChannels.kt:76-91`
  (registration), `:107-114`
  (reset on disconnect). `imperiumclient:grant` is registered client-side
  (see [`docs/purchase-grants.md`](purchase-grants.md)) but the plugin does not emit it yet;
  no receipt/order/cosmetics channel is registered.
- A purchase-grant toast exists for the proposed `imperiumclient:grant` payload
  (`PurchaseGrantReceiver`), but it can only fire once the plugin sends the channel. The other
  Imperium status toasts are the emote self-toast
  (`RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/emotes/LocalEmoteDispatcher.kt:48-53`)
  and high-detail texture messages
  (`RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/textures/HighDetailTextures.kt:137,142`).
- Rank/perks data on the `features` packet is dropped: `applyFeatures` reads only
  `version`, `allow`, `limited`, `deny` and `limits`
  (`RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/ImperiumClientSession.kt:113-157`).

### What is missing

- A grant/receipt channel receiver plus a toast or HUD line. This is what would make the
  storefront's "confirmation message in-game" promise
  (`romanica-frontend src/app/store/page.tsx:1697`) true. The client half is implemented
  defensively in `PurchaseGrantReceiver` / `imperiumclient:grant` (proposed payload, de-duped,
  reset on disconnect) — see [`docs/purchase-grants.md`](purchase-grants.md) — but it is held
  until the plugin defines and emits the grant channel (cross-repo).
- Any UI for cosmetics or balances. `fetchCosmetics` and `fetchBalances` have no
  callers: a repo-wide search for `fetchCosmetics(` / `fetchBalances(` returns only the
  declarations at
  `RomanicaClient versions/latest/src/main/kotlin/io/github/axolotlclient/imperium/online/ClientApi.kt:127,131`.
- Order history (needs the backend allowlist change) and an in-game store entry that
  carries the player identity (#12 gaps 3 and 5).

---

## What "proven end to end" will mean

A green test suite is not proof. The backend harness
(`romanica-backend src/test/store-sku-delivery-e2e.test.ts:1-20`) covers one SKU per
catalog product against a signed webhook, an in-memory D1 and a fake plugin: one
delivery row, one grant, no extra grant on replay, one revocation on refund or
chargeback. Its catalog guard is at `:343-355` and the per-SKU cases at `:375` (grant +
replay), `:408` (refund), `:425` (chargeback), `:448` (quantity), `:465` (rank quantity).
The harness says itself that it cannot prove PayNow, the real plugin or a real refund
(`:17-20`).

Proven end to end means the owner checklist in
`romanica-backend docs/store-owner-checklist.md` passes for a real purchase:

- `:24-39`: buy one SKU per order on a test account, copy the `pn-…` order id, and see
  exactly ONE item in `GET https://api.romanica.net/api/v2/admin/deliveries?product_id=<sku>`
  with `status: delivered`, `executed_at` set, the expected `sku_label`, and
  `commands_issued` starting with the expected command.
- `:32-35`: see the grant in game (online immediately, offline on next join).
- `:36-39`: refund the order in the PayNow dashboard and see the revocation in game,
  with a second refund being a no-op ("already refunded"), not a second clawback.
- `:41-43`: if the ledger is delivered but the grant is missing, that is M-01, reported
  with order id, UUID and plugin log. It is not "fixed".
- `:125-127`: a SKU with no record is still unverified, however green the suite is.

For the client half, there is nothing to prove yet: no grant channel and no receipt
UI exist (hop 4). Once they land, proof is a gametest that receives a grant payload and
shows the receipt, plus an owner screenshot of a real purchase showing it.

The ranked gaps this map feeds are in #12, gaps 1-9 of the 2026-12-22 audit comment:

| # | Gap | Owner | Hop |
|---|---|---|---|
| 1 | Rank-perks packet misread as an empty grant; rank/perks dropped | client | display |
| 2 | No player-rank HUD or rank-up feedback | client + plugin | display |
| 3 | `/api/v2/me/next-rank` exists but `mc_client` is not allowlisted | backend | delivery |
| 4 | No first-join guidance | client | display |
| 5 | Store reachable only from the title screen; no player-name handoff | client | store |
| 6 | Cosmetics/balances fetchable but not shown | client | display |
| 7 | No grant/receipt feedback | client + plugin | display |
| 8 | Prove store → command → grant end to end; the client sees none of it | backend + plugin | delivery + grant |
| 9 | Rank-up celebration: `PlayerRankUpEvent` exists server-side with no client push | plugin | display |

Source: [the ranked list in #12](https://github.com/Romanica-MC/RomanicaClient/issues/12#issuecomment-7935508156).
