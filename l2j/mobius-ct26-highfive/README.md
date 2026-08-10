# Mobius CT_2.6 (High Five) — Forgeport GameBridge example

A complete `GameBridge` implementation for a stock L2J Mobius CT_2.6 (High Five) checkout: the
composition class (`MobiusGameBridge.java`) plus every helper it delegates to. This is the exact
code printed on
[docs.forgeport.net/docs/examples/mobius-ct26-highfive](https://docs.forgeport.net/docs/examples/mobius-ct26-highfive),
kept here as real, compilable files instead of a doc page.

Verified end-to-end on a stock Mobius CT_2.6 (High Five) checkout: connector check passed, and
account linking, item and skill delivery, rename, gender change, unstuck, and account creation were
all confirmed in the game client. Forgeport does not distribute or maintain a Mobius adapter — this
is a model to adapt to your own revision, not a drop-in.

## Baseline assumptions

- Package root: `org.l2jmobius`
- Character identifier: `characters.charId`
- Passwords: SHA-1 digest encoded with Base64
- Live players: `World.getInstance().getPlayers()`
- Database: `DatabaseFactory`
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
| `MobiusGameBridge.java` | The composition class — implements `GameBridge`, delegates to everything below |
| `CharacterLister.java` | `LIST_ACCOUNT_CHARACTERS` |
| `CharacterRows.java` | Shared row-mapping helper used by the listers |
| `CharacterSkillLister.java` | `LIST_CHARACTER_SKILLS` |
| `RankingLister.java` | `LIST_RANKINGS` |
| `GameCredentialVerifier.java` | `VERIFY_GAME_CREDENTIALS` |
| `GameAccountCreator.java` | `CREATE_GAME_ACCOUNT` |
| `CatalogSearcher.java` | `SEARCH_GAME_CATALOG` |
| `SkillCatalogSearcher.java` | `SEARCH_SKILL_CATALOG` |
| `SkillData.java` | Skill catalog accessor used by the skill delivery and search paths |
| `Unstucker.java` | `UNSTUCK_CHARACTER` |
| `PortalCommandStore.java` | The replay-safe grant journal (`APPLYING` → `APPLIED`) |
| `GrantApplier.java` | `DELIVER_ITEM_GRANT`, `DELIVER_SKILL_GRANT`, and `CHARACTER_SERVICES` |

Wire it up per [the porting guide](https://docs.forgeport.net/docs/porting-guide) and
[Architecture](https://docs.forgeport.net/docs/architecture).
