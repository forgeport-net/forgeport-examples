package net.sf.l2j.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import net.sf.l2j.commons.logging.CLogger;
import net.sf.l2j.commons.pool.ConnectionPool;

/**
 * Durable record of Portal command outcomes, keyed by immutable command id.<br>
 * <br>
 * The Portal gateway may replay any command after a reconnect or crash; this table is what turns a
 * replay into ALREADY_APPLIED instead of a duplicate grant. A command found in APPLYING state on
 * replay is ambiguous (crash mid-application) and must surface as RECONCILIATION_REQUIRED.
 */
public final class PortalCommandStore
{
	private static final CLogger LOGGER = new CLogger(PortalCommandStore.class.getName());

	private static final String CREATE_TABLE = "CREATE TABLE IF NOT EXISTS portal_command (command_id VARCHAR(36) NOT NULL, status VARCHAR(24) NOT NULL, error_code VARCHAR(100) NULL, order_id VARCHAR(64) NULL, created_at BIGINT NOT NULL, applied_at BIGINT NULL, PRIMARY KEY (command_id))";
	private static final String SELECT = "SELECT status, error_code FROM portal_command WHERE command_id = ?";
	private static final String INSERT_APPLYING = "INSERT INTO portal_command (command_id, order_id, status, created_at) VALUES (?, ?, 'APPLYING', ?)";
	private static final String UPDATE_STATUS = "UPDATE portal_command SET status = ?, error_code = ?, applied_at = ? WHERE command_id = ?";

	/** Columns CREATE TABLE gained after the first release, for journals that predate them. */
	private static final String[][] ADDED_SINCE =
	{
		{
			"order_id",
			"VARCHAR(64) NULL"
		},
	};

	public record CommandRecord(String status, String errorCode)
	{
	}

	public static void init()
	{
		try (Connection con = ConnectionPool.getConnection())
		{
			try (PreparedStatement ps = con.prepareStatement(CREATE_TABLE))
			{
				ps.execute();
			}
			// CREATE TABLE IF NOT EXISTS does nothing at all to a table that already exists, so a
			// journal written by an earlier bridge keeps its old shape and every INSERT fails on the
			// missing column — as a retryable error, which retries for as long as the server runs.
			// Adding what is missing is the table owner keeping its own table usable.
			addMissingColumns(con);
		}
		catch (Exception e)
		{
			LOGGER.error("Failed to create portal_command table.", e);
		}
	}

	private static void addMissingColumns(Connection con) throws Exception
	{
		for (String[] column : ADDED_SINCE)
		{
			if (hasColumn(con, column[0]))
			{
				continue;
			}
			try (PreparedStatement ps = con.prepareStatement("ALTER TABLE portal_command ADD COLUMN " + column[0] + " " + column[1]))
			{
				ps.execute();
				LOGGER.info("Added portal_command." + column[0] + " to an existing journal.");
			}
		}
	}

	private static boolean hasColumn(Connection con, String name) throws Exception
	{
		// Through JDBC metadata rather than a vendor-specific IF NOT EXISTS: the reference bridges
		// run on MySQL and MariaDB, and only one of the two accepts that clause.
		try (ResultSet rs = con.getMetaData().getColumns(con.getCatalog(), null, "portal_command", name))
		{
			return rs.next();
		}
	}

	public static CommandRecord find(String commandId)
	{
		try (Connection con = ConnectionPool.getConnection();
			PreparedStatement ps = con.prepareStatement(SELECT))
		{
			ps.setString(1, commandId);
			try (ResultSet rs = ps.executeQuery())
			{
				if (rs.next())
					return new CommandRecord(rs.getString("status"), rs.getString("error_code"));
			}
		}
		catch (Exception e)
		{
			LOGGER.error("Failed to read portal_command {}.", e, commandId);
		}
		return null;
	}

	/**
	 * @param commandId : The command to mark.
	 * @return true if the APPLYING marker was inserted, false on failure (the command must not be applied).
	 */
	public static boolean markApplying(String commandId, String orderId)
	{
		try (Connection con = ConnectionPool.getConnection();
			PreparedStatement ps = con.prepareStatement(INSERT_APPLYING))
		{
			ps.setString(1, commandId);
			// The purchase this command belongs to, so "where is my item" is a query rather than
			// a guess. Recorded, never matched on: the command id is what makes a replay safe.
			ps.setString(2, orderId);
			ps.setLong(3, System.currentTimeMillis());
			return ps.executeUpdate() == 1;
		}
		catch (Exception e)
		{
			LOGGER.error("Failed to mark portal_command {} as APPLYING.", e, commandId);
			return false;
		}
	}

	public static void settle(String commandId, String status, String errorCode)
	{
		try (Connection con = ConnectionPool.getConnection();
			PreparedStatement ps = con.prepareStatement(UPDATE_STATUS))
		{
			ps.setString(1, status);
			ps.setString(2, errorCode);
			ps.setLong(3, System.currentTimeMillis());
			ps.setString(4, commandId);
			ps.executeUpdate();
		}
		catch (Exception e)
		{
			LOGGER.error("Failed to settle portal_command {} as {}.", e, commandId, status);
		}
	}

	private PortalCommandStore()
	{
	}
}
