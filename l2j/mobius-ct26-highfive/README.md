# Complete Mobius CT_2.6 High Five integration

This directory contains one type-safe `ForgeportIntegration.java` for a stock L2J Mobius CT_2.6
(High Five) checkout. It is the same complete example published in the
[Forgeport documentation](https://docs.forgeport.net/docs/examples/mobius-ct26-highfive).

The class contains only Mobius knowledge. Forgeport protocol JSON, capability inference, catalog
search, command replay and the `portal_command` journal are implemented by the connector core.

## Baseline assumptions

- Package root: `org.l2jmobius`
- Character identifier: `characters.charId`
- Passwords: SHA-1 digest encoded with Base64
- Live players: `World.getInstance().getPlayers()`
- Database: `DatabaseFactory`
- Item, skill and character-service changes: live player APIs

## What it registers

- game account verification and creation;
- online count, account characters and character skills;
- PvP, PK and level rankings;
- item and skill catalogs;
- item and skill delivery;
- rename, gender change and unstuck;
- the player-online event used to resume held delivery.

Forgeport advertises the matching capabilities automatically from these registrations.

## Install target

Copy the file to:

```text
java/org/l2jmobius/gameserver/portal/ForgeportIntegration.java
```

Add `portal-connector-core-2.6.0.jar` and `minimal-json-0.9.5.jar` to the build and runtime
classpath. Download the generated `portal.properties` from Forgeport Admin and place it in the
game-server configuration directory; do not commit its token here.

Wire the startup, EnterWorld and shutdown calls shown in the
[complete documentation](https://docs.forgeport.net/docs/examples/mobius-ct26-highfive), then build
and run a real in-game delivery test.
