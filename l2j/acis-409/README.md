# aCis 409 — Forgeport GameBridge example

A complete `GameBridge` implementation for a stock aCis 409 source: the composition class
(`AcisGameBridge.java`) plus every helper it delegates to. This is the exact code printed on
[docs.forgeport.net/docs/examples/acis-409](https://docs.forgeport.net/docs/examples/acis-409),
kept here as real, compilable files instead of a doc page.

Forgeport does not distribute or maintain an aCis adapter — this is a model to adapt to your own
revision, not a drop-in. Verify every API and database call against your exact source before
deployment.

## Baseline assumptions

- Package root: `net.sf.l2j`
- Character identifier: `characters.obj_Id`
- Passwords: aCis bcrypt
- Live players: `World.getInstance().getPlayers()`
- Database: the aCis connection pool
- Grants and character services: online characters only

## Capabilities advertised

```
VERIFY_GAME_CREDENTIALS
CREATE_GAME_ACCOUNT
GET_SERVER_STATUS
GET_ONLINE_COUNT
LIST_ACCOUNT_CHARACTERS
LIST_CHARACTER_SKILLS
LIST_RANKINGS
SEARCH_GAME_CATALOG
SEARCH_SKILL_CATALOG
DELIVER_ITEM_GRANT
DELIVER_SKILL_GRANT
CHARACTER_SERVICES
PLAYER_ONLINE_EVENT
UNSTUCK_CHARACTER
```

## Files

| File | Responsibility |
| --- | --- |
| `AcisGameBridge.java` | The composition class — implements `GameBridge`, delegates to everything below |
| `CharacterLister.java` | `LIST_ACCOUNT_CHARACTERS` |
| `CharacterSkillLister.java` | `LIST_CHARACTER_SKILLS` |
| `RankingLister.java` | `LIST_RANKINGS` |
| `GameCredentialVerifier.java` | `VERIFY_GAME_CREDENTIALS` |
| `GameAccountCreator.java` | `CREATE_GAME_ACCOUNT` |
| `CatalogSearcher.java` | `SEARCH_GAME_CATALOG` |
| `SkillCatalogSearcher.java` | `SEARCH_SKILL_CATALOG` |
| `Unstucker.java` | `UNSTUCK_CHARACTER` |
| `PortalCommandStore.java` | The replay-safe grant journal (`APPLYING` → `APPLIED`) |
| `GrantApplier.java` | `DELIVER_ITEM_GRANT`, `DELIVER_SKILL_GRANT`, and `CHARACTER_SERVICES` |

## Install target

```
aCis_gameserver/java/net/sf/l2j/gameserver/portal/AcisGameBridge.java
```
(and the rest of these files alongside it, same package.)

Wire it up per [the porting guide](https://docs.forgeport.net/docs/porting-guide) and
[Architecture](https://docs.forgeport.net/docs/architecture).
