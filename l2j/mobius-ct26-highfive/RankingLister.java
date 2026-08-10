package org.l2jmobius.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.l2jmobius.commons.database.DatabaseFactory;

import com.eclipsesource.json.JsonArray;

/**
 * Query PvP, PK, and level rankings. Staff characters are excluded.
 */
final class RankingLister
{
	private RankingLister()
	{
	}

	static JsonArray list(String metric, int limit) throws Exception
	{
		final String order = switch (metric)
		{
			case "pvp" -> "c.pvpkills DESC, c.level DESC";
			case "pk" -> "c.pkkills DESC, c.level DESC";
			case "level" -> "c.level DESC, c.pvpkills DESC";
			default -> throw new IllegalArgumentException("Unknown ranking metric: " + metric);
		};

		final int clamped = Math.max(1, Math.min(100, limit));
		final JsonArray result = new JsonArray();
		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("SELECT " + CharacterRows.SELECT_COLUMNS + " FROM " + CharacterRows.FROM_JOIN + " WHERE c.accesslevel = 0 ORDER BY " + order + " LIMIT ?"))
		{
			ps.setInt(1, clamped);
			try (ResultSet rs = ps.executeQuery())
			{
				while (rs.next())
				{
					result.add(CharacterRows.toJson(rs));
				}
			}
		}
		return result;
	}
}
