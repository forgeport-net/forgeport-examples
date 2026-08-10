package org.l2jmobius.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.l2jmobius.commons.database.DatabaseFactory;
import org.l2jmobius.gameserver.model.World;
import org.l2jmobius.gameserver.model.actor.Player;
import org.l2jmobius.gameserver.model.skill.Skill;

import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

/**
 * Read a character's known skills for the active class, live world first.
 * Returns null when the account does not own the character; the core reports
 * NOT_FOUND. A query failure must throw, never answer with an empty list.
 */
final class CharacterSkillLister
{
	private CharacterSkillLister()
	{
	}

	static JsonArray list(String accountName, int characterId) throws Exception
	{
		// A skill learned this session is not in character_skills until the
		// character is saved, so the live character is the only current copy.
		final Player online = World.getInstance().getPlayer(characterId);
		if (online != null)
		{
			if (!accountName.equalsIgnoreCase(online.getAccountName()))
			{
				return null;
			}
			final JsonArray result = new JsonArray();
			for (Skill skill : online.getAllSkills())
			{
				result.add(new JsonObject().add("skillId", skill.getId()).add("level", skill.getLevel()));
			}
			return result;
		}

		if (!ownsCharacter(accountName, characterId))
		{
			return null;
		}

		final JsonArray result = new JsonArray();
		try (Connection con = DatabaseFactory.getConnection();
			// Mobius CT 2.6 has no characters.classIndex column: the active class
			// index is 0 on the base class, otherwise the matching subclass row.
			PreparedStatement ps = con.prepareStatement("SELECT s.skill_id, s.skill_level FROM character_skills s JOIN characters c ON c.charId = s.charId LEFT JOIN character_subclasses sub ON sub.charId = c.charId AND sub.class_id = c.classid WHERE s.charId = ? AND c.account_name = ? AND s.class_index = CASE WHEN c.classid = c.base_class THEN 0 ELSE COALESCE(sub.class_index, 0) END"))
		{
			ps.setInt(1, characterId);
			ps.setString(2, accountName);
			try (ResultSet rs = ps.executeQuery())
			{
				while (rs.next())
				{
					result.add(new JsonObject().add("skillId", rs.getInt("skill_id")).add("level", rs.getInt("skill_level")));
				}
			}
		}
		return result;
	}

	private static boolean ownsCharacter(String accountName, int characterId) throws Exception
	{
		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("SELECT 1 FROM characters WHERE charId = ? AND account_name = ?"))
		{
			ps.setInt(1, characterId);
			ps.setString(2, accountName);
			try (ResultSet rs = ps.executeQuery())
			{
				return rs.next();
			}
		}
	}
}
