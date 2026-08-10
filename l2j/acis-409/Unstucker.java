package net.sf.l2j.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import net.sf.l2j.commons.pool.ConnectionPool;

import net.forgeport.connector.PortalConfig;

/**
 * Moves a stuck, offline character back to a safe town by rewriting its saved
 * coordinates straight in the database. Only offline characters may be moved:
 * a logged-in player owns its live position, so touching the row underneath it
 * would be overwritten on the next save and could corrupt state.
 */
public final class Unstucker
{
	// Read from config/portal.properties (Unstuck.X/Y/Z), so a different recovery
	// point does not need a rebuild. Defaults to Giran on retail coordinates.

	private static final String SELECT_CHARACTER = "SELECT online FROM characters WHERE account_name = ? AND obj_Id = ?";
	private static final String MOVE_CHARACTER = "UPDATE characters SET x = ?, y = ?, z = ? WHERE obj_Id = ?";

	/**
	 * @param accountName : The account that must own the character.
	 * @param characterId : The character's obj_Id.
	 * @return one of UNSTUCK, CHARACTER_ONLINE, NOT_FOUND.
	 * @throws Exception on database failure; the caller reports FAILED to the gateway.
	 */
	public static String unstuck(String accountName, int characterId) throws Exception
	{
		try (Connection con = ConnectionPool.getConnection())
		{
			try (PreparedStatement ps = con.prepareStatement(SELECT_CHARACTER))
			{
				ps.setString(1, accountName);
				ps.setInt(2, characterId);
				try (ResultSet rs = ps.executeQuery())
				{
					if (!rs.next())
						return "NOT_FOUND";
					if (rs.getInt("online") == 1)
						return "CHARACTER_ONLINE";
				}
			}

			try (PreparedStatement ps = con.prepareStatement(MOVE_CHARACTER))
			{
				ps.setInt(1, PortalConfig.UNSTUCK_X);
				ps.setInt(2, PortalConfig.UNSTUCK_Y);
				ps.setInt(3, PortalConfig.UNSTUCK_Z);
				ps.setInt(4, characterId);
				ps.executeUpdate();
			}
		}
		return "UNSTUCK";
	}

	private Unstucker()
	{
	}
}
