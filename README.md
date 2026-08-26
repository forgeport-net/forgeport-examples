<p align="center">
  <img src="assets/forgeport-mark.svg" width="72" height="72" alt="Forgeport" />
</p>
<h1 align="center">Forgeport</h1>
<p align="center">L2J integrations and L2Off delivery-queue examples</p>
<p align="center">
  <a href="https://forgeport.net">forgeport.net</a> ·
  <a href="https://docs.forgeport.net">docs</a> ·
  <a href="https://docs.forgeport.net/docs/porting-guide">L2J integration guide</a>
</p>

---

Reference code for connecting a Lineage 2 server to Forgeport. The L2J examples use the public
connector core 2.0 API and keep all source-specific code in one `ForgeportIntegration.java` file.

## What's here

| Path | What it is |
| --- | --- |
| [`l2j/acis-409`](l2j/acis-409) | Complete single-file integration for a stock aCis 409 source |
| [`l2j/mobius-ct26-highfive`](l2j/mobius-ct26-highfive) | Complete single-file integration for L2J Mobius CT_2.6 (High Five) |
| [`l2off/portal_delivery`](l2off/portal_delivery) | Delivery queue schema and stored procedures for an L2Off extender |

## L2J responsibility boundary

Your `ForgeportIntegration.java` supplies only what depends on the game pack:

- database access;
- password verification and account SQL;
- character queries and domain-object mapping;
- live player and game-data lookups;
- the pack calls that add an item, skill or service.

The connector core supplies the Forgeport-specific behavior:

- connection lifecycle and protocol JSON;
- capability inference from builder registrations;
- catalog query matching and ranking;
- the `portal_command` journal and replay handling;
- safe delivery order, state transitions and result settlement.

There is no capability string list and no pack-owned command store. A delivery handler validates
the target and returns a prepared `Delivery.apply(...)`; the core records `APPLYING` before it runs
the actual game change.

## What these examples are not

- **Not prebuilt adapters.** Copy the closest integration into your source and verify every package
  name, database column and game API against your exact revision.
- **Not runtime pack detection.** The code is explicit and type-safe. Forgeport does not use
  reflection, classpath scanning or pack heuristics.
- **Not a substitute for an in-game test.** Run Connector check, then verify account linking and one
  real delivery in the game client before selling through the server.

## Further reading

- [Connect an L2J server](https://docs.forgeport.net/docs/l2j)
- [Install and integrate L2J](https://docs.forgeport.net/docs/porting-guide)
- [L2J features](https://docs.forgeport.net/docs/l2j/features)
- [Delivery safety](https://docs.forgeport.net/docs/architecture#delivery-safety)
- [Connect an L2Off / PTS server](https://docs.forgeport.net/docs/l2off)

## License

MIT - see [LICENSE](LICENSE). Use this code in your own server and adapt it to your source.
