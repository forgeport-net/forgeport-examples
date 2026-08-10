package net.sf.l2j.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import net.sf.l2j.commons.pool.ConnectionPool;

import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

/**
 * Builds Portal character summaries for one game account, straight from the database so offline
 * characters are included.
 */
public final class CharacterLister
{
	private static final String SELECT_CHARACTERS = "SELECT c.obj_Id, c.char_name, c.level, c.classid, c.sex, c.race, c.online, c.pvpkills, c.pkkills, cl.clan_name FROM characters c LEFT JOIN clan_data cl ON cl.clan_id = c.clanid WHERE c.account_name = ? ORDER BY c.level DESC LIMIT 30";

	private static final String[] RACES =
	{
		"human",
		"elf",
		"darkelf",
		"orc",
		"dwarf"
	};

	/**
	 * @param accountName : The account to inspect.
	 * @return the protocol characters array.
	 * @throws Exception on database failure; the caller reports FAILED to the gateway.
	 */
	public static JsonArray list(String accountName) throws Exception
	{
		final JsonArray characters = new JsonArray();
		try (Connection con = ConnectionPool.getConnection();
			PreparedStatement ps = con.prepareStatement(SELECT_CHARACTERS))
		{
			ps.setString(1, accountName);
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

	private CharacterLister()
	{
	}
}
