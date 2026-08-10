package org.l2jmobius.gameserver.portal;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.l2jmobius.commons.database.DatabaseFactory;

/**
 * Command journal for portal grants. Persists command state before game state
 * changes so a replayed command is never applied twice.
 */
public final class PortalCommandStore
{
	private static final Logger LOGGER = Logger.getLogger(PortalCommandStore.class.getName());

	public record CommandRecord(String status, String errorCode)
	{
	}

	private PortalCommandStore()
	{
	}

	public static void init()
	{
		try (Connection con = DatabaseFactory.getConnection();
			Statement st = con.createStatement())
		{
			st.executeUpdate("CREATE TABLE IF NOT EXISTS portal_command (" //
				+ "command_id VARCHAR(36) NOT NULL PRIMARY KEY," //
				+ "status VARCHAR(24) NOT NULL," //
				+ "error_code VARCHAR(100) NULL," //
				+ "order_id VARCHAR(64) NULL," //
				+ "created_at BIGINT NOT NULL," //
				+ "applied_at BIGINT NULL)");

			// CREATE TABLE IF NOT EXISTS never migrates an existing table, so add
			// columns the journal gained after its first release through metadata.
			final Set<String> columns = new HashSet<>();
			final DatabaseMetaData meta = con.getMetaData();
			try (ResultSet rs = meta.getColumns(con.getCatalog(), null, "portal_command", null))
			{
				while (rs.next())
				{
					columns.add(rs.getString("COLUMN_NAME").toLowerCase());
				}
			}
			if (!columns.contains("error_code"))
			{
				st.executeUpdate("ALTER TABLE portal_command ADD COLUMN error_code VARCHAR(100) NULL");
			}
			if (!columns.contains("order_id"))
			{
				st.executeUpdate("ALTER TABLE portal_command ADD COLUMN order_id VARCHAR(64) NULL");
			}
			if (!columns.contains("applied_at"))
			{
				st.executeUpdate("ALTER TABLE portal_command ADD COLUMN applied_at BIGINT NULL");
			}
		}
		catch (Exception e)
		{
			LOGGER.log(Level.SEVERE, "PortalCommandStore: Could not initialize portal_command table.", e);
			throw new IllegalStateException("portal_command journal unavailable", e);
		}
	}

	public static CommandRecord find(String commandId)
	{
		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("SELECT status, error_code FROM portal_command WHERE command_id = ?"))
		{
			ps.setString(1, commandId);
			try (ResultSet rs = ps.executeQuery())
			{
				if (rs.next())
				{
					return new CommandRecord(rs.getString("status"), rs.getString("error_code"));
				}
			}
		}
		catch (Exception e)
		{
			LOGGER.log(Level.WARNING, "PortalCommandStore: Lookup failed for " + commandId, e);
			// An unreadable journal must not look like a fresh command.
			return new CommandRecord("UNKNOWN", null);
		}
		return null;
	}

	/**
	 * Persists the APPLYING marker. Must be called after every check that can
	 * decline and before the game mutation.
	 */
	public static void begin(String commandId, String orderId) throws Exception
	{
		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("INSERT INTO portal_command (command_id, status, order_id, created_at) VALUES (?, 'APPLYING', ?, ?)"))
		{
			ps.setString(1, commandId);
			ps.setString(2, orderId);
			ps.setLong(3, System.currentTimeMillis());
			ps.executeUpdate();
		}
	}

	public static void settle(String commandId, String status, String errorCode)
	{
		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("UPDATE portal_command SET status = ?, error_code = ?, applied_at = ? WHERE command_id = ?"))
		{
			ps.setString(1, status);
			ps.setString(2, errorCode);
			ps.setLong(3, System.currentTimeMillis());
			ps.setString(4, commandId);
			ps.executeUpdate();
		}
		catch (Exception e)
		{
			LOGGER.log(Level.SEVERE, "PortalCommandStore: Could not settle " + commandId + " as " + status, e);
		}
	}
}
