package org.l2jmobius.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.l2jmobius.commons.database.DatabaseFactory;
import org.l2jmobius.gameserver.model.World;

/**
 * Verify ownership/offline status and update saved coordinates. A logged-in
 * player owns its position in memory and writes it back on the next save, so
 * only an offline character can be moved safely.
 */
final class Unstucker
{
	private Unstucker()
	{
	}

	static String unstuck(String accountName, int characterId) throws Exception
	{
		final boolean offlineInDb;
		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("SELECT online FROM characters WHERE charId = ? AND account_name = ?"))
		{
			ps.setInt(1, characterId);
			ps.setString(2, accountName);
			try (ResultSet rs = ps.executeQuery())
			{
				if (!rs.next())
				{
					return "NOT_FOUND";
				}
				offlineInDb = rs.getInt("online") == 0;
			}
		}

		if ((World.getInstance().getPlayer(characterId) != null) || !offlineInDb)
		{
			return "CHARACTER_ONLINE";
		}

		// PortalConfig.load() has already read config/portal.properties.
		final int x = net.forgeport.connector.PortalConfig.UNSTUCK_X;
		final int y = net.forgeport.connector.PortalConfig.UNSTUCK_Y;
		final int z = net.forgeport.connector.PortalConfig.UNSTUCK_Z;

		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("UPDATE characters SET x = ?, y = ?, z = ? WHERE charId = ? AND account_name = ?"))
		{
			ps.setInt(1, x);
			ps.setInt(2, y);
			ps.setInt(3, z);
			ps.setInt(4, characterId);
			ps.setString(5, accountName);
			return ps.executeUpdate() == 1 ? "UNSTUCK" : "FAILED";
		}
	}
}
