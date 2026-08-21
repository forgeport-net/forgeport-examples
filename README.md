<p align="center">
  <img src="assets/forgeport-mark.svg" width="72" height="72" alt="Forgeport" />
</p>
<h1 align="center">Forgeport</h1>
<p align="center">GameBridge &amp; delivery-queue examples</p>
<p align="center">
  <a href="https://forgeport.net">forgeport.net</a> ·
  <a href="https://docs.forgeport.net">docs</a> ·
  <a href="https://docs.forgeport.net/docs/porting-guide">porting guide</a>
</p>

---

Reference code for wiring a Lineage 2 server into Forgeport — a hosted storefront and in-game
delivery platform for private servers. This repo exists so the code is readable and cloneable
without an account, not just printed on a doc page.

## What's here

| Path | What it is |
| --- | --- |
| [`l2j/acis-409`](l2j/acis-409) | Complete `GameBridge` implementation for a stock aCis 409 source |
| [`l2j/mobius-ct26-highfive`](l2j/mobius-ct26-highfive) | Complete `GameBridge` implementation for L2J Mobius CT_2.6 (High Five), verified end-to-end in the game client |
| [`l2off/portal_delivery`](l2off/portal_delivery) | The delivery queue schema and stored procedures an L2Off extender polls to hand items and skills to a live character |

## What this is not

- **Not a prebuilt adapter.** On L2J, Forgeport ships the connector core (auth, handshake,
  heartbeat, protocol) and the `GameBridge` interface — the bridge itself is source-specific code
  you own, adapted from these examples. Forgeport does not distribute or maintain an aCis or Mobius
  adapter.
- **Not certified for your revision.** These were verified against one specific checkout of each
  pack. A different revision, a modified schema, or a different extender build can differ in ways
  that are silent from the portal side — test every capability end-to-end, in the game client,
  before you sell through it.

## Further reading

The mechanics behind this code, written up as standalone guides on
[docs.forgeport.net](https://docs.forgeport.net/docs/guides):

- [Delivering items on L2Off without touching the game tables](https://docs.forgeport.net/docs/guides/l2off-delivery-without-touching-tables) —
  why the `portal_delivery` queue in this repo exists at all
- [Why a donation panel breaks when the player is online](https://docs.forgeport.net/docs/guides/donation-panel-online-player) —
  the idempotency journal the `GameBridge` examples are built around
- [What a donation panel actually costs](https://docs.forgeport.net/docs/guides/donation-panel-real-cost)
- [Choosing a donation panel for a Lineage 2 server](https://docs.forgeport.net/docs/guides/choosing-a-lineage-2-donation-panel) —
  where code like this fits among the options

## License

MIT — see [LICENSE](LICENSE). Use this code in your own server, modified however you need.
