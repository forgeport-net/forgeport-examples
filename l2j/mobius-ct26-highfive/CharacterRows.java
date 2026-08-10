package org.l2jmobius.gameserver.portal;

import java.sql.ResultSet;

import org.l2jmobius.gameserver.model.World;

import com.eclipsesource.json.Json;
import com.eclipsesource.json.JsonObject;

/**
 * The row-to-protocol mapping shared by character lists and rankings.
 */
final class CharacterRows
{
	// Race ids as every L2 schema stores them.
	private static final String[] RACES =
	{
		"human",
		"elf",
		"darkelf",
		"orc",
		"dwarf",
		"kamael"
	};

	static final String SELECT_COLUMNS = "c.charId, c.char_name, c.level, c.classid, c.race, c.sex, c.online, c.pvpkills, c.pkkills, cl.clan_name";
	static final String FROM_JOIN = "characters c LEFT JOIN clan_data cl ON cl.clan_id = c.clanid";

	private CharacterRows()
	{
	}

	static JsonObject toJson(ResultSet rs) throws Exception
	{
		final int charId = rs.getInt("charId");
		final int race = rs.getInt("race");
		final String clanName = rs.getString("clan_name");
		final JsonObject row = new JsonObject();
		row.add("characterId", charId);
		row.add("name", rs.getString("char_name"));
		row.add("level", rs.getInt("level"));
		row.add("classId", rs.getInt("classid"));
		row.add("race", ((race >= 0) && (race < RACES.length)) ? RACES[race] : "human");
		row.add("sex", rs.getInt("sex") == 1 ? "female" : "male");
		row.add("online", (World.getInstance().getPlayer(charId) != null) || (rs.getInt("online") == 1));
		row.add("pvpKills", rs.getInt("pvpkills"));
		row.add("pkKills", rs.getInt("pkkills"));
		row.add("clanName", clanName == null ? Json.NULL : Json.value(clanName));
		return row;
	}
}
