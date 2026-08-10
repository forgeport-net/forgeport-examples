-- portal_delivery queue: the handoff between the Forgeport L2Off connector and
-- your extender. See ../README.md and the full write-up at
-- https://docs.forgeport.net/docs/l2off#delivery-goes-through-the-game-server
--
-- Both procedures must be created with QUOTED_IDENTIFIER ON — see the warning
-- in README.md. CacheD's ODBC connection runs with it OFF, and the filtered
-- unique index below requires it ON for every INSERT and UPDATE against the
-- table, so the setting has to be baked into the modules, not the caller.

SET QUOTED_IDENTIFIER ON;
GO

CREATE TABLE portal_delivery
(
    job_id      INT IDENTITY(1,1) NOT NULL,
    char_id     INT               NOT NULL,
    kind        TINYINT           NOT NULL DEFAULT (0),  -- 0 item, 1 skill, 2 gender, 3 rename, 4 unstuck
    target_id   INT               NOT NULL,              -- item id, or skill id
    amount      INT               NOT NULL,              -- item count, skill level, or gender
    enchant     INT               NOT NULL DEFAULT (0),
    target_name NVARCHAR(24)      NULL,                  -- kind 3, the new name
    loc_x       INT               NULL,                  -- kind 4, the destination
    loc_y       INT               NULL,
    loc_z       INT               NULL,
    command_id  NVARCHAR(64)      NULL,                  -- the grant command that queued it; a bundle is one row per command
    refused_code NVARCHAR(64)     NULL,                  -- NULL once applied, the reason if declined
    reported_at DATETIME          NULL,                  -- written by the connector, not by you
    consumed    TINYINT           NOT NULL DEFAULT (0),  -- 1 once the server decided, either way
    created_at  DATETIME          NOT NULL DEFAULT (GETDATE()),
    consumed_at DATETIME          NULL,
    CONSTRAINT PK_portal_delivery PRIMARY KEY CLUSTERED (job_id)
);

CREATE NONCLUSTERED INDEX IX_portal_delivery_pending
    ON portal_delivery (char_id, consumed) INCLUDE (target_id, amount, enchant);

-- Same grant, retried, inserts nothing instead of delivering twice. Filtered, so the rows a
-- statement of yours writes without a command_id are unaffected.
CREATE UNIQUE INDEX ux_portal_delivery_command
    ON portal_delivery (command_id) WHERE command_id IS NOT NULL;
GO

-- Column order is the contract: the CacheD side binds positionally, and it binds without
-- indicator variables, so a NULL anywhere in the result set fails the fetch with ODBC 22002
-- before the row reaches the handler. The ISNULLs are load-bearing: only a rename fills
-- target_name and only an unstuck fills the coordinates, so every item and skill job carries
-- NULLs in those columns, and returning them raw delivers nothing at all.
CREATE PROCEDURE lin_PortalDeliveryAsk @char_id INT
AS
SET NOCOUNT ON;
SELECT job_id, char_id, CAST(kind AS INT), target_id, amount, enchant,
       ISNULL(target_name, N''), ISNULL(loc_x, 0), ISNULL(loc_y, 0), ISNULL(loc_z, 0)
FROM   portal_delivery
WHERE  char_id = @char_id AND consumed = 0
ORDER BY job_id;
GO

-- consumed = 0 in the WHERE is what makes a repeated acknowledgement harmless.
-- @refused_code is how the server's decision reaches the portal: the extender passes NULL for
-- a job it applied and the refusal code for one it declined, and the connector reports the
-- purchase delivered or refused accordingly.
CREATE PROCEDURE lin_PortalDeliveryDone @char_id INT, @job_id INT, @refused_code NVARCHAR(64)
AS
SET NOCOUNT ON;
UPDATE portal_delivery
SET    consumed = 1, consumed_at = GETDATE(), refused_code = @refused_code
WHERE  job_id = @job_id AND char_id = @char_id AND consumed = 0;
GO

-- Confirm both procedures compiled with QUOTED_IDENTIFIER ON — both rows must read 1.
-- Skip this and the acknowledging UPDATE fails silently, the row is never consumed, and the
-- player is handed the same item again on every poll.
--
-- SELECT o.name, m.uses_quoted_identifier
-- FROM   sys.sql_modules m
-- JOIN   sys.objects o ON o.object_id = m.object_id
-- WHERE  o.name LIKE 'lin_PortalDelivery%';
