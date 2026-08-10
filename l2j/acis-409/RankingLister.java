package net.sf.l2j.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import net.sf.l2j.commons.pool.ConnectionPool;

import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

/**
 * Builds Portal leaderboard rows straight from the database so offline characters count too. GM
 * characters (accesslevel > 0) are excluded from public rankings.
 */
public final class RankingLister
{
	private static final String SELECT_BASE = "SELECT c.obj_Id, c.char_name, c.level, c.classid, c.sex, c.race, c.online, c.pvpkills, c.pkkills, cl.clan_name FROM characters c LEFT JOIN clan_data cl ON cl.clan_id = c.clanid WHERE c.accesslevel = 0 ORDER BY ";

	private static final String[] RACES =
	{
		"human",
		"elf",
		"darkelf",
		"orc",
		"dwarf"
	};

	/**
	 * @param metric : One of pvp/pk/level; anything else falls back to pvp.
	 * @param limit : Maximum rows, clamped to 1..100.
	 * @return the protocol characters array, best first.
	 * @throws Exception on database failure; the caller reports FAILED to the gateway.
	 */
	public static JsonArray list(String metric, int limit) throws Exception
	{
		final String orderBy;
		switch (metric)
		{
			case "pk":
				orderBy = "c.pkkills DESC, c.level DESC";
				break;

			case "level":
				orderBy = "c.level DESC, c.pvpkills DESC";
				break;

			default:
				orderBy = "c.pvpkills DESC, c.level DESC";
				break;
		}

		final JsonArray characters = new JsonArray();
		try (Connection con = ConnectionPool.getConnection();
			PreparedStatement ps = con.prepareStatement(SELECT_BASE + orderBy + " LIMIT ?"))
		{
			ps.setInt(1, Math.max(1, Math.min(100, limit)));
			try (ResultSet rs = ps.executeQuery())
			{
				while (rs.next())
				{
					final int race = rs.getInt("race");
					final JsonObject character = new JsonObject();
					character.add("characterId", rs.getInt("obj_Id"));
					character.add("name", rs.getString("char_name"));
					character.add("level", Math.max(1, Math.min(99, rs.getInt("level"))));
					character.add("classId", rs.getInt("classid"));
					character.add("race", RACES[Math.max(0, Math.min(RACES.length - 1, race))]);
					character.add("sex", rs.getInt("sex") == 0 ? "male" : "female");
					character.add("online", rs.getInt("online") == 1);
					character.add("pvpKills", Math.max(0, rs.getInt("pvpkills")));
					character.add("pkKills", Math.max(0, rs.getInt("pkkills")));

					final String clanName = rs.getString("clan_name");
					if (clanName == null || clanName.isEmpty())
						character.add("clanName", com.eclipsesource.json.Json.NULL);
					else
						character.add("clanName", clanName);

					characters.add(character);
				}
			}
		}
		return characters;
	}

	private RankingLister()
	{
	}
}
