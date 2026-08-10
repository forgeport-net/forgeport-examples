# portal_delivery — the L2Off delivery queue

`Cached.exe` builds its item registry in memory at startup and keeps every loaded character's
inventory there too — it never re-reads either while it runs, so **no external write reaches a
player on a live server**, not the inventory table, not the skill table, and not mail. Delivery on
an L2Off (retail-binary) server therefore has to be a handoff into the game server process, not a
database write, which is what this queue is for.

Full write-up, including why an SQL insert silently fails and the three-way pending/expired/refused
decision tree: [docs.forgeport.net/docs/l2off](https://docs.forgeport.net/docs/l2off#delivery-goes-through-the-game-server).

## How it works

1. The Forgeport connector inserts a job into `portal_delivery` and reports the purchase **queued**.
2. Your extender polls the table on a timer, for each **online** character (`lin_PortalDeliveryAsk`).
3. It grants the item, skill, rename, gender change, or unstuck to the live player object, then
   acknowledges the job (`lin_PortalDeliveryDone`) — `refused_code = NULL` if it applied, or the
   reason if it declined.
4. The connector reads consumed rows back and settles the purchase as delivered or refused.

`schema.sql` in this folder is the complete table, indexes, and both stored procedures — copy-paste
runnable against the pack's world database.

## Read before you run this

- **`SET QUOTED_IDENTIFIER ON` is not optional.** The filtered unique index on `command_id` requires
  it at creation time, and CacheD's ODBC connection runs with the setting OFF. Both procedures in
  `schema.sql` are created under `QUOTED_IDENTIFIER ON` deliberately — SQL Server stores the setting
  with the module and applies it at execution regardless of the caller's session. Skip this and the
  acknowledging `UPDATE` fails silently, the row is never consumed, and the player is handed the
  same item again on *every poll*.
- **Dedupe is keyed on `command_id`, not on order.** A bundle purchase is several delivery commands
  on one order; keying dedupe on the order silently drops every item after the first.
- **This schema is a starting point, not a certified fit for your pack.** Table/column names,
  extender opcodes, and whether a delivery queue is even collected all vary between L2Off installs.
  Test every capability end-to-end, in the game client, before you sell through it.
